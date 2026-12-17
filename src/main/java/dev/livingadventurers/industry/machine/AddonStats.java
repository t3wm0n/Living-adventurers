package dev.livingadventurers.industry.machine;

/**
 * Aggregated bonuses from up to 4 compact 1/4-block Mini-Addons snapped into the 2x2 rear mounting grid:
 * - Speed: +50% speed, x2 RF/t per addon (exponential!)
 * - Resonance: +12% bonus / secondary output chance (max 48%), x2 RF/t per addon (exponential!)
 * - Efficiency: -20% RF/t per addon (min 25% of multiplied cost)
 * - Capacity: +100% RF buffer & input rate per addon
 */
public record AddonStats(int speedCount, int effCount, int capCount, int resCount) {
    public static final int MAX_ADDONS = 4;
    public static final AddonStats NONE = new AddonStats(0, 0, 0, 0);

    public static AddonStats fromSlots(AddonType[] slots) {
        if (slots == null) return NONE;
        int speed = 0, eff = 0, cap = 0, res = 0;
        for (AddonType t : slots) {
            if (t == null) continue;
            switch (t) {
                case SPEED -> speed++;
                case EFFICIENCY -> eff++;
                case CAPACITY -> cap++;
                case RESONANCE -> res++;
            }
        }
        return new AddonStats(speed, eff, cap, res);
    }

    public int total() { return speedCount + effCount + capCount + resCount; }
    public double speedMultiplier() { return 1.0 + 0.5 * speedCount; }

    /** Exponential 2^(speed + resonance) scaling, mitigated by Efficiency addons (-20% each, floor 25%). */
    public double energyMultiplier() {
        double expScale = Math.pow(2.0, speedCount + resCount);
        double effDiscount = Math.max(0.25, 1.0 - 0.20 * effCount);
        return expScale * effDiscount;
    }

    public double capacityMultiplier() { return 1.0 + 1.0 * capCount; }

    /** +12% chance per Resonance addon (max 48% at 4 addons). */
    public float bonusChance() { return Math.min(0.48F, 0.12F * resCount); }

    public int pack() {
        return (speedCount & 7) | ((effCount & 7) << 3) | ((capCount & 7) << 6) | ((resCount & 7) << 9);
    }

    public static AddonStats unpack(int packed) {
        return new AddonStats(packed & 7, (packed >>> 3) & 7, (packed >>> 6) & 7, (packed >>> 9) & 7);
    }
}
