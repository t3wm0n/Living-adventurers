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
                Optional.of(new PlayerQuests.Journey(UUID.randomUUID(), site, Optional.of(player.blockPosition()))));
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
                if (stage.type() == QuestDefinition.StageType.ESCORT) {
                    escort(player, level, journey);
                    continue;
                }
                if (stage.type() == QuestDefinition.StageType.DEFEND) {
                    defend(player, level, journey, def, stage);
                    continue;
                }
                if (stage.type() == QuestDefinition.StageType.SQUAD && distance <= 6
                        && squad(level, journey.site(), journey.id(), 48).isEmpty()) {
                    player.sendSystemMessage(stageText(def, active.progress()));
                    advance(player, journey.id(), QuestDefinition.StageType.SQUAD);
                    continue;
                }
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
        BlockPos stone = ground;
        if (!hasCrew(level, ground, journey.id())) {
            def.stages().stream().filter(st -> st.type() == QuestDefinition.StageType.SQUAD || st.type() == QuestDefinition.StageType.DEFEND)
                    .findFirst().ifPresent(st -> placeSquad(level, ground, journey, def, st));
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

    // ---- squads ----

    static final String SQUAD = "LivingAdventurersSquad";

    private static boolean alwaysAlive(QuestDefinition def) {
        return def.stages().stream().anyMatch(s -> s.type() == QuestDefinition.StageType.ESCORT || s.type() == QuestDefinition.StageType.DEFEND);
    }

    private static boolean hasCrew(ServerLevel level, BlockPos center, UUID id) {
        return !squad(level, center, id, 24).isEmpty();
    }

    private static int members(QuestDefinition def, QuestDefinition.Stage stage) {
        if (stage.type() == QuestDefinition.StageType.SQUAD) return Math.min(6, stage.count());
        return Math.min(4, 1 + def.rank().ordinal() / 3);
    }

    private static void placeSquad(ServerLevel level, BlockPos center, PlayerQuests.Journey journey, QuestDefinition def, QuestDefinition.Stage stage) {
        boolean fallen = !alwaysAlive(def) && stage.type() == QuestDefinition.StageType.SQUAD && (stage.target().equals("fallen")
                || (!stage.target().equals("alive") && (journey.id().getMostSignificantBits() & 1L) == 1L));
        int crew = members(def, stage);
        for (int i = 0; i < crew; i++) {
            double angle = i * Math.PI * 2 / Math.max(1, crew) + 0.6;
            int x = center.getX() + (int) Math.round(Math.cos(angle) * 4);
            int z = center.getZ() + (int) Math.round(Math.sin(angle) * 4);
            BlockPos pos = AdventurerSpawner.surface(level, x, z);
            if (pos == null) pos = center.above();
            if (fallen) {
                level.setBlock(pos, Blocks.SKELETON_SKULL.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.SkullBlock.ROTATION, level.random.nextInt(16)), 3);
            } else {
                AdventurerRank rank = AdventurerRank.byIndex(Math.max(0, def.rank().ordinal() - level.random.nextInt(2)));
                var member = AdventurerSpawner.spawn(level, pos, rank, dev.livingadventurers.core.CombatStyle.random(level.random, rank),
                        Optional.of(journey.id()), Optional.empty());
                if (member != null) member.getPersistentData().putUUID(SQUAD, journey.id());
            }
        }
    }

    private static List<dev.livingadventurers.entity.AdventurerEntity> squad(ServerLevel level, BlockPos near, UUID id, int radius) {
        return level.getEntitiesOfClass(dev.livingadventurers.entity.AdventurerEntity.class, new AABB(near).inflate(radius),
                a -> a.isAlive() && a.getPersistentData().hasUUID(SQUAD) && a.getPersistentData().getUUID(SQUAD).equals(id));
    }

    /** Squad members follow the player; arriving home with someone alive completes the stage. */
    private static void escort(ServerPlayer player, ServerLevel level, PlayerQuests.Journey journey) {
        var members = squad(level, player.blockPosition(), journey.id(), 96);
        for (var member : members) {
            double distance = member.distanceTo(player);
            if (distance > 40) member.teleportTo(player.getX() + 1.5, player.getY(), player.getZ() + 1.5);
            else if (distance > 5) member.getNavigation().moveTo(player, 1.15);
        }
        BlockPos home = journey.home().orElse(null);
        if (home == null || members.isEmpty()) return;
        double dx = home.getX() - player.getX();
        double dz = home.getZ() - player.getZ();
        if (dx * dx + dz * dz <= 14 * 14) {
            members.forEach(Entity::discard);
            advance(player, journey.id(), QuestDefinition.StageType.ESCORT);
        }
    }

    /** True when the stone or a squad member was used for the squad stage. */
    public static boolean onSquadTalk(ServerPlayer player, dev.livingadventurers.entity.AdventurerEntity member) {
        if (!member.getPersistentData().hasUUID(SQUAD)) return false;
        UUID id = member.getPersistentData().getUUID(SQUAD);
        for (PlayerQuests.Active active : QuestManager.quests(player).active()) {
            QuestDefinition def = QuestDefinition.get(active.quest());
            if (def == null || def.type() != QuestDefinition.Type.JOURNEY || active.journey().filter(j -> j.id().equals(id)).isEmpty()
                    || active.progress() >= def.count()) continue;
            var type = def.stages().get(active.progress()).type();
            if (type == QuestDefinition.StageType.SQUAD) {
                player.sendSystemMessage(stageText(def, active.progress()));
                advance(player, id, QuestDefinition.StageType.SQUAD);
            } else {
                player.displayClientMessage(Component.translatable("journey.livingadventurers.squad_wait"), true);
            }
            return true;
        }
        return false;
    }

    /** A protected party member dying fails every journey that needs them alive. */
    private static void failIfProtectedDied(ServerLevel level, UUID id) {
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            for (PlayerQuests.Active active : List.copyOf(QuestManager.quests(player).active())) {
                QuestDefinition def = QuestDefinition.get(active.quest());
                if (def == null || def.type() != QuestDefinition.Type.JOURNEY || active.journey().filter(j -> j.id().equals(id)).isEmpty()
                        || active.progress() >= def.count() || !alwaysAlive(def)) continue;
                QuestManager.save(player, QuestManager.quests(player).remove(active, false));
                player.sendSystemMessage(Component.translatable("journey.livingadventurers.failed", def.title())
                        .withStyle(net.minecraft.ChatFormatting.RED));
            }
        }
    }

    private static final String WAVE = "LivingAdventurersWave";
    private static final String WAVE_AT = "LivingAdventurersWaveAt";

    /** Waves of enemies attack a protected adventurer; all waves cleared with them alive completes the stage. */
    private static void defend(ServerPlayer player, ServerLevel level, PlayerQuests.Journey journey, QuestDefinition def, QuestDefinition.Stage stage) {
        double distance = Math.sqrt(horizontalSq(player.blockPosition(), journey.site()));
        if (distance > GUARD_RANGE) return;
        var crew = squad(level, journey.site(), journey.id(), 64);
        if (crew.isEmpty()) return;
        CompoundTag data = crew.get(0).getPersistentData();
        int wave = data.getInt(WAVE);
        long now = level.getGameTime();
        if (!guards(level, journey.site(), journey.id(), null).isEmpty()) return;
        if (wave >= stage.count()) {
            crew.forEach(a -> {
                a.getPersistentData().remove(WAVE);
                a.getPersistentData().remove(WAVE_AT);
            });
            advance(player, journey.id(), QuestDefinition.StageType.DEFEND);
            return;
        }
        if (wave > 0) {
            long at = data.getLong(WAVE_AT);
            if (at == 0L) {
                data.putLong(WAVE_AT, now + 100L);
                player.displayClientMessage(Component.translatable("journey.livingadventurers.wave_cleared", wave, stage.count()), true);
                return;
            }
            if (now < at) return;
        }
        data.putInt(WAVE, wave + 1);
        data.putLong(WAVE_AT, 0L);
        int size = 3 + def.rank().ordinal() / 2 + wave;
        spawnGuards(level, journey, stage.target(), size, def.rank(), crew.get(0), 12, 16);
        player.displayClientMessage(Component.translatable("journey.livingadventurers.wave", wave + 1, stage.count()), true);
        player.playNotifySound(SoundEvents.RAID_HORN.value(), player.getSoundSource(), 0.6F, 1.0F);
    }

    private static void ensureGuards(ServerLevel level, PlayerQuests.Journey journey, QuestDefinition.Stage stage, AdventurerRank rank) {
        if (!guards(level, journey.site(), journey.id(), null).isEmpty()) return;
        spawnGuards(level, journey, stage.target(), Math.min(stage.count(), 8), rank, null, 0, 5);
    }

    private static void spawnGuards(ServerLevel level, PlayerQuests.Journey journey, String target, int count, AdventurerRank rank,
                                    @Nullable LivingEntity victim, int minRadius, int maxRadius) {
        Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(target));
        if (type.isEmpty()) return;
        for (int i = 0; i < count; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2;
            double radius = minRadius + level.random.nextDouble() * (maxRadius - minRadius + 1);
            BlockPos pos = AdventurerSpawner.surface(level, journey.site().getX() + (int) (Math.cos(angle) * radius),
                    journey.site().getZ() + (int) (Math.sin(angle) * radius));
            if (pos == null) pos = journey.site().above();
            Entity entity = type.get().create(level);
            if (!(entity instanceof Mob mob)) return;
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
            QuestManager.empower(level, mob, rank);
            mob.getPersistentData().putUUID(GUARD, journey.id());
            if (victim != null) mob.setTarget(victim);
            level.addFreshEntity(mob);
        }
    }

    private static List<Mob> guards(ServerLevel level, BlockPos site, UUID journey, @Nullable LivingEntity except) {
        return level.getEntitiesOfClass(Mob.class, new AABB(site).inflate(80), mob -> mob != except && mob.isAlive()
                && mob.getPersistentData().hasUUID(GUARD) && mob.getPersistentData().getUUID(GUARD).equals(journey));
    }

    public static void onDeath(LivingEntity victim, @Nullable Entity attacker) {
        CompoundTag data = victim.getPersistentData();
        if (data.hasUUID(SQUAD) && victim.level() instanceof ServerLevel squadLevel) failIfProtectedDied(squadLevel, data.getUUID(SQUAD));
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
    public static Component detail(ServerPlayer player, PlayerQuests.Active active, QuestDefinition def) {
        if (active.journey().isEmpty()) return Component.empty();
        PlayerQuests.Journey journey = active.journey().get();
        if (def.type() == QuestDefinition.Type.CONTRACT) {
            if (active.progress() > 0) return Component.empty();
            return where(player, Component.translatable("journey.livingadventurers.duel", def.rank().name()), journey.site(), true);
        }
        if (def.type() != QuestDefinition.Type.JOURNEY) return Component.empty();
        if (active.progress() >= def.count()) return Component.translatable("journey.livingadventurers.return");
        if (def.stages().get(active.progress()).type() == QuestDefinition.StageType.ESCORT) {
            return where(player, stageText(def, active.progress()), journey.home().orElse(journey.site()), false);
        }
        return where(player, stageText(def, active.progress()), journey.site(), true);
    }

    /** Direction, distance, rounded coordinates and biome, so the target can be found without a map. */
    private static Component where(ServerPlayer player, Component text, BlockPos target, boolean biome) {
        double dx = target.getX() - player.getX();
        double dz = target.getZ() - player.getZ();
        int distance = (int) (Math.round(Math.sqrt(dx * dx + dz * dz) / 10.0) * 10);
        int sector = Math.floorMod((int) Math.round(Math.atan2(dx, -dz) / (Math.PI / 4)), 8);
        String[] names = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        Component biomeName = biome ? biomeName(player.serverLevel(), target) : Component.translatable("journey.livingadventurers.guild");
        return Component.translatable("journey.livingadventurers.where", text, distance,
                Component.translatable("compass.livingadventurers." + names[sector]), biomeName,
                Math.round(target.getX() / 50.0F) * 50, Math.round(target.getZ() / 50.0F) * 50);
    }

    private static Component biomeName(ServerLevel level, BlockPos pos) {
        return level.getBiome(new BlockPos(pos.getX(), 64, pos.getZ())).unwrapKey()
                .map(k -> (Component) Component.translatable("biome." + k.location().getNamespace() + "." + k.location().getPath()))
                .orElse(Component.empty());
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
                t -> t == QuestDefinition.StageType.INSPECT || t == QuestDefinition.StageType.RIDDLE || t == QuestDefinition.StageType.SQUAD);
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
        if (stage.type() == QuestDefinition.StageType.SQUAD) {
            if (!squad(player.serverLevel(), pos, id, 48).isEmpty()) {
                player.displayClientMessage(Component.translatable("journey.livingadventurers.squad_alive"), true);
                return;
            }
            player.sendSystemMessage(stageText(def, active.progress()));
            advance(player, id, QuestDefinition.StageType.SQUAD);
        } else if (stage.type() == QuestDefinition.StageType.INSPECT) {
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
