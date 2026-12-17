package dev.livingadventurers.client;

import dev.livingadventurers.furnace.CoreFurnaceMenu;
import dev.livingadventurers.furnace.CoreStats;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.List;

public class CoreFurnaceScreen extends AbstractContainerScreen<CoreFurnaceMenu> {
    private boolean infoOpen;
    private Button volBtn;
    public CoreFurnaceScreen(CoreFurnaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 176;
        inventoryLabelY = 82;
    }

    @Override
    protected void init() {
        super.init();
        int btnY = topPos + 6;
        if (menu.hasCrucible()) {
            Component label = Component.translatable(menu.isCrucibleMode()
                    ? "gui.livingadventurers.core_furnace.btn_alloy"
                    : "gui.livingadventurers.core_furnace.btn_smelt");
            Component tip = Component.translatable("gui.livingadventurers.core_furnace.btn_tip");
            addRenderableWidget(Button.builder(label, b -> {
                if (minecraft != null && minecraft.gameMode != null) {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CoreFurnaceMenu.BTN_TOGGLE_MODE);
                }
            }).bounds(leftPos + imageWidth + 2, btnY, 62, 18).tooltip(Tooltip.create(tip)).build());
            btnY += 20;
        }
        addRenderableWidget(Button.builder(Component.literal("i"), b -> infoOpen = !infoOpen)
                .bounds(leftPos + imageWidth + 2, btnY, 18, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.info.btn_tip"))).build());
        volBtn = addRenderableWidget(Button.builder(Component.literal("♪" + menu.soundVolumePct() + "%"), b -> {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CoreFurnaceMenu.BTN_CYCLE_VOLUME);
            }
        }).bounds(leftPos + imageWidth + 22, btnY, 42, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.volume.btn_tip"))).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (volBtn != null) volBtn.setMessage(Component.literal("♪" + menu.soundVolumePct() + "%"));
    }

    private CoreStats stats() {
        return CoreStats.of(menu.data(6), menu.data(7), menu.data(8), menu.data(9), menu.data(10),
                menu.data(12) == 1, menu.data(13) == 1);
    }

    private static int tempColor(int tempC) {
        if (tempC >= 3200) return 0xFF7BE8FF;
        if (tempC >= 2200) return 0xFFFFD84A;
        if (tempC >= 1300) return 0xFFFF5A1E;
        return 0xFFE8892A;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF161212);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF3B302C);
        g.fill(x + 3, y + 3, x + imageWidth - 3, y + 79, 0xFF2A2220);

        if (menu.isCrucibleMode()) {
            g.fill(x + 36, y + 20, x + 78, y + 62, 0xFF5A3D24);
            g.fill(x + 37, y + 21, x + 77, y + 61, 0xFF231B19);
        }

        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF0E0B0B);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF4A3E39);
        }

        if (menu.isCrucibleMode()) {
            int bx = x + 82, by = y + 38;
            int w = Math.min(26, menu.data(2) * 26 / 1000);
            g.fill(bx, by, bx + 26, by + 6, 0xFF0E0B0B);
            g.fill(bx + 1, by + 1, bx + 1 + Math.max(0, w - 2), by + 5, 0xFFE8A030);
            int fuel = menu.data(0) * 16 / 1000;
            g.fill(x + 10, y + 53, x + 26, y + 58, 0xFF0E0B0B);
            g.fill(x + 11, y + 54, x + 11 + Math.max(0, fuel - 2), y + 57, 0xFFFF5A1E);
        } else {
            for (int i = 0; i < 4; i++) {
                int bx = x + 35 + i * 24, by = y + 42;
                int w = Math.min(16, menu.data(2 + i) * 16 / 1000);
                g.fill(bx, by, bx + 16, by + 6, 0xFF0E0B0B);
                g.fill(bx + 1, by + 1, bx + 1 + Math.max(0, w - 2), by + 5, 0xFFE8A030);
            }
            int fuel = menu.data(0) * 16 / 1000;
            g.fill(x + 8, y + 60, x + 24, y + 65, 0xFF0E0B0B);
            g.fill(x + 9, y + 61, x + 9 + Math.max(0, fuel - 2), y + 64, 0xFFFF5A1E);
        }

        int tempC = menu.data(1);
        int maxTemp = Math.max(600, menu.data(15));
        int reqTemp = menu.data(16);
        int barX = x + 150, barTop = y + 16, barBot = y + 68, barH = barBot - barTop;
        g.fill(barX, barTop, barX + 10, barBot, 0xFF0E0B0B);
        int filled = Math.min(barH - 2, tempC * (barH - 2) / CoreStats.MAX_POSSIBLE_TEMP);
        if (filled > 0) {
            g.fill(barX + 1, barBot - 1 - filled, barX + 9, barBot - 1, tempColor(tempC));
        }

        int maxY = barBot - 1 - Math.min(barH - 2, maxTemp * (barH - 2) / CoreStats.MAX_POSSIBLE_TEMP);
        g.fill(barX - 1, maxY, barX + 11, maxY + 1, 0xFFE0E0E0);

        if (infoOpen) {
            int px = x + imageWidth + 2, py = y + (menu.hasCrucible() ? 48 : 28), pw = 120, ph = 98;
            g.fill(px, py, px + pw, py + ph, 0xFF161212);
            g.fill(px + 1, py + 1, px + pw - 1, py + ph - 1, 0xFF3B302C);
            g.fill(px + 3, py + 3, px + pw - 3, py + ph - 3, 0xFF231C1A);
        }
        if (reqTemp > 0) {
            int reqY = barBot - 1 - Math.min(barH - 2, reqTemp * (barH - 2) / CoreStats.MAX_POSSIBLE_TEMP);
            int markerColor = maxTemp >= reqTemp ? 0xFFFFD040 : 0xFFFF3030;
            g.fill(barX - 2, reqY, barX + 12, reqY + 1, markerColor);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, 0xFFE0D0C0, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFFB0A090, false);
        int tempC = menu.data(1);
        String tStr = tempC + "°C";
        int tw = font.width(tStr);
        g.drawString(font, tStr, 170 - tw, 70, tempColor(tempC), false);
        if (infoOpen) {
            CoreStats s = stats();
            int ix = imageWidth + 8, iy = menu.hasCrucible() ? 54 : 34;
            g.drawString(font, Component.translatable("gui.livingadventurers.energy.info_title"), ix, iy, 0xFFFFD86A, false);
            g.drawString(font, tempC + "/" + menu.data(15) + "°C", ix, iy + 12, tempColor(tempC), false);
            g.drawString(font, "x" + String.format("%.2f", s.speed()) + " | " + Math.round(s.doubleChance() * 100) + "% x2", ix, iy + 23, 0xFFE0D0C0, false);
            g.drawString(font, "V:" + (menu.data(12) == 1 ? "+" : "-") + " H:" + (menu.data(13) == 1 ? "+" : "-") + " C:" + (menu.data(14) == 1 ? "+" : "-"), ix, iy + 34, 0xFF7BE8FF, false);
            g.drawString(font, "F:" + menu.data(6) + " I:" + menu.data(7) + " S:" + menu.data(8), ix, iy + 46, 0xFFD0B8A0, false);
            g.drawString(font, "So:" + menu.data(9) + " Ar:" + menu.data(10), ix, iy + 57, 0xFFD0B8A0, false);
            g.drawString(font, Component.translatable("gui.livingadventurers.volume.short", menu.soundVolumePct()), ix, iy + 70, 0xFF9FB0C2, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (mouseX >= leftPos + 144 && mouseX <= leftPos + 170 && mouseY >= topPos + 14 && mouseY <= topPos + 78) {
            CoreStats s = stats();
            int tempC = menu.data(1);
            int maxTemp = menu.data(15);
            int reqTemp = menu.data(16);
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.livingadventurers.core_furnace.temp", tempC, maxTemp)
                    .withStyle(ChatFormatting.GOLD));
            if (reqTemp > 0) {
                boolean reachable = maxTemp >= reqTemp;
                lines.add(Component.translatable(
                        reachable ? "gui.livingadventurers.core_furnace.req_heating" : "gui.livingadventurers.core_furnace.req_too_low",
                        reqTemp).withStyle(reachable ? ChatFormatting.YELLOW : ChatFormatting.RED));
            }
            lines.add(Component.translatable(menu.isCrucibleMode()
                    ? "gui.livingadventurers.core_furnace.mode_crucible"
                    : "gui.livingadventurers.core_furnace.mode_smelt").withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("gui.livingadventurers.core_furnace.speed", String.format("%.2f", s.speed())));
            lines.add(Component.translatable("gui.livingadventurers.core_furnace.heat_gain", String.format("%.2f", s.heatGain())));
            lines.add(Component.translatable("gui.livingadventurers.core_furnace.damage", String.format("%.2f", s.damage())));
            lines.add(Component.translatable("gui.livingadventurers.core_furnace.fuel", String.format("%.2f", s.burnRate())));
            lines.add(Component.translatable("gui.livingadventurers.core_furnace.double", Math.round(s.doubleChance() * 100)));
            lines.add(Component.translatable("gui.livingadventurers.core_furnace.modules",
                    menu.data(12) == 1 ? "+" : "-", menu.data(13) == 1 ? "+" : "-", menu.data(14) == 1 ? "+" : "-"));
            lines.add(Component.translatable("gui.livingadventurers.core_furnace.below",
                    menu.data(6), menu.data(7), menu.data(8), menu.data(9), menu.data(10)));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }
}
