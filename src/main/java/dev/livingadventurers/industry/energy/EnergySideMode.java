package dev.livingadventurers.industry.energy;

import net.minecraft.ChatFormatting;

/** Per-face RF I/O mode configured with the Industrial Wrench. */
public enum EnergySideMode {
    INPUT("input", "short_in", ChatFormatting.AQUA),
    OUTPUT("output", "short_out", ChatFormatting.GOLD),
    DISABLED("disabled", "short_off", ChatFormatting.DARK_GRAY);

    private final String langKey;
    private final String shortKey;
    private final ChatFormatting color;

    EnergySideMode(String langKey, String shortKey, ChatFormatting color) {
        this.langKey = langKey;
        this.shortKey = shortKey;
        this.color = color;
    }

    public String langKey() {
        return langKey;
    }

    public String shortKey() {
        return shortKey;
    }

    public ChatFormatting color() {
        return color;
    }

    /** Full 3-way cycle for Energy Cells (Input -> Output -> Disabled). */
    public EnergySideMode nextFull() {
        return switch (this) {
            case INPUT -> OUTPUT;
            case OUTPUT -> DISABLED;
            case DISABLED -> INPUT;
        };
    }

    /** 2-way toggle for RF consumers/machines (Input <-> Disabled). */
    public EnergySideMode toggleInputOnly() {
        return this == INPUT ? DISABLED : INPUT;
    }

    public static EnergySideMode byOrdinal(int idx) {
        EnergySideMode[] vals = values();
        return vals[Math.floorMod(idx, vals.length)];
    }
}
