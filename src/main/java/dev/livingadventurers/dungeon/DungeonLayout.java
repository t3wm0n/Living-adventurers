package dev.livingadventurers.dungeon;

import net.minecraft.core.BlockPos;

/** Geometry of a plot: 2 to 6 stacked 9x9 mazes joined by ramps, and a boss arena beside the top one. */
public final class DungeonLayout {
    public static final int N = 9;
    public static final int PITCH = 4;
    public static final int FLOOR = 64;
    public static final int MAZE = N * PITCH + 1;
    public static final int ARENA_CX = 18;
    public static final int ARENA_SIZE = 37;
    public static final int ARENA_Z = MAZE;
    public static final int WIDTH = MAZE;
    public static final int DEPTH = MAZE + ARENA_SIZE + 1;
    public static final int LEVEL_H = 5;

    public static int levelY(int level) {
        return FLOOR + LEVEL_H * level;
    }

    public static int arenaFloor(DungeonData.Plot plot) {
        return FLOOR + LEVEL_H * (plot.levels() - 1);
    }

    public static BlockPos cellCenter(DungeonData.Plot plot, int level, int cx, int cz) {
        return new BlockPos(plot.ox() + cx * PITCH + 2, levelY(level), plot.oz() + cz * PITCH + 2);
    }

    public static BlockPos cellCenter(DungeonData.Plot plot, int cx, int cz) {
        return new BlockPos(plot.ox() + cx * PITCH + 2, FLOOR, plot.oz() + cz * PITCH + 2);
    }

    /** Side of the square arena: the keeper fights on the widest one. */
    public static int arenaSize(DungeonData.Plot plot) {
        return switch (plot.boss()) {
            case 1 -> 29;
            case 2, 3, 4 -> 31;
            default -> ARENA_SIZE;
        };
    }

    public static int arenaHeight(DungeonData.Plot plot) {
        return switch (plot.boss()) {
            case 0 -> 12;
            case 4 -> 13;
            default -> 11;
        };
    }

    public static BlockPos arenaCenter(DungeonData.Plot plot) {
        return new BlockPos(plot.ox() + ARENA_CX, arenaFloor(plot), plot.oz() + ARENA_Z + arenaSize(plot) / 2);
    }

    /** Tops of the five ward pillars; a crystal floats one block above each. */
    public static BlockPos[] pillars(DungeonData.Plot plot) {
        BlockPos c = arenaCenter(plot);
        BlockPos[] result = new BlockPos[5];
        for (int i = 0; i < 5; i++) {
            double angle = Math.PI / 2.0 + i * Math.PI * 2.0 / 5.0;
            result[i] = c.offset((int) Math.round(Math.cos(angle) * 9), 4, (int) Math.round(Math.sin(angle) * 9));
        }
        return result;
    }

    public static BlockPos portal(DungeonData.Plot plot) {
        return new BlockPos(plot.ox() + 3, FLOOR + 1, plot.oz() + 3);
    }

    private DungeonLayout() {}
}
