package dev.livingadventurers.industry.client;

import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.machine.AddonStats;
import dev.livingadventurers.industry.machine.AtomicAssemblerBlockEntity;
import dev.livingadventurers.industry.machine.AtomicAssemblerMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/** Unified 4x4x4 Atomic Assembler Screen: RF bar + 3 polymer ml tanks + dynamic Blue Assembly / Red Replication indicator. */
public class AtomicAssemblerScreen extends AbstractContainerScreen<AtomicAssemblerMenu> {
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
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, AtomicAssemblerMenu.BTN_CYCLE_VOLUME);
            }
        }).bounds(leftPos + imageWidth + 22, topPos + 6, 42, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.livingadventurers.volume.btn_tip"))).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (volBtn != null) volBtn.setMessage(Component.literal("♪" + menu.soundVolumePct() + "%"));
    }
    public AtomicAssemblerScreen(AtomicAssemblerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 174;
        inventoryLabelY = 80;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        boolean rep = menu.mode() == AtomicAssemblerBlockEntity.MODE_REPLICATION;
        int accent = rep ? 0xFFFF526B : 0xFF5CE8FF;

        g.fill(x, y, x + imageWidth, y + imageHeight, rep ? 0xFF1A1014 : 0xFF101620);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, rep ? 0xFF542230 : 0xFF263B54);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + 76, rep ? 0xFF241319 : 0xFF141E2B);

        // Blueprint slot highlight frame
        g.fill(x + 60, y + 20, x + 80, y + 40, accent);

        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF090F18);
            int fill = (rep && (s.index == 2 || s.index == 3)) ? 0xFF1F181D : 0xFF2E435A;
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, fill);
        }

        // RF Bar (x=8..18)
        drawBar(g, x + 8, y + 18, 10, 50, menu.storedEnergy(), menu.maxEnergy(), 0xFF5CE8FF, 0xFF2878FF);

        // 3 Polymer Tanks (Carbon, Ferro-Gel, Aether Resin)
        drawBar(g, x + 22, y + 18, 9, 50, menu.carbonMl(), AtomicAssemblerBlockEntity.MAX_POLYMER_ML, 0xFFA2AEBE, 0xFF545E6E);
        drawBar(g, x + 33, y + 18, 9, 50, menu.ferroMl(),  AtomicAssemblerBlockEntity.MAX_POLYMER_ML, 0xFF5CE8FF, 0xFF1E8494);
        drawBar(g, x + 44, y + 18, 9, 50, menu.aetherMl(), AtomicAssemblerBlockEntity.MAX_POLYMER_ML, 0xFFDF8BFF, 0xFF7B2CC4);

        // 3D Printing Progress laser bar
        int px = x + 110, py = y + 40;
        int w = Math.min(32, menu.progressPermille() * 32 / 1000);
        g.fill(px, py, px + 32, py + 6, 0xFF080D14);
        if (w > 0) g.fill(px + 1, py + 1, px + 1 + Math.max(1, w - 2), py + 5, accent);
        if (infoOpen) {
            MachineInfoDrawer.drawBg(g, leftPos, topPos, imageWidth, rep ? 0xFF542230 : 0xFF263B54, rep ? 0xFF241319 : 0xFF141E2B);
        }
    }

    private static void drawBar(GuiGraphics g, int x, int top, int w, int h, int val, int max, int colTop, int colBot) {
        g.fill(x, top, x + w, top + h, 0xFF080D14);
        int filled = (int) Math.min(h - 2, (long) val * (h - 2) / Math.max(1, max));
        if (filled > 0) {
            g.fillGradient(x + 1, top + h - 1 - filled, x + w - 1, top + h - 1, colTop, colBot);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        int mode = menu.mode();
        Component modeLabel = switch (mode) {
            case AtomicAssemblerBlockEntity.MODE_ASSEMBLY -> Component.translatable("gui.livingadventurers.assembler.mode_assembly");
            case AtomicAssemblerBlockEntity.MODE_REPLICATION -> Component.translatable("gui.livingadventurers.assembler.mode_replication");
            default -> Component.translatable("gui.livingadventurers.assembler.mode_none");
        };
        int modeCol = mode == AtomicAssemblerBlockEntity.MODE_REPLICATION ? 0xFFFF6E80
                : mode == AtomicAssemblerBlockEntity.MODE_ASSEMBLY ? 0xFF7BE8FF : 0xFFA0AEC0;
        g.drawString(font, modeLabel, 8, 6, modeCol, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFF9FB0C2, false);

        g.drawString(font, menu.rfPerTick() + " RF/t", 110, 22, modeCol, false);
        if (infoOpen) {
            MachineInfoDrawer.drawLabels(g, font, imageWidth, menu.storedEnergy(), menu.maxEnergy(),
                    menu.rfPerTick(), menu.addons(), menu.soundVolumePct());
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        if (ry >= 18 && ry <= 68) {
            if (rx >= 8 && rx <= 18) {
                AddonStats a = menu.addons();
                g.renderComponentTooltip(font, List.of(
                        Component.literal(EnergyUtil.formatRf(menu.storedEnergy()) + " / " + EnergyUtil.formatRf(menu.maxEnergy())).withStyle(ChatFormatting.AQUA),
                        Component.translatable("gui.livingadventurers.machine.stats",
                                String.format("%.1f", a.speedMultiplier()), menu.rfPerTick(), Math.round(a.bonusChance() * 100)).withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            } else if (rx >= 22 && rx <= 31) {
                renderPolymerTip(g, mouseX, mouseY, "carbon_polymer", menu.carbonMl(), menu.reqCarbon(), ChatFormatting.GRAY);
            } else if (rx >= 33 && rx <= 42) {
                renderPolymerTip(g, mouseX, mouseY, "ferro_gel", menu.ferroMl(), menu.reqFerro(), ChatFormatting.AQUA);
            } else if (rx >= 44 && rx <= 53) {
                renderPolymerTip(g, mouseX, mouseY, "aether_resin", menu.aetherMl(), menu.reqAether(), ChatFormatting.LIGHT_PURPLE);
            }
        }
    }

    private void renderPolymerTip(GuiGraphics g, int mx, int my, String key, int cur, int req, ChatFormatting col) {
        List<Component> lines = new java.util.ArrayList<>();
        lines.add(Component.translatable("polymer.livingadventurers." + key).withStyle(col));
        lines.add(Component.literal(cur + " / " + AtomicAssemblerBlockEntity.MAX_POLYMER_ML + " ml").withStyle(ChatFormatting.WHITE));
        if (req > 0) {
            lines.add(Component.translatable("gui.livingadventurers.assembler.req_ml", req)
                    .withStyle(cur >= req ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        g.renderComponentTooltip(font, lines, mx, my);
    }
}
