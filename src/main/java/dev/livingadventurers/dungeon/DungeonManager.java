package dev.livingadventurers.dungeon;

import dev.livingadventurers.Config;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.guild.QuestManager;
import dev.livingadventurers.item.Magestone;
import dev.livingadventurers.party.PartyData;
import dev.livingadventurers.party.PartyManager;
import dev.livingadventurers.relic.RelicPool;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.List;

/** Entering, leaving and finishing the labyrinth. Every group has its own plot in a separate dimension. */
public final class DungeonManager {
    public static final ResourceKey<Level> DUNGEON = ResourceKey.create(Registries.DIMENSION, LivingAdventurers.id("dungeon"));

    static final String GEN_TAG = "dgen:";

    /** Marks an entity with the generation of its plot so leftovers of earlier runs can be dropped when they load. */
    static void stamp(net.minecraft.world.entity.Entity entity, DungeonData.Plot plot) {
        entity.addTag(GEN_TAG + plot.seed);
    }

    /** Removes bosses, crystals and monsters of an earlier generation that were saved in unloaded chunks. */
    static boolean isStale(net.minecraft.world.entity.Entity entity, DungeonData.Plot plot) {
        String current = GEN_TAG + plot.seed;
        boolean tagged = false;
        for (String tag : entity.getTags()) {
            if (!tag.startsWith(GEN_TAG)) continue;
            if (!tag.equals(current)) return true;
            tagged = true;
        }
        return !tagged && (entity instanceof KeeperEntity || entity instanceof BabaYagaHutEntity || entity instanceof BoneDemonEntity || entity instanceof AbyssalCoreSlimeEntity || entity instanceof AbyssalCoreEntity || entity instanceof dev.livingadventurers.mob.CosmicHunterEntity || entity instanceof WardCrystal);
    }

    public static void use(ServerPlayer player, AdventurerRank rank) {
        if (player.level().dimension() == DUNGEON) leave(player);
        else enter(player, rank, false);
    }

    public static void enter(ServerPlayer player, AdventurerRank rank, boolean bypass) {
        MinecraftServer server = player.server;
        ServerLevel dungeon = server.getLevel(DUNGEON);
        if (dungeon == null) {
            player.sendSystemMessage(Component.translatable("dungeon.livingadventurers.missing"));
            return;
        }
        if (!bypass) {
            if (!QuestManager.quests(player).member()) {
                player.sendSystemMessage(Component.translatable("guild.livingadventurers.not_member"));
                return;
            }
            AdventurerRank needed = AdventurerRank.byIndex(Math.max(Config.DUNGEON_MIN_RANK.get(), rank.ordinal() - 1));
            if (!QuestManager.rankData(player).rank().atLeast(needed)) {
                player.sendSystemMessage(Component.translatable("dungeon.livingadventurers.rank", needed.name()));
                return;
            }
        }
        DungeonData data = DungeonData.get(server);
        PartyData.Party party = PartyManager.partyOf(player);
        DungeonData.Plot plot = data.plotFor(party != null ? "party:" + party.id : "player:" + player.getUUID());
        boolean occupied = dungeon.players().stream()
                .anyMatch(p -> p != player && p.isAlive() && plot.contains(p.blockPosition()));
        if (!occupied) {
            plot.rank = DungeonRank.rank(DungeonRank.index(rank));
            plot.forcedBoss = QuestManager.requiredBoss(player, plot.rank, DungeonManager::bossIndex);
            DungeonGenerator.generate(dungeon, plot, player);
            data.setDirty();
        }
        data.setReturn(player.getUUID(), new DungeonData.Return(player.level().dimension().location().toString(), player.blockPosition()));
        BlockPos start = DungeonLayout.cellCenter(plot, 0, 0);
        player.teleportTo(dungeon, start.getX() + 0.5, DungeonLayout.FLOOR + 1, start.getZ() - 0.5, 0.0F, 0.0F);
        QuestManager.markEntered(player);
        player.sendSystemMessage(Component.translatable(occupied ? "dungeon.livingadventurers.join" : "dungeon.livingadventurers.enter")
                .withStyle(ChatFormatting.GRAY));
        player.sendSystemMessage(Component.translatable("dungeon.livingadventurers.depth", plot.rank.name(), plot.levels())
                .withStyle(plot.rank.color()));
    }

    public static void reset(ServerPlayer player) {
        MinecraftServer server = player.server;
        ServerLevel dungeon = server.getLevel(DUNGEON);
        if (dungeon == null) return;
        DungeonData data = DungeonData.get(server);
        PartyData.Party party = PartyManager.partyOf(player);
        DungeonData.Plot plot = data.plotFor(party != null ? "party:" + party.id : "player:" + player.getUUID());
        for (ServerPlayer p : playersIn(dungeon, plot)) leave(p);
        DungeonGenerator.generate(dungeon, plot, player);
        data.setDirty();
    }

    public static void leave(ServerPlayer player) {
        MinecraftServer server = player.server;
        ServerLevel fromLevel = player.serverLevel();
        BlockPos fromPos = player.blockPosition();
        DungeonData data = DungeonData.get(server);
        DungeonData.Plot leftPlot = fromLevel.dimension() == DUNGEON ? data.plotAt(fromPos) : null;
        DungeonData.Return back = data.takeReturn(player.getUUID());
        ServerLevel level = server.overworld();
        BlockPos pos = level.getSharedSpawnPos();
        if (back != null) {
            ServerLevel target = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(back.dimension())));
            if (target != null) {
                level = target;
                pos = back.pos();
            }
        }
        player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), 0.0F);
        if (leftPlot != null && leftPlot.cleared && playersIn(fromLevel, leftPlot).isEmpty()) {
            clearDrops(fromLevel, leftPlot);
        }
    }

    static void clearDrops(ServerLevel level, DungeonData.Plot plot) {
        AABB area = box(plot);
        for (net.minecraft.world.entity.item.ItemEntity item : level.getEntitiesOfClass(
                net.minecraft.world.entity.item.ItemEntity.class, area)) {
            item.discard();
        }
        for (net.minecraft.world.entity.ExperienceOrb orb : level.getEntitiesOfClass(
                net.minecraft.world.entity.ExperienceOrb.class, area)) {
            orb.discard();
        }
    }

    /** Once a second: brings back anyone who ended up outside a plot or fell into the void. */
    public static void tick(MinecraftServer server) {
        ServerLevel dungeon = server.getLevel(DUNGEON);
        if (dungeon == null || dungeon.players().isEmpty()) return;
        DungeonData data = DungeonData.get(server);
        for (ServerPlayer player : List.copyOf(dungeon.players())) {
            DungeonData.Plot plot = data.plotAt(player.blockPosition());
            if (plot == null) {
                if (player.getY() < 30 || player.getY() > 126 || player.tickCount > 40) leave(player);
            } else if (player.getY() < 50) {
                BlockPos start = DungeonLayout.cellCenter(plot, 0, 0);
                player.teleportTo(dungeon, start.getX() + 0.5, DungeonLayout.FLOOR + 1, start.getZ() - 0.5, 0.0F, 0.0F);
            }
        }
    }

    // ---- victory ----

    public static void onBossDeath(net.minecraft.world.entity.Mob keeper, ServerLevel level) {
        DungeonData data = DungeonData.get(level.getServer());
        DungeonData.Plot plot = data.plotAt(keeper.blockPosition());
        if (plot == null) return;
        plot.cleared = true;
        data.setDirty();
        for (WardCrystal crystal : level.getEntitiesOfClass(WardCrystal.class, box(plot))) crystal.discard();
        for (net.minecraft.world.entity.Mob mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box(plot), m -> m.getTags().contains("keeper_minion"))) mob.discard();
        BlockPos center = DungeonLayout.arenaCenter(plot).above();
        level.setBlock(center, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
        net.minecraft.world.RandomizableContainer.setBlockEntityLootTable(level, level.random, center,
                ResourceKey.create(Registries.LOOT_TABLE, LivingAdventurers.id("chests/dungeon_boss")));
        List<ServerPlayer> participants = playersIn(level, plot);
        ServerPlayer opener = keeper.getKillCredit() instanceof ServerPlayer killer && participants.contains(killer)
                ? killer : participants.isEmpty() ? null : participants.get(0);
        int rank = DungeonRank.index(plot.rank);
        if (level.getBlockEntity(center) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
            chest.unpackLootTable(opener);
            List<ItemStack> unique = new java.util.ArrayList<>();
            if (keeper instanceof dev.livingadventurers.mob.CosmicHunterEntity) {
                unique.add(new ItemStack(ModRegistry.SINGULARITY_CORE.get()));
                unique.add(new ItemStack(ModRegistry.VOID_ALLOY_PLATE.get(), 2 + rank / 2));
                unique.add(new ItemStack(ModRegistry.RIFT_MICROCHIP.get(), 1 + rank / 2));
            } else if (keeper instanceof AbyssalCoreSlimeEntity) {
                unique.add(new ItemStack(ModRegistry.ABYSSAL_HEART.get()));
                unique.add(new ItemStack(ModRegistry.ABYSSAL_SHARD.get(), 2 + rank / 2));
            } else if (keeper instanceof BoneDemonEntity) {
                unique.add(new ItemStack(ModRegistry.BONE_DEMON_HEART.get()));
                unique.add(new ItemStack(ModRegistry.DEMON_BONE.get(), 1 + rank / 2));
            } else if (keeper instanceof BabaYagaHutEntity) {
                unique.add(new ItemStack(ModRegistry.HUT_HEAD.get()));
                unique.add(new ItemStack(ModRegistry.HUT_EMBER.get(), 1 + rank / 2 + level.random.nextInt(2)));
                unique.add(new ItemStack(ModRegistry.HUT_HEARTH.get()));
                var pool = dev.livingadventurers.alchemy.GrannyBrew.ingredients();
                for (int i = 0; i < (rank >= 3 ? 2 : 1); i++) unique.add(new ItemStack(pool.get(level.random.nextInt(pool.size()))));
            } else {
                unique.add(new ItemStack(ModRegistry.KEEPER_HEAD.get()));
                unique.add(new ItemStack(ModRegistry.KEEPER_CORE.get(), rank >= 3 ? 2 : 1));
            }
            int minerals = switch (rank) {
                case 0 -> 1;
                case 1, 2 -> 1 + level.random.nextInt(2);
                case 3 -> 2 + level.random.nextInt(2);
                default -> 3;
            };
            if (keeper instanceof KeeperEntity) unique.add(new ItemStack(ModRegistry.KEEPER_MINERAL.get(), minerals));
            DungeonLoot.put(chest, unique, level.random);
        }
        buildExit(level, plot, rank);
        long cooldown = Config.DUNGEON_REWARD_COOLDOWN.get() * 1200L;
        for (ServerPlayer player : participants) {
            QuestManager.onDungeonCleared(player, plot.rank, net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(keeper.getType()).toString());
            QuestManager.popup(player, net.minecraft.network.chat.Component.translatable("title.livingadventurers.dungeon_cleared").withStyle(net.minecraft.ChatFormatting.GOLD, net.minecraft.ChatFormatting.BOLD),
                    net.minecraft.network.chat.Component.literal("✦ " + plot.rank + " ✦").withStyle(net.minecraft.ChatFormatting.AQUA));
            player.sendSystemMessage(Component.translatable("dungeon.livingadventurers.cleared").withStyle(ChatFormatting.GOLD));
            if (level.getGameTime() - data.lastReward(player.getUUID()) < cooldown) {
                player.sendSystemMessage(Component.translatable("dungeon.livingadventurers.no_reward"));
                continue;
            }
            data.markRewarded(player.getUUID(), level.getGameTime());
            int tier = DungeonRank.index(plot.rank);
            QuestManager.give(player, new ItemStack(ModRegistry.GUILD_SEAL.get(), 1 + tier));
            QuestManager.give(player, Magestone.TRUE.stack(1 + tier));
            if (tier >= 1) QuestManager.give(player, Magestone.BLACK.stack((tier + 1) / 2));
            ItemStack relic = RelicPool.roll(plot.rank, level.random);
            if (!relic.isEmpty()) QuestManager.give(player, relic);
        }
    }

    /** 5x5 return portal beside the boss chest. */
    private static void buildExit(ServerLevel level, DungeonData.Plot plot, int rank) {
        BlockPos c = DungeonLayout.arenaCenter(plot).offset(5, 0, 0);
        var frame = ModRegistry.PORTAL_FRAME.get().defaultBlockState().setValue(DungeonBlocks.PortalFrame.STONE, DungeonBlocks.FrameStone.TRUE);
        var portal = ModRegistry.DUNGEON_PORTAL.get().defaultBlockState().setValue(DungeonBlocks.Portal.RANK, rank);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                level.setBlock(c.offset(x, 0, z), Math.abs(x) == 2 || Math.abs(z) == 2 ? frame : portal, 3);
                level.setBlock(c.offset(x, 1, z), Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    private static AABB box(DungeonData.Plot plot) {
        return new AABB(plot.ox() - 2, 40, plot.oz() - 2, plot.ox() + DungeonLayout.WIDTH, 126, plot.oz() + DungeonLayout.DEPTH);
    }

    private static List<ServerPlayer> playersIn(ServerLevel level, DungeonData.Plot plot) {
        return level.getEntitiesOfClass(ServerPlayer.class, box(plot), p -> !p.isSpectator());
    }

    @Nullable
    public static DungeonData.Plot plotOf(net.minecraft.world.entity.Entity keeper) {
        return keeper.level() instanceof ServerLevel level ? DungeonData.get(level.getServer()).plotAt(keeper.blockPosition()) : null;
    }

    static final int BOSS_COUNT = 5;
    /** Boss ids by index: 0 keeper, 1 hut, 2 bone demon, 3 abyssal core slime, 4 cosmic hunter. */
    public static final String[] BOSS_IDS = {"livingadventurers:keeper", "livingadventurers:baba_yaga_hut",
            "livingadventurers:bone_demon", "livingadventurers:abyssal_core_slime", "livingadventurers:cosmic_hunter"};

    public static int bossIndex(String id) {
        for (int i = 0; i < BOSS_IDS.length; i++) if (BOSS_IDS[i].equals(id)) return i;
        return -1;
    }

    /** Which bosses may guard a dungeon of this rank. */
    public static int[] bossPool(AdventurerRank rank) {
        return switch (DungeonRank.index(rank)) {
            case 0, 1 -> new int[]{0, 1};
            case 2 -> new int[]{1, 2, 3};
            default -> new int[]{2, 3, 4};
        };
    }

    private DungeonManager() {}
}
