package dev.livingadventurers.industry.client;

import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.gear.IndustryNetwork;
import dev.livingadventurers.industry.teleport.PortalManipulatorItem;
import dev.livingadventurers.industry.teleport.PortalManipulatorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Interactive Portal Network GUI listing all registered Teleport Anchors with RF costs & one-click jump. */
public class PortalManipulatorScreen extends AbstractContainerScreen<PortalManipulatorMenu> {
    private static final int VISIBLE_ROWS = 5;
    private int scrollOffset = 0;

    public PortalManipulatorScreen(PortalManipulatorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 224;
        imageHeight = 166;
    }

    @Override
    protected void init() {
        super.init();
        rebuildListButtons();
    }

    private void rebuildListButtons() {
        clearWidgets();
        List<PortalManipulatorMenu.Target> targets = menu.targets();
        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int idx = scrollOffset + row;
            if (idx >= targets.size()) break;
            PortalManipulatorMenu.Target t = targets.get(idx);
            String dimShort = t.dim().getPath();
            String label = t.name() + " [" + dimShort + "] - " + EnergyUtil.formatRf(t.costRf());
            if (font.width(label) > 192) label = font.plainSubstrByWidth(label, 186) + "..";
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                PacketDistributor.sendToServer(new IndustryNetwork.TeleportJumpPayload(t.pos(), t.dim()));
                onClose();
            }).bounds(leftPos + 10, topPos + 30 + row * 24, 204, 20).build());
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int maxScroll = Math.max(0, menu.targets().size() - VISIBLE_ROWS);
        if (scrollY < 0 && scrollOffset < maxScroll) { scrollOffset++; rebuildListButtons(); return true; }
        if (scrollY > 0 && scrollOffset > 0) { scrollOffset--; rebuildListButtons(); return true; }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF0E1220);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF342A60);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + imageHeight - 4, 0xFF15192B);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 10, 7, 0xFFE6DCFF, false);
        String rf = EnergyUtil.formatRf(menu.manipulatorRf()) + " / " + EnergyUtil.formatRf(PortalManipulatorItem.CAPACITY);
        g.drawString(font, rf, 10, 18, 0xFF7BE8FF, false);
        if (menu.targets().isEmpty()) {
            g.drawWordWrap(font, Component.translatable("gui.livingadventurers.teleport.empty"), 12, 46, 200, 0xFFA4B0C8);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
