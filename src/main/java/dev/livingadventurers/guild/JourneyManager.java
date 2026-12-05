package dev.livingadventurers.guild;

import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.entity.AdventurerSpawner;
import dev.livingadventurers.item.Magestone;
import dev.livingadventurers.explore.ExploreManager;
import dev.livingadventurers.party.PartyManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Multi-stage quests. A journey has a site somewhere in the overworld; the site is built when a player first comes near,
 * and each stage is completed there. Stage progress is the active entry's progress, so it survives relogs and is shared
 * by party members who hold the same journey.
 */
public final class JourneyManager {
    static final String GUARD = "LivingAdventurersGuard";
    private static final int BUILD_RANGE = 64;
    private static final int REACH_RANGE = 10;
    private static final int GUARD_RANGE = 48;

    /** Creates the active entry for a freshly accepted journey, reusing a nearby party member's site. */
    public static PlayerQuests.Active start(ServerPlayer player, ResourceLocation quest) {
        for (ServerPlayer mate : PartyManager.nearbyMembers(player)) {
            for (PlayerQuests.Active other : QuestManager.quests(mate).active()) {
                if (other.quest().equals(quest) && other.journey().isPresent()) {
                    return new PlayerQuests.Active(quest, 0, Optional.empty(), Optional.empty(), other.journey());
                }
            }
        }
        RandomSource random = player.getRandom();
        double angle = random.nextDouble() * Math.PI * 2;
        int distance = 220 + random.nextInt(180);
        BlockPos site = new BlockPos(player.getBlockX() + (int) (Math.cos(angle) * distance), 0,
                player.getBlockZ() + (int) (Math.sin(angle) * distance));
        return new PlayerQuests.Active(quest, 0, Optional.empty(), Optional.empty(),
                Optional.of(new PlayerQuests.Journey(UUID.randomUUID(), site)));
    }

    /** Solid dry ground in a column (steps down through water). */
    public static BlockPos ground(ServerLevel level, int x, int z) {
        BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        while (pos.getY() > level.getMinBuildHeight() + 1 && !level.getFluidState(pos.below()).isEmpty()) pos = pos.below();
        return pos;
    }

    private static double horizontalSq(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    public static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator() || player.level().dimension() != Level.OVERWORLD) continue;
            ServerLevel level = player.serverLevel();
            for (PlayerQuests.Active active : List.copyOf(QuestManager.quests(player).active())) {
                if (active.journey().isEmpty()) continue;
                QuestDefinition def = QuestDefinition.get(active.quest());
                if (def == null || def.type() != QuestDefinition.Type.JOURNEY || active.progress() >= def.count()) continue;
                PlayerQuests.Journey journey = active.journey().get();
                double distance = Math.sqrt(horizontalSq(player.blockPosition(), journey.site()));
                if (journey.site().getY() == 0) {
                    if (distance <= BUILD_RANGE) build(player, journey, def);
                    continue;
                }
                QuestDefinition.Stage stage = def.stages().get(active.progress());
                if (stage.type() == QuestDefinition.StageType.REACH && distance <= REACH_RANGE) {
                    advance(player, journey.id(), QuestDefinition.StageType.REACH);
                } else if (stage.type() == QuestDefinition.StageType.DEFEAT && distance <= GUARD_RANGE) {
                    ensureGuards(level, journey, stage, def.rank());
                }
            }
        }
    }

    // ---- site ----

    private static void build(ServerPlayer player, PlayerQuests.Journey journey, QuestDefinition def) {
        ServerLevel level = player.serverLevel();
        BlockPos column = journey.site();
        if (!level.hasChunkAt(column)) return;
        BlockPos ground = ground(level, column.getX(), column.getZ());
        BlockPos stone = null;
        for (int dy = 0; dy <= 3 && stone == null; dy++) {
            if (level.getBlockState(ground.below(dy)).is(ModRegistry.INSCRIBED_STONE.get())) stone = ground.below(dy);
        }
        if (stone == null) {
            stone = ground;
            RandomSource random = RandomSource.create(journey.id().getLeastSignificantBits());
            BlockState[] bricks = {Blocks.STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(),
                    Blocks.CRACKED_STONE_BRICKS.defaultBlockState()};
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.setBlock(ground.offset(dx, -1, dz), bricks[random.nextInt(bricks.length)], 3);
                    boolean pillar = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                    for (int dy = 0; dy <= 3; dy++) {
                        BlockPos pos = ground.offset(dx, dy, dz);
                        level.setBlock(pos, pillar && dy < 3 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                                : Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
            level.setBlock(ground, ModRegistry.INSCRIBED_STONE.get().defaultBlockState(), 3);
            if (def.stages().stream().anyMatch(s -> s.type() == QuestDefinition.StageType.CLUE)) {
                double angle = random.nextDouble() * Math.PI * 2;
                int distance = 9 + random.nextInt(5);
                int cx = ground.getX() + (int) (Math.cos(angle) * distance);
                int cz = ground.getZ() + (int) (Math.sin(angle) * distance);
                if (level.hasChunkAt(new BlockPos(cx, ground.getY(), cz))) {
                    BlockPos cache = ground(level, cx, cz).below();
                    level.setBlock(cache, ModRegistry.HIDDEN_CACHE.get().defaultBlockState(), 3);
                }
            }
        }
        BlockPos built = new BlockPos(stone.getX(), Math.max(1, stone.getY()), stone.getZ());
        List<ServerPlayer> receivers = new ArrayList<>(PartyManager.nearbyMembers(player));
        receivers.add(player);
        for (ServerPlayer receiver : receivers) {
            for (PlayerQuests.Active active : List.copyOf(QuestManager.quests(receiver).active())) {
                if (active.journey().filter(j -> j.id().equals(journey.id())).isPresent()) {
                    QuestManager.save(receiver, QuestManager.quests(receiver)
                            .replace(active, active.withJourney(journey.withSite(built))));
                }
            }
        }
    }

    private static void ensureGuards(ServerLevel level, PlayerQuests.Journey journey, QuestDefinition.Stage stage, AdventurerRank rank) {
        if (!guards(level, journey.site(), journey.id(), null).isEmpty()) return;
        Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(stage.target()));
        if (type.isEmpty()) return;
        for (int i = 0; i < Math.min(stage.count(), 8); i++) {
            BlockPos pos = AdventurerSpawner.surface(level, journey.site().getX() + level.random.nextInt(11) - 5,
                    journey.site().getZ() + level.random.nextInt(11) - 5);
            if (pos == null) pos = journey.site().above();
            Entity entity = type.get().create(level);
            if (!(entity instanceof Mob mob)) return;
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
            QuestManager.empower(level, mob, rank);
            mob.getPersistentData().putUUID(GUARD, journey.id());
            level.addFreshEntity(mob);
        }
    }

    private static List<Mob> guards(ServerLevel level, BlockPos site, UUID journey, @Nullable LivingEntity except) {
        return level.getEntitiesOfClass(Mob.class, new AABB(site).inflate(80), mob -> mob != except && mob.isAlive()
                && mob.getPersistentData().hasUUID(GUARD) && mob.getPersistentData().getUUID(GUARD).equals(journey));
    }

    public static void onDeath(LivingEntity victim, @Nullable Entity attacker) {
        CompoundTag data = victim.getPersistentData();
        if (!data.hasUUID(GUARD) || !(victim.level() instanceof ServerLevel level)) return;
        UUID id = data.getUUID(GUARD);
        if (!guards(level, victim.blockPosition(), id, victim).isEmpty()) return;
        if (attacker instanceof ServerPlayer player) advance(player, id, QuestDefinition.StageType.DEFEAT);
    }

    // ---- stages ----

    /** Advances every party member nearby (and the player) whose journey with this id waits on that stage type. */
    public static void advance(ServerPlayer player, UUID journeyId, QuestDefinition.StageType type) {
        List<ServerPlayer> receivers = new ArrayList<>();
        receivers.add(player);
        receivers.addAll(PartyManager.nearbyMembers(player));
        for (ServerPlayer receiver : receivers) {
            for (PlayerQuests.Active active : List.copyOf(QuestManager.quests(receiver).active())) {
                if (active.journey().filter(j -> j.id().equals(journeyId)).isEmpty()) continue;
                QuestDefinition def = QuestDefinition.get(active.quest());
                if (def == null || def.type() != QuestDefinition.Type.JOURNEY || active.progress() >= def.count()
                        || def.stages().get(active.progress()).type() != type) continue;
                PlayerQuests.Active next = active.withProgress(active.progress() + 1);
                QuestManager.save(receiver, QuestManager.quests(receiver).replace(active, next));
                if (next.progress() >= def.count()) {
                    receiver.sendSystemMessage(Component.translatable("journey.livingadventurers.finished", def.title()));
                    receiver.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, receiver.getSoundSource(), 1.0F, 1.0F);
                } else {
                    receiver.sendSystemMessage(Component.translatable("journey.livingadventurers.stage_done",
                            def.title(), next.progress(), def.count()));
                    receiver.sendSystemMessage(stageText(def, next.progress()));
                    receiver.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), receiver.getSoundSource(), 1.0F, 1.2F);
                }
            }
        }
    }

    public static Component stageText(QuestDefinition def, int index) {
        return Component.translatable("quest.livingadventurers.journey." + def.id().getPath() + "." + index);
    }

    /** Hint for the journal: what to do now and roughly where. */
    public static Component detail(PlayerQuests.Active active, QuestDefinition def) {
        if (def.type() != QuestDefinition.Type.JOURNEY || active.journey().isEmpty()) return Component.empty();
        if (active.progress() >= def.count()) return Component.translatable("journey.livingadventurers.return");
        BlockPos site = active.journey().get().site();
        return Component.translatable("journey.livingadventurers.where", stageText(def, active.progress()),
                Math.round(site.getX() / 50.0F) * 50, Math.round(site.getZ() / 50.0F) * 50);
    }

    private static Optional<PlayerQuests.Active> current(ServerPlayer player, BlockPos pos, int radius,
                                                         java.util.function.Predicate<QuestDefinition.StageType> wanted) {
        for (PlayerQuests.Active active : QuestManager.quests(player).active()) {
            QuestDefinition def = QuestDefinition.get(active.quest());
            if (def == null || def.type() != QuestDefinition.Type.JOURNEY || active.journey().isEmpty()
                    || active.progress() >= def.count()) continue;
            BlockPos site = active.journey().get().site();
            if (site.getY() != 0 && horizontalSq(pos, site) <= radius * radius
                    && wanted.test(def.stages().get(active.progress()).type())) return Optional.of(active);
        }
        return Optional.empty();
    }

    /** Right click on an inscribed stone: inspects it, or offers an item as the answer to its riddle. */
    public static void useStone(ServerPlayer player, BlockPos pos, ItemStack held) {
        Optional<PlayerQuests.Active> found = current(player, pos, 4,
                t -> t == QuestDefinition.StageType.INSPECT || t == QuestDefinition.StageType.RIDDLE);
        if (found.isEmpty()) {
            boolean other = current(player, pos, 4, t -> true).isPresent();
            player.displayClientMessage(Component.translatable(other ? "journey.livingadventurers.silent"
                    : "journey.livingadventurers.no_quest"), true);
            return;
        }
        PlayerQuests.Active active = found.get();
        QuestDefinition def = QuestDefinition.get(active.quest());
        QuestDefinition.Stage stage = def.stages().get(active.progress());
        UUID id = active.journey().get().id();
        if (stage.type() == QuestDefinition.StageType.INSPECT) {
            player.sendSystemMessage(stageText(def, active.progress()));
            advance(player, id, QuestDefinition.StageType.INSPECT);
        } else if (stage.accepts(held)) {
            if (!player.isCreative()) held.shrink(1);
            player.sendSystemMessage(Component.translatable("journey.livingadventurers.riddle_solved"));
            advance(player, id, QuestDefinition.StageType.RIDDLE);
        } else {
            player.sendSystemMessage(stageText(def, active.progress()));
            player.displayClientMessage(Component.translatable("journey.livingadventurers.riddle_wrong"), true);
        }
    }

    /** Right click on a buried cache: a journey clue if one is wanted nearby, otherwise a rumored stash. */
    public static void useCache(ServerPlayer player, BlockPos pos) {
        Optional<PlayerQuests.Active> found = current(player, pos, 40, t -> t == QuestDefinition.StageType.CLUE);
        if (found.isEmpty()) {
            ExploreManager.openCache(player, pos);
            return;
        }
        PlayerQuests.Active active = found.get();
        QuestDefinition def = QuestDefinition.get(active.quest());
        player.serverLevel().removeBlock(pos, false);
        player.sendSystemMessage(stageText(def, active.progress()));
        QuestManager.give(player, Magestone.COMMON.stack(1 + def.rank().ordinal()));
        advance(player, active.journey().get().id(), QuestDefinition.StageType.CLUE);
    }

    private JourneyManager() {}
}
