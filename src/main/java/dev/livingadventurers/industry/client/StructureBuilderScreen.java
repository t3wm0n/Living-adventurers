package dev.livingadventurers.industry.client;

import dev.livingadventurers.industry.builder.MultiblockBlueprints;
import dev.livingadventurers.industry.builder.StructureBuilderMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Holographic Structure Builder console: choose any multiblock on the left, view materials & layer controls on the right. */
public class StructureBuilderScreen extends AbstractContainerScreen<StructureBuilderMenu> {
    private static final int VISIBLE_ROWS = 7;
    private int scroll = 0;
    private Button toggleBtn, prevLayerBtn, nextLayerBtn, allLayersBtn;

    public StructureBuilderScreen(StructureBuilderMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 256;
        imageHeight = 186;
    }

    @Override
    protected void init() {
        super.init();
        int rx = leftPos + 132;
        toggleBtn = addRenderableWidget(Button.builder(Component.empty(), b -> send(StructureBuilderMenu.BTN_TOGGLE_SHOW))
                .bounds(rx, topPos + 136, 116, 18).build());
        prevLayerBtn = addRenderableWidget(Button.builder(Component.literal("<"), b -> send(StructureBuilderMenu.BTN_LAYER_PREV))
                .bounds(rx, topPos + 158, 22, 18).build());
        allLayersBtn = addRenderableWidget(Button.builder(Component.empty(), b -> send(StructureBuilderMenu.BTN_LAYER_ALL))
                .bounds(rx + 24, topPos + 158, 68, 18).build());
        nextLayerBtn = addRenderableWidget(Button.builder(Component.literal(">"), b -> send(StructureBuilderMenu.BTN_LAYER_NEXT))
                .bounds(rx + 94, topPos + 158, 22, 18).build());
        refreshButtons();
    }

    private void send(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private void refreshButtons() {
        boolean hasSel = menu.selectedIndex() >= 0 && menu.selectedIndex() < MultiblockBlueprints.count();
        if (toggleBtn != null) {
            toggleBtn.active = hasSel;
            toggleBtn.setMessage(Component.translatable(menu.hologramEnabled()
                    ? "gui.livingadventurers.builder.show_on"
                    : "gui.livingadventurers.builder.show_off")
                    .withStyle(menu.hologramEnabled() ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        }
        if (prevLayerBtn != null) prevLayerBtn.active = hasSel;
        if (nextLayerBtn != null) nextLayerBtn.active = hasSel;
        if (allLayersBtn != null) {
            allLayersBtn.active = hasSel;
            int lf = menu.layerFilter();
            if (!hasSel || lf < 0) {
                allLayersBtn.setMessage(Component.translatable("gui.livingadventurers.builder.all_layers"));
            } else {
                MultiblockBlueprints.Blueprint bp = MultiblockBlueprints.byIndex(menu.selectedIndex());
                allLayersBtn.setMessage(Component.translatable("gui.livingadventurers.builder.layer_short", lf + 1, bp.sizeY()));
            }
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshButtons();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int maxScroll = Math.max(0, MultiblockBlueprints.count() - VISIBLE_ROWS);
        if (scrollY < 0 && scroll < maxScroll) { scroll++; return true; }
        if (scrollY > 0 && scroll > 0) { scroll--; return true; }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int lx = leftPos + 8, ly = topPos + 22;
        List<MultiblockBlueprints.Blueprint> list = MultiblockBlueprints.all();
        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int idx = scroll + row;
            if (idx >= list.size()) break;
            int ry = ly + row * 22;
            if (mouseX >= lx && mouseX < lx + 118 && mouseY >= ry && mouseY < ry + 20) {
                send(StructureBuilderMenu.BTN_SELECT_BASE + idx);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF0C1420);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF20486A);
        g.fill(x + 4, y + 4, x + imageWidth - 4, y + imageHeight - 4, 0xFF101C2C);

        // Left multiblock list panel
        g.fill(x + 7, y + 21, x + 127, y + 177, 0xFF0A121C);
        List<MultiblockBlueprints.Blueprint> list = MultiblockBlueprints.all();
        int sel = menu.selectedIndex();
        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int idx = scroll + row;
            if (idx >= list.size()) break;
            MultiblockBlueprints.Blueprint bp = list.get(idx);
            int rx = x + 8, ry = y + 22 + row * 22;
            boolean hovered = mouseX >= rx && mouseX < rx + 118 && mouseY >= ry && mouseY < ry + 20;
            int border = idx == sel ? 0xFF5CE8FF : hovered ? 0xFF326288 : 0xFF182A3E;
            int fill = idx == sel ? 0xFF1C4260 : hovered ? 0xFF162C42 : 0xFF122030;
            g.fill(rx, ry, rx + 118, ry + 20, border);
            g.fill(rx + 1, ry + 1, rx + 117, ry + 19, fill);
            g.renderItem(bp.icon(), rx + 2, ry + 2);
        }

        // Right details panel
        g.fill(x + 131, y + 21, x + 249, y + 132, 0xFF0A121C);
        g.fill(x + 132, y + 22, x + 248, y + 131, 0xFF132234);

        if (sel >= 0 && sel < list.size()) {
            MultiblockBlueprints.Blueprint bp = list.get(sel);
            // Build progress bar
            int tot = Math.max(1, menu.totalCount());
            int placed = menu.placedCount();
            int bx = x + 136, by = y + 46, bw = 108;
            g.fill(bx, by, bx + bw, by + 6, 0xFF080E16);
            int fillW = Math.min(bw - 2, placed * (bw - 2) / tot);
            if (fillW > 0) {
                g.fill(bx + 1, by + 1, bx + 1 + fillW, by + 5, placed >= tot ? 0xFF55FF9A : 0xFF5CE8FF);
            }

            // Required blocks grid (up to 6 items per row x 2 rows = 12)
            List<ItemStack> reqs = bp.requiredItems();
            for (int i = 0; i < Math.min(10, reqs.size()); i++) {
                int col = i % 5;
                int row = i / 5;
                int ix = x + 136 + col * 22;
                int iy = y + 72 + row * 24;
                g.fill(ix - 1, iy - 1, ix + 17, iy + 17, 0xFF091018);
                g.fill(ix, iy, ix + 16, iy + 16, 0xFF1D334A);
                ItemStack st = reqs.get(i);
                g.renderItem(st, ix, iy);
                g.renderItemDecorations(font, st, ix, iy);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 7, 0xFFD8F4FF, false);

        List<MultiblockBlueprints.Blueprint> list = MultiblockBlueprints.all();
        int sel = menu.selectedIndex();
        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int idx = scroll + row;
            if (idx >= list.size()) break;
            MultiblockBlueprints.Blueprint bp = list.get(idx);
            String label = Component.translatable("jei.livingadventurers.mb." + bp.id() + ".title").getString();
            if (font.width(label) > 94) label = font.plainSubstrByWidth(label, 88) + "..";
            int ry = 22 + row * 22;
            g.drawString(font, label, 28, ry + 6, idx == sel ? 0xFF7BE8FF : 0xFFD0DCE8, false);
        }

        if (sel >= 0 && sel < list.size()) {
            MultiblockBlueprints.Blueprint bp = list.get(sel);
            String name = Component.translatable("jei.livingadventurers.mb." + bp.id() + ".title").getString();
            if (font.width(name) > 108) name = font.plainSubstrByWidth(name, 102) + "..";
            g.drawString(font, name, 136, 26, 0xFF7BE8FF, false);

            int placed = menu.placedCount(), tot = menu.totalCount(), wrong = menu.wrongCount();
            String stat = bp.sizeLabel() + " | " + placed + "/" + tot;
            g.drawString(font, stat, 136, 36, placed >= tot && tot > 0 ? 0xFF55FF9A : 0xFFD0DCE8, false);
            if (wrong > 0) {
                g.drawString(font, Component.translatable("gui.livingadventurers.builder.wrong", wrong), 136, 56, 0xFFFF6E7A, false);
            } else {
                g.drawString(font, Component.translatable("gui.livingadventurers.builder.materials"), 136, 56, 0xFF8AB6D6, false);
            }
        } else {
            g.drawWordWrap(font, Component.translatable("gui.livingadventurers.builder.pick_hint"), 136, 32, 108, 0xFF9FB8CE);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int sel = menu.selectedIndex();
        if (sel >= 0 && sel < MultiblockBlueprints.count()) {
            List<ItemStack> reqs = MultiblockBlueprints.byIndex(sel).requiredItems();
            for (int i = 0; i < Math.min(10, reqs.size()); i++) {
                int col = i % 5, row = i / 5;
                int ix = leftPos + 136 + col * 22;
                int iy = topPos + 72 + row * 24;
                if (mouseX >= ix && mouseX < ix + 16 && mouseY >= iy && mouseY < iy + 16) {
                    ItemStack st = reqs.get(i);
                    g.renderComponentTooltip(font, List.of(
                            st.getHoverName().copy().append(" x" + st.getCount()).withStyle(ChatFormatting.AQUA)
                    ), mouseX, mouseY);
                    return;
                }
            }
        }
    }
}
