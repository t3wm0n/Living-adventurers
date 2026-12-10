package dev.livingadventurers.dungeon;

import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.core.AdventurerRank;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** The 5x5 ring of frame blocks: counts the stones set into it and opens the portal when they match a rank. */
final class PortalRing {
    private static final int SIZE = 16;

    @Nullable
    static BlockPos center(ServerLevel level, BlockPos pos) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) != 2 && Math.abs(dz) != 2) continue;
                BlockPos c = pos.offset(-dx, 0, -dz);
                if (complete(level, c)) return c;
            }
        }
        return null;
    }

    private static boolean frame(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(ModRegistry.PORTAL_FRAME.get());
    }

    private static boolean complete(ServerLevel level, BlockPos c) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2;
                BlockPos p = c.offset(x, 0, z);
                if (edge ? !frame(level, p) : !(level.getBlockState(p).isAir() || level.getBlockState(p).is(ModRegistry.DUNGEON_PORTAL.get()))) return false;
            }
        }
        return true;
    }

    static void check(ServerLevel level, BlockPos pos, Player player) {
        BlockPos c = center(level, pos);
        if (c == null) {
            player.displayClientMessage(Component.translatable("dungeon.livingadventurers.portal.incomplete"), true);
            return;
        }
        int[] count = new int[4];
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) != 2 && Math.abs(z) != 2) continue;
                count[level.getBlockState(c.offset(x, 0, z)).getValue(DungeonBlocks.PortalFrame.STONE).ordinal()]++;
            }
        }
        int filled = count[1] + count[2] + count[3];
        if (filled < SIZE) {
            player.displayClientMessage(Component.translatable("dungeon.livingadventurers.portal.progress", filled, SIZE,
                    count[1], count[2], count[3]), true);
            return;
        }
        AdventurerRank rank = DungeonRank.match(count[1], count[2], count[3]);
        if (rank == null) {
            player.displayClientMessage(Component.translatable("dungeon.livingadventurers.portal.mismatch").withStyle(ChatFormatting.RED), false);
            help(level, pos, player);
            return;
        }
        BlockState portal = ModRegistry.DUNGEON_PORTAL.get().defaultBlockState()
                .setValue(DungeonBlocks.Portal.RANK, DungeonRank.index(rank));
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                BlockPos p = c.offset(x, 0, z);
                if (Math.abs(x) == 2 || Math.abs(z) == 2) {
                    level.setBlock(p, level.getBlockState(p).setValue(DungeonBlocks.PortalFrame.STONE, DungeonBlocks.FrameStone.EMPTY), 3);
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 4, 0.2, 0.3, 0.2, 0.02);
                } else {
                    level.setBlock(p, portal, 3);
                }
            }
        }
        level.playSound(null, c, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 1.0F, 0.6F);
        for (var near : level.getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(c).inflate(12.0))) {
            near.displayClientMessage(Component.translatable("dungeon.livingadventurers.portal.open", rank.name(), DungeonRank.levels(rank))
                    .withStyle(rank.color()), false);
        }
    }

    static void help(ServerLevel level, BlockPos pos, Player player) {
        player.displayClientMessage(Component.translatable("dungeon.livingadventurers.portal.help"), false);
        for (AdventurerRank rank : DungeonRank.RANKS) {
            int[] cost = DungeonRank.cost(rank);
            player.displayClientMessage(Component.translatable("dungeon.livingadventurers.portal.recipe", rank.name(),
                    DungeonRank.levels(rank), cost[0], cost[1], cost[2]).withStyle(rank.color()), false);
        }
    }

    private PortalRing() {}
}
