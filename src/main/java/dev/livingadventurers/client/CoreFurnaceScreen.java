package dev.livingadventurers.client;

import dev.livingadventurers.furnace.CoreFurnaceMenu;
import dev.livingadventurers.furnace.CoreStats;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

public class CoreFurnaceScreen extends AbstractContainerScreen<CoreFurnaceMenu> {
    public CoreFurnaceScreen(CoreFurnaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 176;
        inventoryLabelY = 82;
    }

    private CoreStats stats() {
        return CoreStats.of(menu.data(6), menu.data(7), menu.data(8), menu.data(9), menu.data(10), menu.data(12) == 1, menu.data(13) == 1);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF161212);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF3B302C);
        g.fill(x + 3, y + 3, x + imageWidth - 3, y + 78, 0xFF2A2220);
        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF0E0B0B);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF4A3E39);
        }
        for (int i = 0; i < 4; i++) {
            int bx = x + 35 + i * 24, by = y + 40;
            int w = Math.min(16, menu.data(2 + i) * 16 / 1000);
            g.fill(bx, by, bx + 16, by + 6, 0xFF0E0B0B);
            g.fill(bx + 1, by + 1, bx + 1 + Math.max(0, w - 2), by + 5, 0xFFE8A030);
        }
        int fuel = menu.data(0) * 16 / 1000;
        g.fill(x + 8, y + 58, x + 24, y + 63, 0xFF0E0B0B);
        g.fill(x + 9, y + 59, x + 9 + Math.max(0, fuel - 2), y + 62, 0xFFFF5A1E);
        int heat = menu.data(1) * 54 / 1000;
        g.fill(x + 150, y + 18, x + 160, y + 74, 0xFF0E0B0B);
        g.fill(x + 151, y + 73 - heat, x + 159, y + 73, heat > 36 ? 0xFFE02A1A : 0xFFE8892A);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, 0xFFE0D0C0, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFFB0A090, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (mouseX >= leftPos + 146 && mouseX <= leftPos + 164 && mouseY >= topPos + 14 && mouseY <= topPos + 78) {
            CoreStats s = stats();
            g.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.livingadventurers.core_furnace.heat", menu.data(1) / 10),
                    Component.translatable("gui.livingadventurers.core_furnace.speed", String.format("%.2f", s.speed())),
                    Component.translatable("gui.livingadventurers.core_furnace.heat_gain", String.format("%.2f", s.heatGain())),
                    Component.translatable("gui.livingadventurers.core_furnace.damage", String.format("%.2f", s.damage())),
                    Component.translatable("gui.livingadventurers.core_furnace.fuel", String.format("%.2f", s.burnRate())),
                    Component.translatable("gui.livingadventurers.core_furnace.double", Math.round(s.doubleChance() * 100)),
                    Component.translatable("gui.livingadventurers.core_furnace.modules", menu.data(12) == 1 ? "+" : "-", menu.data(13) == 1 ? "+" : "-"),
                    Component.translatable("gui.livingadventurers.core_furnace.below", menu.data(6), menu.data(7), menu.data(8), menu.data(9), menu.data(10))),
                    mouseX, mouseY);
        }
    }
}
