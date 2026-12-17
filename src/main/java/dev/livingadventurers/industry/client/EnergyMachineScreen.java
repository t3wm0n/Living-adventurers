package dev.livingadventurers.industry.client;

import dev.livingadventurers.industry.energy.EnergyMachineBlockEntity;
import dev.livingadventurers.industry.energy.EnergyMachineMenu;
import dev.livingadventurers.industry.energy.EnergyUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/**
 * Clean RF Energy GUI with clipped interior text (never overlaps slots or edges)
 * plus a toggleable "[i]" Info Drawer button on the right edge showing full stats and 6-side Energy Cell modes.
 */
public class EnergyMachineScreen extends AbstractContainerScreen<EnergyMachineMenu> {
    private boolean infoOpen;
    private Button volBtn;

    public EnergyMachineScreen(EnergyMachineMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = 72;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.literal("i"), b -> infoOpen = !infoOpen)
                .bounds(leftPos + imageWidth + 2, topPos + 6, 18, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.energy.info_btn_tip")))
                .build());
        volBtn = addRenderableWidget(Button.builder(Component.literal("♪" + menu.soundVolumePct() + "%"), b -> {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, EnergyMachineMenu.BTN_CYCLE_VOLUME);
            }
        }).bounds(leftPos + imageWidth + 22, topPos + 6, 42, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.volume.btn_tip"))).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (volBtn != null) volBtn.setMessage(Component.literal("♪" + menu.soundVolumePct() + "%"));
    }

    private Component shortStatusText() {
        int code = menu.status();
        int extra = menu.extraInfo();
        return switch (code) {
            case EnergyMachineBlockEntity.STATUS_SOLAR_CLEAR -> Component.translatable("gui.livingadventurers.energy.solar_clear").withStyle(ChatFormatting.YELLOW);
            case EnergyMachineBlockEntity.STATUS_SOLAR_RAIN -> Component.translatable("gui.livingadventurers.energy.solar_rain").withStyle(ChatFormatting.AQUA);
            case EnergyMachineBlockEntity.STATUS_SOLAR_NIGHT -> Component.translatable("gui.livingadventurers.energy.solar_night").withStyle(ChatFormatting.BLUE);
            case EnergyMachineBlockEntity.STATUS_SOLAR_BLOCKED -> Component.translatable("gui.livingadventurers.energy.sky_blocked").withStyle(ChatFormatting.RED);
            case EnergyMachineBlockEntity.STATUS_STORM_THUNDER -> Component.translatable("gui.livingadventurers.energy.storm_thunder_short").withStyle(ChatFormatting.LIGHT_PURPLE);
            case EnergyMachineBlockEntity.STATUS_STORM_RAIN -> Component.translatable("gui.livingadventurers.energy.storm_rain").withStyle(ChatFormatting.AQUA);
            case EnergyMachineBlockEntity.STATUS_STORM_ALTITUDE -> Component.translatable("gui.livingadventurers.energy.storm_altitude_short", extra).withStyle(ChatFormatting.GREEN);
            case EnergyMachineBlockEntity.STATUS_STORM_LOW -> Component.translatable("gui.livingadventurers.energy.storm_low_short", extra).withStyle(ChatFormatting.GRAY);
            case EnergyMachineBlockEntity.STATUS_TURBINE_ACTIVE -> Component.translatable("gui.livingadventurers.energy.turbine_active", extra).withStyle(ChatFormatting.GOLD);
            case EnergyMachineBlockEntity.STATUS_TURBINE_NO_VENT -> Component.translatable("gui.livingadventurers.energy.turbine_no_vent_short").withStyle(ChatFormatting.RED);
            case EnergyMachineBlockEntity.STATUS_TURBINE_COLD -> Component.translatable("gui.livingadventurers.energy.turbine_cold_short", extra).withStyle(ChatFormatting.YELLOW);
            case EnergyMachineBlockEntity.STATUS_CELL_READY -> Component.translatable("gui.livingadventurers.energy.cell_io_short", EnergyUtil.formatRf(extra)).withStyle(ChatFormatting.AQUA);
            default -> Component.translatable("gui.livingadventurers.energy.idle").withStyle(ChatFormatting.GRAY);
        };
    }

    private void drawClipped(GuiGraphics g, Component text, int x, int y, int maxWidth, int color) {
        String raw = text.getString();
        if (font.width(raw) <= maxWidth) {
            g.drawString(font, text, x, y, color, false);
        } else {
            String trimmed = font.plainSubstrByWidth(raw, Math.max(8, maxWidth - 6)) + "..";
            g.drawString(font, trimmed, x, y, color, false);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF12161C);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF28323E);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + 69, 0xFF1A2029);

        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF0B0E12);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF34414F);
        }

        // Vertical RF gauge
        int bx = x + 12, bt = y + 18, bb = y + 64, bh = bb - bt;
        g.fill(bx, bt, bx + 14, bb, 0xFF090C10);
        int stored = menu.storedEnergy();
        int max = menu.maxEnergy();
        int filled = (int) Math.min(bh - 2, (long) stored * (bh - 2) / max);
        if (filled > 0) {
            g.fillGradient(bx + 1, bb - 1 - filled, bx + 13, bb - 1, 0xFF5CE8FF, 0xFF1F9A78);
        }

        // Expandable right-side Info Panel
        if (infoOpen) {
            int px = x + imageWidth + 2;
            int py = y + 26;
            int pw = 122;
            int ph = menu.status() == EnergyMachineBlockEntity.STATUS_CELL_READY ? 124 : 84;
            g.fill(px, py, px + pw, py + ph, 0xFF12161C);
            g.fill(px + 1, py + 1, px + pw - 1, py + ph - 1, 0xFF28323E);
            g.fill(px + 3, py + 3, px + pw - 3, py + ph - 3, 0xFF181E27);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        drawClipped(g, title, 8, 6, imageWidth - 16, 0xFFE4EEF8);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFF9FB0C2, false);

        int textMaxW = menu.hasChargeSlot() ? 102 : 134;
        int stored = menu.storedEnergy();
        int max = menu.maxEnergy();
        int pct = (int) Math.min(100L, 100L * stored / Math.max(1, max));
        int rate = menu.rate();

        drawClipped(g, Component.literal(EnergyUtil.formatRf(stored) + " (" + pct + "%)"), 34, 21, textMaxW, 0xFF7BE8FF);

        String rateStr = (rate >= 0 ? "+" : "") + rate + " RF/t";
        int rateCol = rate > 0 ? 0xFF6EF59A : rate < 0 ? 0xFFFF7A5C : 0xFF9FB0C2;
        drawClipped(g, Component.literal(rateStr), 34, 34, textMaxW, rateCol);
        drawClipped(g, shortStatusText(), 34, 48, textMaxW, 0xFFD0DCE8);

        if (menu.hasChargeSlot()) {
            Component ch = Component.translatable("gui.livingadventurers.energy.charge_slot");
            int cw = font.width(ch);
            g.drawString(font, ch, 152 - cw / 2, 37, 0xFF9FB0C2, false);
        }

        // Info Drawer text (drawn in container-local coordinates, to the right of imageWidth)
        if (infoOpen) {
            int ix = imageWidth + 8;
            int iy = 32;
            int iw = 110;
            g.drawString(font, Component.translatable("gui.livingadventurers.energy.info_title"), ix, iy, 0xFF7BE8FF, false);
            drawClipped(g, Component.literal(stored + " RF"), ix, iy + 12, iw, 0xFFE4EEF8);
            drawClipped(g, Component.literal("/ " + max + " RF"), ix, iy + 22, iw, 0xFF9FB0C2);

            if (menu.status() == EnergyMachineBlockEntity.STATUS_CELL_READY) {
                drawClipped(g, Component.translatable("gui.livingadventurers.energy.cell_sides_header"), ix, iy + 36, iw, 0xFFFFD86A);
                Direction[] dirs = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN};
                for (int idx = 0; idx < dirs.length; idx++) {
                    Direction d = dirs[idx];
                    int m = menu.sideModeOrdinal(d);
                    String modeKey = m == 1 ? "short_out" : m == 2 ? "short_off" : "short_in";
                    int mCol = m == 1 ? 0xFFFFC048 : m == 2 ? 0xFF7A8594 : 0xFF5CE8FF;
                    int colX = (idx % 2 == 0) ? ix : ix + 56;
                    int rowY = iy + 48 + (idx / 2) * 11;
                    Component line = Component.translatable("dir.livingadventurers.short." + d.getName())
                            .append(": ")
                            .append(Component.translatable("mode.livingadventurers." + modeKey));
                    drawClipped(g, line, colX, rowY, 54, mCol);
                }
                drawClipped(g, Component.translatable("gui.livingadventurers.energy.wrench_hint_1"), ix, iy + 86, iw, 0xFF9FB0C2);
                drawClipped(g, Component.translatable("gui.livingadventurers.energy.wrench_hint_2"), ix, iy + 97, iw, 0xFF9FB0C2);
            } else {
                drawClipped(g, Component.translatable("gui.livingadventurers.energy.rate_label", rateStr), ix, iy + 36, iw, rateCol);
                drawClipped(g, Component.translatable("gui.livingadventurers.energy.wrench_hint_2"), ix, iy + 50, iw, 0xFF9FB0C2);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (mouseX >= leftPos + 12 && mouseX <= leftPos + 26 && mouseY >= topPos + 18 && mouseY <= topPos + 64) {
            g.renderComponentTooltip(font, List.of(
                    Component.literal(menu.storedEnergy() + " / " + menu.maxEnergy() + " RF").withStyle(ChatFormatting.AQUA),
                    Component.literal((menu.rate() >= 0 ? "+" : "") + menu.rate() + " RF/t").withStyle(ChatFormatting.GREEN)
            ), mouseX, mouseY);
        }
    }
}
