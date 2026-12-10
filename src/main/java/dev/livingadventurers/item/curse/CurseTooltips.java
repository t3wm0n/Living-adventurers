package dev.livingadventurers.item.curse;

import net.minecraft.network.chat.Component;

import java.util.List;

final class CurseTooltips {
    static void add(List<Component> out, String id, int pos, boolean neg) {
        String base = "tooltip.livingadventurers." + id;
        out.add(Component.translatable(base + ".title"));
        for (int i = 1; i <= pos; i++) out.add(Component.translatable(base + ".pos" + i));
        if (neg) out.add(Component.translatable(base + ".neg"));
    }

    private CurseTooltips() {}
}
