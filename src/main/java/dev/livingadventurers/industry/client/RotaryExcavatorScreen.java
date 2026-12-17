package dev.livingadventurers.industry.client;

import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.excavator.RotaryExcavatorBlockEntity;
import dev.livingadventurers.industry.excavator.RotaryExcavatorMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.List;

/** Wide 204x226 Rotary Excavator GUI with Fluid Tank, Module Indicators, Marker Toggle, & Disassemble Button! */
public class RotaryExcavatorScreen extends AbstractContainerScreen<RotaryExcavatorMenu> {
    private Button powerBtn, filterBtn, silkBtn, markerBtn, actionBtn, volBtn;
    private boolean infoOpen;

    public RotaryExcavatorScreen(RotaryExcavatorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 204;
        imageHeight = 226;
        inventoryLabelY = 132;
    }

    @Override
    protected void init() {
        super.init();
        powerBtn = addRenderableWidget(Button.builder(Component.empty(), b -> send(RotaryExcavatorMenu.BTN_POWER))
                .bounds(leftPos + 22, topPos + 34, 34, 16).build());
        filterBtn = addRenderableWidget(Button.builder(Component.empty(), b -> send(RotaryExcavatorMenu.BTN_FILTER))
                .bounds(leftPos + 58, topPos + 34, 62, 16).build());
        markerBtn = addRenderableWidget(Button.builder(Component.empty(), b -> send(RotaryExcavatorMenu.BTN_MARKERS))
                .bounds(leftPos + 122, topPos + 34, 46, 16).build());

        silkBtn = addRenderableWidget(Button.builder(Component.empty(), b -> send(RotaryExcavatorMenu.BTN_SILK))
                .bounds(leftPos + 22, topPos + 52, 54, 16).build());
        actionBtn = addRenderableWidget(Button.builder(Component.empty(), b ->
                        send(menu.finished() ? RotaryExcavatorMenu.BTN_DISASSEMBLE : RotaryExcavatorMenu.BTN_RESET))
                .bounds(leftPos + 78, topPos + 52, 90, 16).build());

        addRenderableWidget(Button.builder(Component.literal("i"), b -> infoOpen = !infoOpen)
                .bounds(leftPos + imageWidth + 2, topPos + 6, 18, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.info.btn_tip"))).build());
        volBtn = addRenderableWidget(Button.builder(Component.literal("♪" + menu.soundVolumePct() + "%"), b -> send(RotaryExcavatorMenu.BTN_CYCLE_VOLUME))
                .bounds(leftPos + imageWidth + 22, topPos + 6, 42, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.volume.btn_tip"))).build());
        refreshButtons();
    }

    private void send(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private void refreshButtons() {
        if (powerBtn != null) {
            powerBtn.setMessage(Component.translatable(menu.running()
                    ? "gui.livingadventurers.reactor.btn_on" : "gui.livingadventurers.reactor.btn_off")
                    .withStyle(menu.running() ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        if (filterBtn != null) {
            filterBtn.active = menu.hasOreModule();
            if (!menu.hasOreModule()) {
                filterBtn.setMessage(Component.translatable("gui.livingadventurers.excavator.filter_locked").withStyle(ChatFormatting.DARK_GRAY));
                filterBtn.setTooltip(Tooltip.create(Component.translatable("gui.livingadventurers.excavator.need_ore_mod")));
            } else {
                filterBtn.setMessage(Component.translatable(menu.oresOnly()
                        ? "gui.livingadventurers.excavator.filter_ores" : "gui.livingadventurers.excavator.filter_all")
                        .withStyle(menu.oresOnly() ? ChatFormatting.AQUA : ChatFormatting.WHITE));
                filterBtn.setTooltip(null);
            }
        }
        if (markerBtn != null) {
            markerBtn.setMessage(Component.translatable("gui.livingadventurers.excavator.markers")
                    .withStyle(menu.showMarkers() ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
        }
        if (silkBtn != null) {
            silkBtn.setMessage(Component.translatable(menu.silkTouch()
                    ? "gui.livingadventurers.excavator.silk_on" : "gui.livingadventurers.excavator.silk_off")
                    .withStyle(menu.silkTouch() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY));
        }
        if (actionBtn != null) {
            if (menu.finished()) {
                boolean ready = menu.canDisassemble();
                actionBtn.active = ready;
                actionBtn.setMessage(Component.translatable("gui.livingadventurers.excavator.disassemble")
                        .withStyle(ready ? ChatFormatting.GREEN : ChatFormatting.RED));
                actionBtn.setTooltip(Tooltip.create(Component.translatable(ready
                        ? "gui.livingadventurers.excavator.disassemble_ready"
                        : "gui.livingadventurers.excavator.disassemble_locked")));
            } else {
                actionBtn.active = true;
                actionBtn.setMessage(Component.translatable("gui.livingadventurers.excavator.reset"));
                actionBtn.setTooltip(null);
            }
        }
        if (volBtn != null) volBtn.setMessage(Component.literal("♪" + menu.soundVolumePct() + "%"));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshButtons();
    }

    private Fluid currentFluid() {
        int id = menu.fluidId();
        return id >= 0 ? BuiltInRegistries.FLUID.byId(id) : Fluids.EMPTY;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF161412);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF423626);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + 130, 0xFF211C16);

        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF0E0C0A);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF3A3228);
        }

        // Left vertical RF bar (x = 8..18, y = 18..68)
        int bx = x + 8, bt = y + 18, bb = y + 68, bh = bb - bt;
        g.fill(bx, bt, bx + 10, bb, 0xFF0A0908);
        int filled = (int) Math.min(bh - 2, (long) menu.storedEnergy() * (bh - 2) / menu.maxEnergy());
        if (filled > 0) g.fillGradient(bx + 1, bb - 1 - filled, bx + 9, bb - 1, 0xFFFFC848, 0xFFE86A24);

        // Right vertical Fluid Tank bar (x = 192..200, y = 18..126)
        int fx = x + 192, ft = y + 18, fb = y + 126, fh = fb - ft;
        g.fill(fx, ft, fx + 8, fb, 0xFF0A0908);
        int famt = menu.fluidAmount();
        if (famt > 0) {
            int fH = (int) Math.min(fh - 2, (long) famt * (fh - 2) / RotaryExcavatorBlockEntity.FLUID_CAPACITY);
            boolean lava = currentFluid() == Fluids.LAVA;
            int colTop = lava ? 0xFFFF8828 : 0xFF38B8FF;
            int colBot = lava ? 0xFFC83412 : 0xFF1A58C8;
            if (fH > 0) g.fillGradient(fx + 1, fb - 1 - fH, fx + 7, fb - 1, colTop, colBot);
        }

        if (infoOpen) {
            int px = x + imageWidth + 2, py = y + 26, pw = 132, ph = 122;
            g.fill(px, py, px + pw, py + ph, 0xFF161412);
            g.fill(px + 1, py + 1, px + pw - 1, py + ph - 1, 0xFF423626);
            g.fill(px + 3, py + 3, px + pw - 3, py + ph - 3, 0xFF211C16);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, 0xFFFFE0A0, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFFC0B09A, false);

        String topStat = "Y:" + menu.scanY() + " | " + EnergyUtil.formatRf(menu.rfPerTick()) + "/t";
        g.drawString(font, topStat, 22, 19, menu.finished() ? 0xFF6EF59A : 0xFFFFC860, false);

        if (infoOpen) {
            int ix = imageWidth + 8, iy = 32;
            g.drawString(font, Component.translatable("gui.livingadventurers.energy.info_title"), ix, iy, 0xFFFFD86A, false);
            g.drawString(font, EnergyUtil.formatRf(menu.storedEnergy()) + "/" + EnergyUtil.formatRf(menu.maxEnergy()), ix, iy + 12, 0xFF7BE8FF, false);
            g.drawString(font, Component.translatable("gui.livingadventurers.excavator.mined", menu.blocksMined()), ix, iy + 23, 0xFFE8D8C0, false);
            g.drawString(font, "Ø23 | Y:" + menu.scanY(), ix, iy + 34, 0xFFFFC860, false);
            g.drawString(font, Component.translatable("gui.livingadventurers.excavator.addons_2", menu.speedAddons() + menu.effAddons()), ix, iy + 48, 0xFFD8E6F8, false);
            g.drawString(font, Component.translatable("gui.livingadventurers.info.addon_speed", menu.speedAddons()), ix, iy + 59, 0xFFFFE066, false);
            g.drawString(font, Component.translatable("gui.livingadventurers.info.addon_eff", menu.effAddons()), ix, iy + 70, 0xFF6EF59A, false);
            g.drawString(font, "Pump:" + (menu.hasFluidModule() ? "+" : "-") + " Ore:" + (menu.hasOreModule() ? "+" : "-"), ix, iy + 84, 0xFF7BE8FF, false);
            g.drawString(font, Component.translatable("gui.livingadventurers.volume.short", menu.soundVolumePct()), ix, iy + 98, 0xFF9FB0C2, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (rx >= 8 && rx <= 18 && ry >= 18 && ry <= 68) {
            g.renderComponentTooltip(font, List.of(
                    Component.literal(EnergyUtil.formatRf(menu.storedEnergy()) + " / " + EnergyUtil.formatRf(menu.maxEnergy())).withStyle(ChatFormatting.GOLD),
                    Component.literal(EnergyUtil.formatRf(menu.rfPerTick()) + "/t").withStyle(ChatFormatting.AQUA)
            ), mouseX, mouseY);
        } else if (rx >= 192 && rx <= 200 && ry >= 18 && ry <= 126) {
            Fluid fl = currentFluid();
            Component fname = fl == Fluids.EMPTY
                    ? Component.translatable("gui.livingadventurers.excavator.tank_empty")
                    : fl.getFluidType().getDescription();
            g.renderComponentTooltip(font, List.of(
                    fname.copy().withStyle(ChatFormatting.AQUA),
                    Component.literal(menu.fluidAmount() + " / " + RotaryExcavatorBlockEntity.FLUID_CAPACITY + " mB").withStyle(ChatFormatting.WHITE),
                    Component.translatable(menu.hasFluidModule()
                            ? "gui.livingadventurers.excavator.pump_on"
                            : "gui.livingadventurers.excavator.pump_off")
                            .withStyle(menu.hasFluidModule() ? ChatFormatting.GREEN : ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }
}
