package dev.livingadventurers.industry.client;

import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.reactor.ReactorControllerMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/** Full telemetry & control GUI for the 7x7x7 Singularity Reactor. */
public class ReactorControllerScreen extends AbstractContainerScreen<ReactorControllerMenu> {
    private Button powerBtn;
    private Button fuseBtn;
    private boolean infoOpen;
    private Button volBtn;

    public ReactorControllerScreen(ReactorControllerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 190;
        inventoryLabelY = 96;
    }

    @Override
    protected void init() {
        super.init();
        powerBtn = addRenderableWidget(Button.builder(Component.empty(), b -> sendBtn(ReactorControllerMenu.BTN_TOGGLE_POWER))
                .bounds(leftPos + 32, topPos + 74, 52, 16).build());
        fuseBtn = addRenderableWidget(Button.builder(Component.empty(), b -> sendBtn(ReactorControllerMenu.BTN_TOGGLE_FUSE))
                .bounds(leftPos + 88, topPos + 74, 80, 16).build());
        addRenderableWidget(Button.builder(Component.literal("i"), b -> infoOpen = !infoOpen)
                .bounds(leftPos + imageWidth + 2, topPos + 6, 18, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.info.btn_tip"))).build());
        volBtn = addRenderableWidget(Button.builder(Component.literal("♪" + menu.soundVolumePct() + "%"), b -> sendBtn(ReactorControllerMenu.BTN_CYCLE_VOLUME))
                .bounds(leftPos + imageWidth + 22, topPos + 6, 42, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.volume.btn_tip"))).build());
        refreshButtons();
    }

    private void sendBtn(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private void refreshButtons() {
        if (powerBtn != null) {
            powerBtn.setMessage(Component.translatable(menu.running()
                    ? "gui.livingadventurers.reactor.btn_on"
                    : "gui.livingadventurers.reactor.btn_off")
                    .withStyle(menu.running() ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        if (volBtn != null) volBtn.setMessage(Component.literal("♪" + menu.soundVolumePct() + "%"));
        if (fuseBtn != null) {
            boolean safe = menu.safetyFuse();
            fuseBtn.setMessage(Component.translatable(safe
                    ? "gui.livingadventurers.reactor.fuse_on"
                    : "gui.livingadventurers.reactor.fuse_off")
                    .withStyle(safe ? ChatFormatting.AQUA : ChatFormatting.GOLD));
            fuseBtn.setTooltip(Tooltip.create(Component.translatable(safe
                    ? "gui.livingadventurers.reactor.fuse_tip_on"
                    : "gui.livingadventurers.reactor.fuse_tip_off")));
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        addRenderableWidget(Button.builder(Component.literal("i"), b -> infoOpen = !infoOpen)
                .bounds(leftPos + imageWidth + 2, topPos + 6, 18, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.info.btn_tip"))).build());
        volBtn = addRenderableWidget(Button.builder(Component.literal("♪" + menu.soundVolumePct() + "%"), b -> sendBtn(ReactorControllerMenu.BTN_CYCLE_VOLUME))
                .bounds(leftPos + imageWidth + 22, topPos + 6, 42, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.volume.btn_tip"))).build());
        refreshButtons();
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        boolean danger = menu.instabilityPermille() > 500;
        g.fill(x, y, x + imageWidth, y + imageHeight, danger ? 0xFF1D1018 : 0xFF101320);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, danger ? 0xFF562236 : 0xFF283456);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + 93, danger ? 0xFF26131E : 0xFF15192B);

        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF090B14);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF303A58);
        }

        // 1. Vertical RF Buffer Gauge (x = 8..18, y = 18..88)
        drawBar(g, x + 8, y + 18, 10, 70, menu.storedEnergy(), menu.maxEnergy(), 0xFF8CE8FF, 0xFF5840E0);

        // 2. Vertical Instability Gauge (x = 20..28, y = 18..88)
        int inst = menu.instabilityPermille();
        int iTop = inst > 600 ? 0xFFFF384C : inst > 250 ? 0xFFFFAE38 : 0xFF6EF5A8;
        int iBot = inst > 600 ? 0xFF8C1428 : 0xFF228A68;
        drawBar(g, x + 20, y + 18, 8, 70, inst, 1000, iTop, iBot);

        // 3. Clickable JEI Telemetry Banner Bar (x = 32..142, y = 58..68)
        int heat = menu.heatTick();
        int cool = menu.coolingPower();
        g.fill(x + 32, y + 58, x + 142, y + 68, 0xFF0A0D18);
        if (heat > 0 || cool > 0) {
            int max = Math.max(1, Math.max(heat, cool));
            int hw = Math.min(108, heat * 108 / max);
            int cw = Math.min(108, cool * 108 / max);
            g.fill(x + 33, y + 59, x + 33 + cw, y + 63, 0xFF4AD8FF); // cooling bar (top half)
            g.fill(x + 33, y + 63, x + 33 + hw, y + 67, heat > cool ? 0xFFFF4A4A : 0xFFFFB240);
        }
        if (infoOpen) {
            int px = x + imageWidth + 2, py = y + 26, pw = 128, ph = 98;
            g.fill(px, py, px + pw, py + ph, 0xFF0E101C);
            g.fill(px + 1, py + 1, px + pw - 1, py + ph - 1, danger ? 0xFF562236 : 0xFF283456);
            g.fill(px + 3, py + 3, px + pw - 3, py + ph - 3, danger ? 0xFF26131E : 0xFF15192B);
        }
    }

    private static void drawBar(GuiGraphics g, int x, int top, int w, int h, int val, int max, int colTop, int colBot) {
        g.fill(x, top, x + w, top + h, 0xFF080A12);
        int filled = (int) Math.min(h - 2, (long) val * (h - 2) / Math.max(1, max));
        if (filled > 0) {
            g.fillGradient(x + 1, top + h - 1 - filled, x + w - 1, top + h - 1, colTop, colBot);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, 0xFFE6DCFF, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFF9FB0C2, false);

        int rf = menu.rfPerTick();
        String capTag = menu.safetyFuse() ? " (70%)" : " (100%)";
        g.drawString(font, "+" + rf + " RF/t" + capTag, 32, 18, rf > 0 ? 0xFF7BE8FF : 0xFF8892A8, false);

        int act = menu.activeCores(), tot = menu.totalStabilizers(), unb = menu.unbalancedCores();
        Component coreLine = Component.translatable("gui.livingadventurers.reactor.cores", act, tot, menu.balancedCores());
        g.drawString(font, coreLine, 32, 29, unb > 0 ? 0xFFFF7A6A : 0xFFD0DCE8, false);

        Component thermLine = Component.translatable("gui.livingadventurers.reactor.thermal", menu.heatTick(), menu.coolingPower());
        g.drawString(font, thermLine, 32, 40, menu.heatTick() > menu.coolingPower() ? 0xFFFF6666 : 0xFF6EF5A8, false);

        Component graphLine = Component.translatable("gui.livingadventurers.reactor.graphite",
                menu.graphiteReductionPct(), String.format("%.1f", menu.instabilityPermille() / 10.0F));
        g.drawString(font, graphLine, 32, 49, 0xFFB8C4D8, false);
        if (infoOpen) {
            int ix = imageWidth + 8, iy = 32;
            g.drawString(font, Component.translatable("gui.livingadventurers.energy.info_title"), ix, iy, 0xFFFFD86A, false);
            g.drawString(font, EnergyUtil.formatRf(menu.storedEnergy()) + "/" + EnergyUtil.formatRf(menu.maxEnergy()), ix, iy + 12, 0xFF7BE8FF, false);
            g.drawString(font, menu.temperature() + "°C | +" + rf + " RF/t", ix, iy + 24, 0xFF6EF59A, false);
            g.drawString(font, "Bal:" + menu.balancedCores() + " Unb:" + menu.unbalancedCores(), ix, iy + 36, menu.unbalancedCores() > 0 ? 0xFFFF6E7A : 0xFFD0DCE8, false);
            g.drawString(font, "Cool:" + menu.coolingPower() + " Heat:" + menu.heatTick(), ix, iy + 48, 0xFFFFC060, false);
            g.drawString(font, "Graphite: -" + menu.graphiteReductionPct() + "%", ix, iy + 60, 0xFFB8C4D8, false);
            g.drawString(font, Component.translatable("gui.livingadventurers.volume.short", menu.soundVolumePct()), ix, iy + 74, 0xFF9FB0C2, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (ry >= 18 && ry <= 88) {
            if (rx >= 8 && rx <= 18) {
                g.renderComponentTooltip(font, List.of(
                        Component.literal(EnergyUtil.formatRf(menu.storedEnergy()) + " / " + EnergyUtil.formatRf(menu.maxEnergy())).withStyle(ChatFormatting.AQUA),
                        Component.literal("+" + menu.rfPerTick() + " RF/t").withStyle(ChatFormatting.GREEN)
                ), mouseX, mouseY);
            } else if (rx >= 20 && rx <= 28) {
                g.renderComponentTooltip(font, List.of(
                        Component.translatable("gui.livingadventurers.reactor.instability_tip",
                                String.format("%.1f", menu.instabilityPermille() / 10.0F)).withStyle(ChatFormatting.GOLD),
                        Component.translatable("gui.livingadventurers.reactor.temp_tip", menu.temperature()).withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }
        }
    }
}
