package dev.livingadventurers.dungeon;

import dev.livingadventurers.core.AdventurerRank;

import javax.annotation.Nullable;

/** Dungeon difficulty B..SSS: depth, portal price (common, pure, true stones; always 16) and monster strength. */
public final class DungeonRank {
    public static final AdventurerRank[] RANKS = {AdventurerRank.B, AdventurerRank.A, AdventurerRank.S, AdventurerRank.SS, AdventurerRank.SSS};
    private static final int[][] COST = {{16, 0, 0}, {8, 8, 0}, {4, 12, 0}, {4, 8, 4}, {0, 12, 4}};

    public static int index(AdventurerRank rank) {
        return Math.max(0, Math.min(RANKS.length - 1, rank.ordinal() - AdventurerRank.B.ordinal()));
    }

    public static AdventurerRank rank(int index) {
        return RANKS[Math.max(0, Math.min(RANKS.length - 1, index))];
    }

    public static int levels(AdventurerRank rank) {
        return 2 + index(rank);
    }

    public static int[] cost(AdventurerRank rank) {
        return COST[index(rank)];
    }

    @Nullable
    public static AdventurerRank match(int common, int pure, int trueStones) {
        for (int i = 0; i < COST.length; i++) {
            if (COST[i][0] == common && COST[i][1] == pure && COST[i][2] == trueStones) return RANKS[i];
        }
        return null;
    }

    private DungeonRank() {}
}
