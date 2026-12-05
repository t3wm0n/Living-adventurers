package dev.livingadventurers.core;

import com.mojang.serialization.Codec;
import dev.livingadventurers.Config;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.List;

public enum CombatStyle implements StringRepresentable {
    WARRIOR(40), ARCHER(22), MAGE(12), PALADIN(8), PRIEST(6), ASSASSIN(7), BARD(3), DARK_MAGE(4);

    public static final Codec<CombatStyle> CODEC = StringRepresentable.fromEnum(CombatStyle::values);

    private final int weight;

    CombatStyle(int weight) {
        this.weight = weight;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public boolean melee() {
        return this == WARRIOR || this == PALADIN || this == ASSASSIN;
    }

    public boolean caster() {
        return this == MAGE || this == PRIEST || this == BARD || this == DARK_MAGE;
    }

    /** The RPG Series classes only appear naturally when their mod is installed. */
    public boolean available() {
        if (Config.STYLES_WITHOUT_MODS.get()) return true;
        ModList mods = ModList.get();
        return switch (this) {
            case PALADIN, PRIEST -> mods.isLoaded("paladins");
            case ASSASSIN -> mods.isLoaded("rogues");
            case BARD, DARK_MAGE -> mods.isLoaded("spell_engine");
            default -> true;
        };
    }

    public static CombatStyle random(RandomSource random) {
        List<CombatStyle> pool = new ArrayList<>();
        int total = 0;
        for (CombatStyle style : values()) {
            if (style.available()) {
                pool.add(style);
                total += style.weight;
            }
        }
        int roll = random.nextInt(total);
        for (CombatStyle style : pool) {
            roll -= style.weight;
            if (roll < 0) return style;
        }
        return WARRIOR;
    }

    public static CombatStyle byIndex(int index) {
        return values()[Math.floorMod(index, values().length)];
    }
}
