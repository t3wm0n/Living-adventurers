package dev.livingadventurers.industry.client;

import dev.livingadventurers.industry.energy.AbyssalGeneratorMenu;
import dev.livingadventurers.industry.energy.EnergyUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

public class AbyssalGeneratorScreen extends AbstractContainerScreen<AbyssalGeneratorMenu> {
    private boolean infoOpen;
    private Button volBtn;

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.literal("i"), b -> infoOpen = !infoOpen)
                .bounds(leftPos + imageWidth + 2, topPos + 6, 18, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.info.btn_tip"))).build());
        volBtn = addRenderableWidget(Button.builder(Component.literal("♪" + menu.soundVolumePct() + "%"), b -> {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, AbyssalGeneratorMenu.BTN_CYCLE_VOLUME);
            }
        }).bounds(leftPos + imageWidth + 22, topPos + 6, 42, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.volume.btn_tip"))).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (volBtn != null) volBtn.setMessage(Component.literal("♪" + menu.soundVolumePct() + "%"));
    }
    public AbyssalGeneratorScreen(AbyssalGeneratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = 72;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF101718);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF203437);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + 69, 0xFF142124);

        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF091012);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF2A4448);
        }

        // Fuel burn progress bar under the fuel slot
        int burn = menu.burnProgressPermille() * 16 / 1000;
        g.fill(x + 56, y + 55, x + 72, y + 60, 0xFF091012);
        if (burn > 0) {
            g.fill(x + 57, y + 56, x + 57 + Math.max(1, burn - 2), y + 59, 0xFF39F0A0);
        }

        // Vertical RF gauge
        int bx = x + 16, bt = y + 18, bb = y + 64, bh = bb - bt;
        g.fill(bx, bt, bx + 14, bb, 0xFF091012);
        int filled = (int) Math.min(bh - 2, (long) menu.storedEnergy() * (bh - 2) / menu.maxEnergy());
        if (filled > 0) {
            g.fillGradient(bx + 1, bb - 1 - filled, bx + 13, bb - 1, 0xFF55FFBE, 0xFF168A6E);
        }
        if (infoOpen) {
            int px = x + imageWidth + 2, py = y + 26, pw = 122, ph = 86;
            g.fill(px, py, px + pw, py + ph, 0xFF101718);
            g.fill(px + 1, py + 1, px + pw - 1, py + ph - 1, 0xFF203437);
            g.fill(px + 3, py + 3, px + pw - 3, py + ph - 3, 0xFF142124);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, 0xFFD8FFF0, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFF8BB8AE, false);

        g.drawString(font, EnergyUtil.formatRf(menu.storedEnergy()), 84, 22, 0xFF55FFBE, false);
        g.drawString(font, "/ " + EnergyUtil.formatRf(menu.maxEnergy()), 84, 33, 0xFF8BB8AE, false);

        int rate = menu.rate();
        g.drawString(font, "+" + rate + " RF/t", 84, 47, rate > 0 ? 0xFF7BE8FF : 0xFF6B8582, false);
        if (infoOpen) {
            int ix = imageWidth + 8, iy = 32;
            g.drawString(font, Component.translatable("gui.livingadventurers.energy.info_title"), ix, iy, 0xFF55FFBE, false);
            g.drawString(font, menu.storedEnergy() + " RF", ix, iy + 12, 0xFFD8FFF0, false);
            g.drawString(font, "/ " + menu.maxEnergy() + " RF", ix, iy + 22, 0xFF8BB8AE, false);
            g.drawString(font, "+" + rate + " RF/t", ix, iy + 36, 0xFF7BE8FF, false);
            g.drawString(font, Component.translatable("gui.livingadventurers.volume.short", menu.soundVolumePct()), ix, iy + 52, 0xFF8BB8AE, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (mouseX >= leftPos + 16 && mouseX <= leftPos + 30 && mouseY >= topPos + 18 && mouseY <= topPos + 64) {
            g.renderComponentTooltip(font, List.of(
                    Component.literal(menu.storedEnergy() + " / " + menu.maxEnergy() + " RF").withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.livingadventurers.energy.abyssal_fuels").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }
}
