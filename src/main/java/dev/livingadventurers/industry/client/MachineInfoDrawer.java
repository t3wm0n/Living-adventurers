package dev.livingadventurers.industry.client;

import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.machine.AddonStats;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Draws the toggleable [ i ] Detailed Info & Connected Addons panel on the right edge of Stage 3 machine GUIs. */
public final class MachineInfoDrawer {
    public static final int PANEL_W = 132;
    public static final int PANEL_H = 122;

    public static void drawBg(GuiGraphics g, int leftPos, int topPos, int imageWidth, int borderCol, int bgCol) {
        int px = leftPos + imageWidth + 2;
        int py = topPos + 26;
        g.fill(px, py, px + PANEL_W, py + PANEL_H, 0xFF0D1018);
        g.fill(px + 1, py + 1, px + PANEL_W - 1, py + PANEL_H - 1, borderCol);
        g.fill(px + 3, py + 3, px + PANEL_W - 3, py + PANEL_H - 3, bgCol);
    }

    public static void drawLabels(GuiGraphics g, Font font, int imageWidth, int storedRf, int maxRf,
                                  int rfPerTick, AddonStats addons, int volPct) {
        int ix = imageWidth + 8;
        int iy = 32;
        g.drawString(font, Component.translatable("gui.livingadventurers.energy.info_title"), ix, iy, 0xFFFFD86A, false);
        g.drawString(font, EnergyUtil.formatRf(storedRf) + "/" + EnergyUtil.formatRf(maxRf), ix, iy + 11, 0xFF7BE8FF, false);
        g.drawString(font, String.format("x%.1f | %d RF/t", addons.speedMultiplier(), rfPerTick), ix, iy + 22, 0xFF6EF59A, false);
        g.drawString(font, Component.translatable("gui.livingadventurers.info.addons_header", addons.total()), ix, iy + 36, 0xFFD8E6F8, false);

        if (addons.total() == 0) {
            g.drawString(font, Component.translatable("gui.livingadventurers.info.addons_none"), ix, iy + 48, 0xFF8892A4, false);
        } else {
            int rowY = iy + 48;
            if (addons.speedCount() > 0) {
                g.drawString(font, Component.translatable("gui.livingadventurers.info.addon_speed", addons.speedCount()), ix, rowY, 0xFFFFE066, false);
                rowY += 11;
            }
            if (addons.effCount() > 0) {
                g.drawString(font, Component.translatable("gui.livingadventurers.info.addon_eff", addons.effCount()), ix, rowY, 0xFF6EF59A, false);
                rowY += 11;
            }
            if (addons.capCount() > 0) {
                g.drawString(font, Component.translatable("gui.livingadventurers.info.addon_cap", addons.capCount()), ix, rowY, 0xFF7BE8FF, false);
                rowY += 11;
            }
            if (addons.resCount() > 0) {
                g.drawString(font, Component.translatable("gui.livingadventurers.info.addon_res", addons.resCount()), ix, rowY, 0xFFDF8BFF, false);
            }
        }
        g.drawString(font, Component.translatable("gui.livingadventurers.volume.short", volPct), ix, iy + 98, 0xFF9FB0C2, false);
    }

    private MachineInfoDrawer() {}
}
