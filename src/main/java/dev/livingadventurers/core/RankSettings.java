package dev.livingadventurers.core;

import net.minecraft.util.RandomSource;

import java.util.EnumMap;
import java.util.Map;

/** Values come from data/livingadventurers/rank_settings/*.json; these are fallbacks. */
public record RankSettings(double weight, double health, double damage, double armor,
                           int groupMin, int groupMax, int xpToNext, int enchantLevel) {
    private static final Map<AdventurerRank, RankSettings> DEFAULTS = new EnumMap<>(AdventurerRank.class);
    private static final Map<AdventurerRank, RankSettings> LOADED = new EnumMap<>(AdventurerRank.class);

    static {
        double[] weights = {35, 25, 18, 12, 6, 3, 0.7, 0.3};
        double[] health = {1.0, 1.2, 1.5, 1.8, 2.3, 3.0, 8.0, 12.0};
        double[] damage = {1.0, 1.1, 1.25, 1.4, 1.65, 2.0, 2.5, 3.0};
        double[] armor = {1.0, 1.15, 1.3, 1.5, 1.75, 2.0, 2.5, 3.0};
        int[] xp = {100, 250, 500, 900, 1500, 2500, 4000, 0};
        int[] enchant = {0, 0, 5, 10, 18, 25, 30, 40};
        for (AdventurerRank rank : AdventurerRank.values()) {
            int i = rank.ordinal();
            int max = rank.isBoss() ? 1 : rank.atLeast(AdventurerRank.A) ? 2 : 3;
            DEFAULTS.put(rank, new RankSettings(weights[i], health[i], damage[i], armor[i], 1, max, xp[i], enchant[i]));
        }
    }

    public static RankSettings get(AdventurerRank rank) {
        return LOADED.getOrDefault(rank, DEFAULTS.get(rank));
    }

    static void reset() {
        LOADED.clear();
    }

    static void put(AdventurerRank rank, RankSettings settings) {
        LOADED.put(rank, settings);
    }

    public static AdventurerRank roll(RandomSource random) {
        double total = 0;
        for (AdventurerRank rank : AdventurerRank.values()) total += get(rank).weight();
        double roll = random.nextDouble() * total;
        for (AdventurerRank rank : AdventurerRank.values()) {
            roll -= get(rank).weight();
            if (roll < 0) return rank;
        }
        return AdventurerRank.E;
    }

    public int rollGroupSize(RandomSource random) {
        return groupMin + random.nextInt(Math.max(1, groupMax - groupMin + 1));
    }
}
