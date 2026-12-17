package dev.livingadventurers.industry.client;

import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.machine.AtomicAssemblyRecipe;
import dev.livingadventurers.industry.machine.BlueprintWorkbenchMenu;
import dev.livingadventurers.industry.machine.ReplicationRecipe;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.List;

/** Dual-mode Blueprint Workbench GUI: Blue Assembly recipe picker OR Red Replication Sample Scanner. */
public class BlueprintWorkbenchScreen extends AbstractContainerScreen<BlueprintWorkbenchMenu> {
    private static final int COLS = 6;
    private static final int ROWS = 3;
    private int selected = 0;
    private int scrollRow = 0;

    public BlueprintWorkbenchScreen(BlueprintWorkbenchMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 182;
        inventoryLabelY = 88;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.translatable("gui.livingadventurers.blueprint.encode"), b -> {
            if (minecraft == null || minecraft.gameMode == null) return;
            if (menu.isRedMode()) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, BlueprintWorkbenchMenu.BTN_ENCODE_REPLICATION);
            } else if (selected >= 0 && selected < menu.assemblyRecipes().size()) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, selected);
            }
        }).bounds(leftPos + 6, topPos + 66, 38, 16).build());
    }

    private int maxScroll() {
        int totalRows = (menu.assemblyRecipes().size() + COLS - 1) / COLS;
        return Math.max(0, totalRows - ROWS);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (menu.isRedMode()) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (scrollY < 0 && scrollRow < maxScroll()) { scrollRow++; return true; }
        if (scrollY > 0 && scrollRow > 0) { scrollRow--; return true; }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!menu.isRedMode()) {
            int gx = leftPos + 50, gy = topPos + 18;
            for (int r = 0; r < ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    int idx = (scrollRow + r) * COLS + c;
                    if (idx >= menu.assemblyRecipes().size()) continue;
                    int sx = gx + c * 19, sy = gy + r * 19;
                    if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18) {
                        selected = idx;
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        boolean red = menu.isRedMode();
        g.fill(x, y, x + imageWidth, y + imageHeight, red ? 0xFF1E1014 : 0xFF0E1824);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, red ? 0xFF5A202E : 0xFF214266);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + 84, red ? 0xFF2A141A : 0xFF13263B);

        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF08101A);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, red ? 0xFF4C222C : 0xFF254566);
        }

        if (red) {
            // Replication chemical/biological scanner panel
            g.fill(x + 50, y + 18, x + 166, y + 78, 0xFF1A0C10);
            g.fill(x + 51, y + 19, x + 165, y + 77, 0xFF261218);
            RecipeHolder<ReplicationRecipe> match = menu.matchedReplication();
            if (match != null) {
                g.renderItem(match.value().target(), x + 56, y + 24);
            }
        } else {
            // Blue Assembly recipe selection grid (6 x 3)
            int gx = x + 50, gy = y + 18;
            List<RecipeHolder<AtomicAssemblyRecipe>> list = menu.assemblyRecipes();
            for (int r = 0; r < ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    int idx = (scrollRow + r) * COLS + c;
                    int sx = gx + c * 19, sy = gy + r * 19;
                    int border = (idx == selected) ? 0xFF5CE8FF : 0xFF0B1622;
                    int fill = (idx == selected) ? 0xFF265A80 : 0xFF19334E;
                    g.fill(sx, sy, sx + 18, sy + 18, border);
                    g.fill(sx + 1, sy + 1, sx + 17, sy + 17, fill);
                    if (idx < list.size()) {
                        g.renderItem(list.get(idx).value().result(), sx + 1, sy + 1);
                    }
                }
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 6, menu.isRedMode() ? 0xFFFFB8C4 : 0xFFD8F4FF, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFF8AB6D6, false);

        if (menu.isRedMode()) {
            RecipeHolder<ReplicationRecipe> match = menu.matchedReplication();
            if (match != null) {
                ReplicationRecipe r = match.value();
                String nm = r.target().getHoverName().getString();
                if (font.width(nm) > 84) nm = font.plainSubstrByWidth(nm, 78) + "..";
                g.drawString(font, nm, 76, 26, 0xFFFFD8E0, false);
                g.drawString(font, "C:" + r.carbonMl() + " F:" + r.ferroMl() + " A:" + r.aetherMl(), 54, 44, 0xFF7BE8FF, false);
                g.drawString(font, EnergyUtil.formatRf((long) r.ticks() * r.rfPerTick()), 54, 55, 0xFFFFB84A, false);
                g.drawString(font, Component.translatable("gui.livingadventurers.blueprint.consumes_sample"), 54, 66, 0xFFFF6E7A, false);
            } else {
                g.drawWordWrap(font, Component.translatable("gui.livingadventurers.blueprint.insert_sample"), 54, 26, 108, 0xFFE8A0AC);
            }
        } else if (selected >= 0 && selected < menu.assemblyRecipes().size()) {
            String name = menu.assemblyRecipes().get(selected).value().result().getHoverName().getString();
            if (font.width(name) > 116) name = font.plainSubstrByWidth(name, 110) + "..";
            g.drawString(font, name, 50, 75, 0xFF7BE8FF, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (menu.isRedMode()) return;

        int gx = leftPos + 50, gy = topPos + 18;
        List<RecipeHolder<AtomicAssemblyRecipe>> list = menu.assemblyRecipes();
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int idx = (scrollRow + r) * COLS + c;
                if (idx >= list.size()) continue;
                int sx = gx + c * 19, sy = gy + r * 19;
                if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18) {
                    AtomicAssemblyRecipe rec = list.get(idx).value();
                    List<Component> tip = new ArrayList<>();
                    tip.add(rec.result().getHoverName().copy().append(" x" + rec.result().getCount()).withStyle(ChatFormatting.AQUA));
                    if (rec.carbonMl() > 0) tip.add(Component.literal(" • ").append(Component.translatable("polymer.livingadventurers.carbon_polymer")).append(": " + rec.carbonMl() + " ml").withStyle(ChatFormatting.GRAY));
                    if (rec.ferroMl() > 0) tip.add(Component.literal(" • ").append(Component.translatable("polymer.livingadventurers.ferro_gel")).append(": " + rec.ferroMl() + " ml").withStyle(ChatFormatting.AQUA));
                    if (rec.aetherMl() > 0) tip.add(Component.literal(" • ").append(Component.translatable("polymer.livingadventurers.aether_resin")).append(": " + rec.aetherMl() + " ml").withStyle(ChatFormatting.LIGHT_PURPLE));
                    for (AtomicAssemblyRecipe.Entry e : rec.catalysts()) {
                        ItemStack[] items = e.ingredient().getItems();
                        Component inName = items.length > 0 ? items[0].getHoverName() : Component.literal("?");
                        tip.add(Component.literal(" + " + e.count() + "x ").append(inName).withStyle(ChatFormatting.YELLOW));
                    }
                    tip.add(Component.literal(rec.rfPerTick() + " RF/t | " + String.format("%.1fs", rec.ticks() / 20.0F))
                            .withStyle(ChatFormatting.GREEN));
                    g.renderComponentTooltip(font, tip, mouseX, mouseY);
                    return;
                }
            }
        }
    }
}
