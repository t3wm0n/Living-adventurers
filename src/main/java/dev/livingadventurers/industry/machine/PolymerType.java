package dev.livingadventurers.industry.machine;

import net.minecraft.ChatFormatting;

/** The 3 filament polymers powering the 4x4x4 Atomic Assembler 3D Printer. */
public enum PolymerType {
    CARBON("carbon_polymer", 0xFF7A8698, ChatFormatting.GRAY),
    FERRO("ferro_gel", 0xFF45C8D8, ChatFormatting.AQUA),
    AETHER("aether_resin", 0xFFB86BFF, ChatFormatting.LIGHT_PURPLE);

    private final String id;
    private final int color;
    private final ChatFormatting chatColor;

    PolymerType(String id, int color, ChatFormatting chatColor) {
        this.id = id;
        this.color = color;
        this.chatColor = chatColor;
    }

    public String id() { return id; }
    public int color() { return color; }
    public ChatFormatting chatColor() { return chatColor; }
}
