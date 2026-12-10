package dev.livingadventurers.abyss;

public enum CauldronFluid {
    EMPTY, WATER, LAVA, SNOW, ICHOR, FLUX;

    public static CauldronFluid byName(String name) {
        for (CauldronFluid fluid : values()) {
            if (fluid.name().equals(name)) return fluid;
        }
        return EMPTY;
    }
}
