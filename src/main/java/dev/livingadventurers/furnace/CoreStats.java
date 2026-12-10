package dev.livingadventurers.furnace;

/** Effects of the 3x3 core blocks under the furnace. Order: flame, frost, storm, soul, arcane. */
public record CoreStats(double speed, double heatGain, double damage, double burnRate, double doubleChance) {
    public static final double BASE_BURN = 4.0;

    public static CoreStats of(int flame, int frost, int storm, int soul, int arcane) {
        double speed = Math.max(0.15, 1 + 0.10 * flame - 0.10 * frost + 0.20 * storm - 0.15 * soul);
        double heat = Math.max(0.10, 1 + 0.10 * flame - 0.10 * frost);
        double damage = Math.max(0.0, 1 + 0.20 * flame - 0.15 * frost - 0.05 * arcane);
        double burn = BASE_BURN * Math.max(0.10, 1 + 0.10 * flame + 0.20 * storm - 0.10 * soul + 0.25 * arcane);
        double dup = Math.min(0.63, 0.07 * arcane);
        return new CoreStats(speed, heat, damage, burn, dup);
    }
}
