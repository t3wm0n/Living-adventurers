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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.List;

/** Entering, leaving and finishing the labyrinth. Every group has its own plot in a separate dimension. */
public final class DungeonManager {
    public static final ResourceKey<Level> DUNGEON = ResourceKey.create(Registries.DIMENSION, LivingAdventurers.id("dungeon"));

    public static void use(ServerPlayer player) {
        if (player.level().dimension() == DUNGEON) leave(player);
        else enter(player, false);
    }

    public static void enter(ServerPlayer player, boolean bypass) {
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
            AdventurerRank needed = AdventurerRank.values()[Math.min(Config.DUNGEON_MIN_RANK.get(), AdventurerRank.values().length - 1)];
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
            DungeonGenerator.generate(dungeon, plot);
            data.setDirty();
        }
        data.setReturn(player.getUUID(), new DungeonData.Return(player.level().dimension().location().toString(), player.blockPosition()));
        BlockPos start = DungeonLayout.cellCenter(plot, 0, 0);
        player.teleportTo(dungeon, start.getX() + 0.5, DungeonLayout.FLOOR + 1, start.getZ() - 0.5, 0.0F, 0.0F);
        player.sendSystemMessage(Component.translatable(occupied ? "dungeon.livingadventurers.join" : "dungeon.livingadventurers.enter")
                .withStyle(ChatFormatting.GRAY));
    }

    public static void reset(ServerPlayer player) {
        MinecraftServer server = player.server;
        ServerLevel dungeon = server.getLevel(DUNGEON);
        if (dungeon == null) return;
        DungeonData data = DungeonData.get(server);
        PartyData.Party party = PartyManager.partyOf(player);
        DungeonData.Plot plot = data.plotFor(party != null ? "party:" + party.id : "player:" + player.getUUID());
        for (ServerPlayer p : playersIn(dungeon, plot)) leave(p);
        DungeonGenerator.generate(dungeon, plot);
        data.setDirty();
    }

    public static void leave(ServerPlayer player) {
        MinecraftServer server = player.server;
        DungeonData.Return back = DungeonData.get(server).takeReturn(player.getUUID());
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
    }

    /** Once a second: brings back anyone who ended up outside a plot or fell into the void. */
    public static void tick(MinecraftServer server) {
        ServerLevel dungeon = server.getLevel(DUNGEON);
        if (dungeon == null || dungeon.players().isEmpty()) return;
        DungeonData data = DungeonData.get(server);
        for (ServerPlayer player : List.copyOf(dungeon.players())) {
            DungeonData.Plot plot = data.plotAt(player.blockPosition());
            if (plot == null) {
                if (player.getY() < 30 || player.getY() > 100 || player.tickCount > 40) leave(player);
            } else if (player.getY() < 50) {
                BlockPos start = DungeonLayout.cellCenter(plot, 0, 0);
                player.teleportTo(dungeon, start.getX() + 0.5, DungeonLayout.FLOOR + 1, start.getZ() - 0.5, 0.0F, 0.0F);
            }
        }
    }

    // ---- arena mechanism ----

    static void pressed(ServerLevel level, BlockPos pos) {
        DungeonData.Plot plot = DungeonData.get(level.getServer()).plotAt(pos);
        if (plot == null) return;
        int count = 0;
        for (BlockPos p : DungeonLayout.switches(plot)) {
            BlockState state = level.getBlockState(p);
            if (state.is(ModRegistry.ARENA_SWITCH.get()) && state.getValue(DungeonBlocks.ArenaSwitch.PRESSED)) count++;
        }
        plot.pressed = count;
        if (count >= DungeonLayout.switches(plot).length) {
            for (KeeperEntity keeper : level.getEntitiesOfClass(KeeperEntity.class, box(plot))) keeper.dropShield();
        } else {
            for (ServerPlayer p : playersIn(level, plot)) {
                p.displayClientMessage(Component.translatable("dungeon.livingadventurers.switch", count,
                        DungeonLayout.switches(plot).length), true);
            }
        }
    }

    /** Called when the keeper raises its shield again: every mechanism is armed anew. */
    static void rearm(ServerLevel level, KeeperEntity keeper) {
        DungeonData.Plot plot = DungeonData.get(level.getServer()).plotAt(keeper.blockPosition());
        if (plot == null) return;
        plot.pressed = 0;
        for (BlockPos p : DungeonLayout.switches(plot)) {
            BlockState state = level.getBlockState(p);
            if (state.is(ModRegistry.ARENA_SWITCH.get())) level.setBlock(p, state.setValue(DungeonBlocks.ArenaSwitch.PRESSED, false), 3);
        }
    }

    // ---- victory ----

    static void onBossDeath(KeeperEntity keeper, ServerLevel level) {
        DungeonData data = DungeonData.get(level.getServer());
        DungeonData.Plot plot = data.plotAt(keeper.blockPosition());
        if (plot == null) return;
        plot.cleared = true;
        data.setDirty();
        BlockPos center = DungeonLayout.arenaCenter(plot).above();
        level.setBlock(center, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
        net.minecraft.world.RandomizableContainer.setBlockEntityLootTable(level, level.random, center,
                ResourceKey.create(Registries.LOOT_TABLE, LivingAdventurers.id("chests/dungeon_boss")));
        long cooldown = Config.DUNGEON_REWARD_COOLDOWN.get() * 1200L;
        for (ServerPlayer player : playersIn(level, plot)) {
            player.sendSystemMessage(Component.translatable("dungeon.livingadventurers.cleared").withStyle(ChatFormatting.GOLD));
            if (level.getGameTime() - data.lastReward(player.getUUID()) < cooldown) {
                player.sendSystemMessage(Component.translatable("dungeon.livingadventurers.no_reward"));
                continue;
            }
            data.markRewarded(player.getUUID(), level.getGameTime());
            QuestManager.give(player, new ItemStack(ModRegistry.GUILD_SEAL.get(), 2));
            QuestManager.give(player, Magestone.TRUE.stack(3));
            QuestManager.give(player, Magestone.BLACK.stack(1));
            ItemStack relic = RelicPool.roll(AdventurerRank.SS, level.random);
            if (!relic.isEmpty()) QuestManager.give(player, relic);
        }
    }

    private static AABB box(DungeonData.Plot plot) {
        return new AABB(plot.ox() - 2, 40, plot.oz() - 2, plot.ox() + DungeonLayout.WIDTH, 90, plot.oz() + DungeonLayout.DEPTH);
    }

    private static List<ServerPlayer> playersIn(ServerLevel level, DungeonData.Plot plot) {
        return level.getEntitiesOfClass(ServerPlayer.class, box(plot), p -> !p.isSpectator());
    }

    @Nullable
    static DungeonData.Plot plotOf(KeeperEntity keeper) {
        return keeper.level() instanceof ServerLevel level ? DungeonData.get(level.getServer()).plotAt(keeper.blockPosition()) : null;
    }

    private DungeonManager() {}
}
