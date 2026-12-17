package dev.livingadventurers.industry.client;

import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.machine.AddonStats;
import dev.livingadventurers.industry.machine.PolymerizerMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

public class PolymerizerScreen extends AbstractContainerScreen<PolymerizerMenu> {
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
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PolymerizerMenu.BTN_CYCLE_VOLUME);
            }
        }).bounds(leftPos + imageWidth + 22, topPos + 6, 42, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.volume.btn_tip"))).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (volBtn != null) volBtn.setMessage(Component.literal("♪" + menu.soundVolumePct() + "%"));
    }
    public PolymerizerScreen(PolymerizerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = 72;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF141220);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF322848);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + 69, 0xFF1B1628);

        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF0A0812);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF3A3052);
        }

        int bx = x + 12, bt = y + 18, bb = y + 64, bh = bb - bt;
        g.fill(bx, bt, bx + 12, bb, 0xFF090810);
        int filled = (int) Math.min(bh - 2, (long) menu.storedEnergy() * (bh - 2) / menu.maxEnergy());
        if (filled > 0) g.fillGradient(bx + 1, bb - 1 - filled, bx + 11, bb - 1, 0xFFCC7BFF, 0xFF5CE8FF);

        int px = x + 82, py = y + 39;
        int w = Math.min(36, menu.progressPermille() * 36 / 1000);
        g.fill(px, py, px + 36, py + 6, 0xFF090810);
        if (w > 0) g.fill(px + 1, py + 1, px + 1 + Math.max(1, w - 2), py + 5, 0xFFCC7BFF);

        if (infoOpen) {
            MachineInfoDrawer.drawBg(g, leftPos, topPos, imageWidth, 0xFF322848, 0xFF1B1628);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, 0xFFEED8FF, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFFA496B8, false);
        g.drawString(font, menu.rfPerTick() + " RF/t", 36, 18, 0xFFCC7BFF, false);

        if (infoOpen) {
            MachineInfoDrawer.drawLabels(g, font, imageWidth, menu.storedEnergy(), menu.maxEnergy(),
                    menu.rfPerTick(), menu.addons(), menu.soundVolumePct());
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (mouseX >= leftPos + 12 && mouseX <= leftPos + 24 && mouseY >= topPos + 18 && mouseY <= topPos + 64) {
            AddonStats a = menu.addons();
            g.renderComponentTooltip(font, List.of(
                    Component.literal(EnergyUtil.formatRf(menu.storedEnergy()) + " / " + EnergyUtil.formatRf(menu.maxEnergy())).withStyle(ChatFormatting.LIGHT_PURPLE),
                    Component.translatable("gui.livingadventurers.machine.stats",
                            String.format("%.1f", a.speedMultiplier()), menu.rfPerTick(), Math.round(a.bonusChance() * 100)).withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }
}
