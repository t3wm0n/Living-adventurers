package dev.livingadventurers.dungeon;

import net.minecraft.core.BlockPos;

/** Fixed geometry of a plot: three stacked 9x9 mazes joined by ramps, and a boss arena beside the top one. */
public final class DungeonLayout {
    public static final int N = 9;
    public static final int PITCH = 4;
    public static final int FLOOR = 64;
    public static final int MAZE = N * PITCH + 1;
    public static final int ARENA_X = 6;
    public static final int ARENA_SIZE = 25;
    public static final int ARENA_Z = MAZE;
    public static final int WIDTH = MAZE;
    public static final int DEPTH = MAZE + ARENA_SIZE + 1;
    public static final int ARENA_HEIGHT = 9;
    public static final int LEVELS = 3;
    public static final int LEVEL_H = 5;
    public static final int ARENA_FLOOR = FLOOR + LEVEL_H * (LEVELS - 1);

    public static int levelY(int level) {
        return FLOOR + LEVEL_H * level;
    }

    public static BlockPos cellCenter(DungeonData.Plot plot, int level, int cx, int cz) {
        return new BlockPos(plot.ox() + cx * PITCH + 2, levelY(level), plot.oz() + cz * PITCH + 2);
    }

    public static BlockPos cellCenter(DungeonData.Plot plot, int cx, int cz) {
        return new BlockPos(plot.ox() + cx * PITCH + 2, FLOOR, plot.oz() + cz * PITCH + 2);
    }

    public static BlockPos arenaCenter(DungeonData.Plot plot) {
        return new BlockPos(plot.ox() + ARENA_X + ARENA_SIZE / 2, ARENA_FLOOR, plot.oz() + ARENA_Z + ARENA_SIZE / 2);
    }

    public static BlockPos[] switches(DungeonData.Plot plot) {
        BlockPos c = arenaCenter(plot);
        return new BlockPos[] {c.offset(-9, 1, 0), c.offset(9, 1, 0), c.offset(0, 1, 9)};
    }

    public static BlockPos portal(DungeonData.Plot plot) {
        return new BlockPos(plot.ox() + 3, FLOOR + 1, plot.oz() + 3);
    }

    private DungeonLayout() {}
}
