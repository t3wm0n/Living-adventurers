package dev.livingadventurers.core;

import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.util.StringRepresentable;

public enum AdventurerRank implements StringRepresentable {
    E(ChatFormatting.GRAY), D(ChatFormatting.WHITE), C(ChatFormatting.GREEN), B(ChatFormatting.AQUA),
    A(ChatFormatting.BLUE), S(ChatFormatting.LIGHT_PURPLE), SS(ChatFormatting.GOLD), SSS(ChatFormatting.RED);

    public static final Codec<AdventurerRank> CODEC = StringRepresentable.fromEnum(AdventurerRank::values);

    private final ChatFormatting color;

    AdventurerRank(ChatFormatting color) {
        this.color = color;
    }

    public ChatFormatting color() {
        return color;
    }

    @Override
    public String getSerializedName() {
        return name();
    }

    public AdventurerRank next() {
        return byIndex(ordinal() + 1);
    }

    public boolean atLeast(AdventurerRank other) {
        return ordinal() >= other.ordinal();
    }

    /** SS and SSS fight as bosses. */
    public boolean isBoss() {
        return atLeast(SS);
    }

    public static AdventurerRank byIndex(int index) {
        return values()[Math.max(0, Math.min(values().length - 1, index))];
    }

    public static AdventurerRank parse(String name, AdventurerRank fallback) {
        for (AdventurerRank rank : values()) {
            if (rank.name().equalsIgnoreCase(name)) return rank;
        }
        return fallback;
    }
}
