package dev.livingadventurers.entity;

import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.core.CombatStyle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

public final class AdventurerSpawner {
    /** Dry, solid surface position in the column, or null. */
    @Nullable
    public static BlockPos surface(ServerLevel level, int x, int z) {
        BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        BlockPos below = pos.below();
        if (!level.getFluidState(below).isEmpty() || !level.getFluidState(pos).isEmpty()) return null;
        if (!level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)) return null;
        return level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty() ? pos : null;
    }

    @Nullable
    public static AdventurerEntity spawn(ServerLevel level, BlockPos pos, AdventurerRank rank, CombatStyle style,
                                         Optional<UUID> group, Optional<UUID> base) {
        AdventurerEntity entity = ModRegistry.ADVENTURER.get().create(level);
        if (entity == null) return null;
        entity.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
        entity.initialize(rank, style, group, base);
        level.addFreshEntity(entity);
        return entity;
    }

    /** Spawns one group; companions are the leader's rank or one below. */
    public static int spawnGroup(ServerLevel level, BlockPos center, AdventurerRank rank, int size, Optional<UUID> base) {
        Optional<UUID> group = Optional.of(base.orElseGet(UUID::randomUUID));
        int spawned = 0;
        for (int i = 0; i < size; i++) {
            BlockPos pos = surface(level, center.getX() + level.random.nextInt(5) - 2, center.getZ() + level.random.nextInt(5) - 2);
            if (pos == null) pos = center;
            AdventurerRank own = i == 0 || level.random.nextBoolean() ? rank : AdventurerRank.byIndex(rank.ordinal() - 1);
            if (spawn(level, pos, own, CombatStyle.random(level.random, own), group, base) != null) spawned++;
        }
        return spawned;
    }

    private AdventurerSpawner() {}
}
