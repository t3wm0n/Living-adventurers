package dev.livingadventurers.industry.client;

import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.gear.IndustryNetwork;
import dev.livingadventurers.industry.teleport.TeleportAnchorBlockEntity;
import dev.livingadventurers.industry.teleport.TeleportAnchorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class TeleportAnchorScreen extends AbstractContainerScreen<TeleportAnchorMenu> {
    private EditBox nameBox;

    public TeleportAnchorScreen(TeleportAnchorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 186;
        imageHeight = 96;
    }

    @Override
    protected void init() {
        super.init();
        nameBox = new EditBox(font, leftPos + 12, topPos + 38, 162, 18, Component.translatable("gui.livingadventurers.teleport.name"));
        nameBox.setMaxLength(28);
        nameBox.setValue(menu.anchorName());
        addRenderableWidget(nameBox);

        addRenderableWidget(Button.builder(Component.translatable("gui.livingadventurers.teleport.save"), b -> {
            PacketDistributor.sendToServer(new IndustryNetwork.AnchorRenamePayload(menu.pos(), nameBox.getValue()));
            onClose();
        }).bounds(leftPos + 53, topPos + 66, 80, 18).build());
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (nameBox != null && nameBox.isFocused()) {
            if (keyCode == 256) { // ESC
                onClose();
                return true;
            }
            return nameBox.keyPressed(keyCode, scanCode, modifiers);
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF101322);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF322858);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + imageHeight - 4, 0xFF181B2E);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 10, 8, 0xFFE4D8FF, false);
        String coords = menu.pos().getX() + ", " + menu.pos().getY() + ", " + menu.pos().getZ();
        String rf = EnergyUtil.formatRf(menu.storedRf()) + " / " + EnergyUtil.formatRf(TeleportAnchorBlockEntity.CAPACITY);
        g.drawString(font, coords + " | " + rf, 10, 22, 0xFF7BE8FF, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
