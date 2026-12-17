package dev.livingadventurers.industry.client;

import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.energy.ThermalTurbineBlockEntity;
import dev.livingadventurers.industry.energy.ThermalTurbineMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

public class ThermalTurbineScreen extends AbstractContainerScreen<ThermalTurbineMenu> {
    private boolean infoOpen;
    private Button volBtn;

    public ThermalTurbineScreen(ThermalTurbineMenu menu, Inventory inv, Component title) {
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
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.info.btn_tip"))).build());
        volBtn = addRenderableWidget(Button.builder(Component.literal("♪" + menu.soundVolumePct() + "%"), b -> {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ThermalTurbineMenu.BTN_CYCLE_VOLUME);
            }
        }).bounds(leftPos + imageWidth + 22, topPos + 6, 42, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.volume.btn_tip"))).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (volBtn != null) volBtn.setMessage(Component.literal("♪" + menu.soundVolumePct() + "%"));
    }

    private Component heatSourceName() {
        return switch (menu.heatSourceId()) {
            case ThermalTurbineBlockEntity.SRC_FURNACE_HOT -> Component.translatable("gui.livingadventurers.turbine.src_furnace", menu.heatTempC());
            case ThermalTurbineBlockEntity.SRC_FURNACE_COLD -> Component.translatable("gui.livingadventurers.turbine.src_furnace_cold");
            case ThermalTurbineBlockEntity.SRC_FLAME_CORE -> Component.translatable("gui.livingadventurers.turbine.src_flame_core");
            case ThermalTurbineBlockEntity.SRC_FLUX -> Component.translatable("gui.livingadventurers.turbine.src_flux");
            case ThermalTurbineBlockEntity.SRC_LAVA -> Component.translatable("gui.livingadventurers.turbine.src_lava");
            case ThermalTurbineBlockEntity.SRC_LAVA_CAULDRON -> Component.translatable("gui.livingadventurers.turbine.src_cauldron");
            case ThermalTurbineBlockEntity.SRC_MAGMA -> Component.translatable("gui.livingadventurers.turbine.src_magma");
            case ThermalTurbineBlockEntity.SRC_CAMPFIRE -> Component.translatable("gui.livingadventurers.turbine.src_fire");
            default -> Component.translatable("gui.livingadventurers.turbine.src_none");
        };
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF14151C);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF34323D);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + 69, 0xFF1E1D26);

        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF0A0A10);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF3B3948);
        }

        // RF gauge
        int bx = x + 12, bt = y + 18, bb = y + 64, bh = bb - bt;
        g.fill(bx, bt, bx + 12, bb, 0xFF0A0A10);
        int filled = (int) Math.min(bh - 2, (long) menu.storedEnergy() * (bh - 2) / menu.maxEnergy());
        if (filled > 0) g.fillGradient(bx + 1, bb - 1 - filled, bx + 11, bb - 1, 0xFF7BE8FF, 0xFFE8892A);

        // Rotor durability bar under rotor slot (clickable for JEI!)
        int rx = x + 136, ry = y + 54;
        g.fill(rx, ry, rx + 32, ry + 6, 0xFF0A0A10);
        int rw = menu.rotorPct() * 30 / 100;
        if (rw > 0) {
            int col = menu.rotorPct() < 20 ? 0xFFFF5252 : menu.rotorPct() < 50 ? 0xFFFFC048 : 0xFF6EF59A;
            g.fill(rx + 1, ry + 1, rx + 1 + rw, ry + 5, col);
        }

        if (infoOpen) {
            int px = x + imageWidth + 2, py = y + 26, pw = 122, ph = 92;
            g.fill(px, py, px + pw, py + ph, 0xFF14151C);
            g.fill(px + 1, py + 1, px + pw - 1, py + ph - 1, 0xFF34323D);
            g.fill(px + 3, py + 3, px + pw - 3, py + ph - 3, 0xFF1E1D26);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, 0xFFF0E4D8, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFF9FB0C2, false);

        int rate = menu.rate();
        g.drawString(font, "+" + rate + " RF/t", 32, 20, rate > 0 ? 0xFF6EF59A : 0xFF9FB0C2, false);
        g.drawString(font, heatSourceName(), 32, 33, menu.heatSourceId() > 1 ? 0xFFFFC060 : 0xFFFF7A6A, false);
        Component rotorTxt = menu.rotorTierPlusOne() > 0
                ? Component.translatable("gui.livingadventurers.turbine.rotor_ok", menu.rotorPct())
                : Component.translatable("gui.livingadventurers.turbine.no_rotor");
        g.drawString(font, rotorTxt, 32, 46, menu.rotorTierPlusOne() > 0 ? 0xFF7BE8FF : 0xFFFF6666, false);
        if (menu.steamBoost()) {
            g.drawString(font, Component.translatable("gui.livingadventurers.turbine.steam_boost"), 32, 57, 0xFF7BE8FF, false);
        }
        g.drawString(font, Component.translatable("gui.livingadventurers.turbine.rotor_slot"), 138, 22, 0xFFB0B8C8, false);

        if (infoOpen) {
            int ix = imageWidth + 8, iy = 32;
            g.drawString(font, Component.translatable("gui.livingadventurers.energy.info_title"), ix, iy, 0xFFFFD86A, false);
            g.drawString(font, EnergyUtil.formatRf(menu.storedEnergy()), ix, iy + 12, 0xFF7BE8FF, false);
            g.drawString(font, "/ " + EnergyUtil.formatRf(menu.maxEnergy()), ix, iy + 22, 0xFF9FB0C2, false);
            g.drawString(font, menu.heatTempC() + "°C" + (menu.steamBoost() ? " (+15%)" : ""), ix, iy + 36, 0xFFFFB84A, false);
            g.drawString(font, Component.translatable("gui.livingadventurers.turbine.info_hint"), ix, iy + 50, 0xFFB8C4D8, false);
            g.drawString(font, Component.translatable("gui.livingadventurers.volume.short", menu.soundVolumePct()), ix, iy + 66, 0xFF9FB0C2, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (mouseX >= leftPos + 12 && mouseX <= leftPos + 24 && mouseY >= topPos + 18 && mouseY <= topPos + 64) {
            g.renderComponentTooltip(font, List.of(
                    Component.literal(menu.storedEnergy() + " / " + menu.maxEnergy() + " RF").withStyle(ChatFormatting.AQUA),
                    Component.literal("+" + menu.rate() + " RF/t").withStyle(ChatFormatting.GREEN)
            ), mouseX, mouseY);
        }
    }
}
