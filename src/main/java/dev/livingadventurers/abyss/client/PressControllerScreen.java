package dev.livingadventurers.abyss.client;

import dev.livingadventurers.abyss.PressControllerMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/** Expanded 212x186 Vacuum Press GUI: all status labels fit cleanly + [ i ] Info Drawer + ♪ Volume control. */
public class PressControllerScreen extends AbstractContainerScreen<PressControllerMenu> {
    private Button startBtn;
    private Button volBtn;
    private boolean infoOpen;

    public PressControllerScreen(PressControllerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 212;
        imageHeight = 186;
        inventoryLabelX = 26;
        inventoryLabelY = 90;
    }

    @Override
    protected void init() {
        super.init();
        startBtn = addRenderableWidget(Button.builder(Component.translatable("gui.livingadventurers.press.start"), b -> sendBtn(PressControllerMenu.BTN_START))
                .bounds(leftPos + 100, topPos + 62, 98, 18).build());
        addRenderableWidget(Button.builder(Component.literal("i"), b -> infoOpen = !infoOpen)
                .bounds(leftPos + imageWidth + 2, topPos + 6, 18, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.info.btn_tip"))).build());
        volBtn = addRenderableWidget(Button.builder(Component.literal("♪" + menu.soundVolumePct() + "%"), b -> sendBtn(PressControllerMenu.BTN_CYCLE_VOLUME))
                .bounds(leftPos + imageWidth + 22, topPos + 6, 42, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.volume.btn_tip"))).build());
    }

    private void sendBtn(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (startBtn != null) startBtn.active = menu.statusCode() == 1;
        if (volBtn != null) volBtn.setMessage(Component.literal("♪" + menu.soundVolumePct() + "%"));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF0E181E);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF22424E);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + 86, 0xFF14242C);

        // Battery AE vertical gauge (x = 10..19, y = 18..76)
        int bx = x + 10, bt = y + 18, bb = y + 76, bh = bb - bt;
        g.fill(bx, bt, bx + 9, bb, 0xFF091216);
        int filled = (int) Math.min(bh - 2, (long) menu.batteryEnergy() * (bh - 2) / menu.batteryMax());
        if (filled > 0) g.fillGradient(bx + 1, bb - 1 - filled, bx + 8, bb - 1, 0xFF55FFBE, 0xFF1A8E6E);

        // Highlight pedestal center slot (4) & real output slot (6)
        g.fill(x + 46, y + 36, x + 66, y + 56, 0xFF287466);
        g.fill(x + 176, y + 36, x + 196, y + 56, 0xFF9E8442);

        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF0A1418);
            int fill = s.index <= 5 ? 0xFF1D333B : s.index == 6 ? 0xFF2B4248 : 0xFF32424C;
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, fill);
        }

        // Wide clickable progress bar (x = 96..168, y = 46..54)
        int px = x + 96, py = y + 46;
        int w = Math.min(72, menu.progressPermille() * 72 / 1000);
        g.fill(px, py, px + 72, py + 8, 0xFF081014);
        if (w > 0) g.fill(px + 1, py + 1, px + 1 + Math.max(1, w - 2), py + 7, 0xFF55FFBE);

        if (infoOpen) {
            int ix = x + imageWidth + 2, iy = y + 26, pw = 124, ph = 92;
            g.fill(ix, iy, ix + pw, iy + ph, 0xFF0E181E);
            g.fill(ix + 1, iy + 1, ix + pw - 1, iy + ph - 1, 0xFF22424E);
            g.fill(ix + 3, iy + 3, ix + pw - 3, iy + ph - 3, 0xFF14242C);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, 0xFFD8FFF0, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF8EB6AE, false);

        int status = menu.statusCode();
        Component stText = switch (status) {
            case 1 -> Component.translatable("gui.livingadventurers.press.status_ready", menu.batchSize());
            case 2 -> Component.translatable("gui.livingadventurers.press.status_running");
            case 3 -> Component.translatable("gui.livingadventurers.press.status_no_energy");
            case 4 -> Component.translatable("gui.livingadventurers.press.status_depleted");
            default -> Component.translatable("gui.livingadventurers.press.status_none");
        };
        int stCol = status == 1 ? 0xFF55FFBE : status == 2 ? 0xFF7BE8FF : status == 0 ? 0xFF9AA8AE : 0xFFFF7A6A;
        g.drawString(font, stText, 96, 12, stCol, false);

        if (menu.recipeCost() > 0) {
            g.drawString(font, menu.recipeCost() + " AE", 136, 28, 0xFF7BE8FF, false);
        }
        g.drawString(font, Component.translatable("gui.livingadventurers.press.out_label"), 172, 24, 0xFFD8C480, false);

        if (infoOpen) {
            int ix = imageWidth + 8, iy = 32;
            g.drawString(font, Component.translatable("gui.livingadventurers.energy.info_title"), ix, iy, 0xFF55FFBE, false);
            g.drawString(font, menu.batteryEnergy() + "/" + menu.batteryMax() + " AE", ix, iy + 12, 0xFF7BE8FF, false);
            g.drawString(font, Component.translatable("gui.livingadventurers.press.batch_info", menu.batchSize()), ix, iy + 24, 0xFFD8FFF0, false);
            g.drawString(font, Component.translatable(menu.hasConveyor()
                    ? "gui.livingadventurers.press.conv_on" : "gui.livingadventurers.press.conv_off"), ix, iy + 36,
                    menu.hasConveyor() ? 0xFF6EF59A : 0xFF9AA8AE, false);
            g.drawString(font, Component.translatable("gui.livingadventurers.volume.short", menu.soundVolumePct()), ix, iy + 56, 0xFF9FB0C2, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (rx >= 10 && rx <= 19 && ry >= 18 && ry <= 76) {
            g.renderComponentTooltip(font, List.of(
                    Component.literal(menu.batteryEnergy() + " / " + menu.batteryMax() + " AE").withStyle(ChatFormatting.AQUA)
            ), mouseX, mouseY);
        }
    }
}
