package dev.livingadventurers.client;

import dev.livingadventurers.guild.QuestBoardMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class QuestBoardScreen extends AbstractContainerScreen<QuestBoardMenu> {
    private static final int ROW_HEIGHT = 30;
    private static final int TOP = 34;
    private static final int TEXT_WIDTH = 220;

    public QuestBoardScreen(QuestBoardMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 320;
        imageHeight = TOP + ROW_HEIGHT * 6 + 6;
    }

    @Override
    protected void init() {
        super.init();
        var entries = menu.state().entries();
        for (int i = 0; i < entries.size(); i++) {
            QuestBoardMenu.Entry entry = entries.get(i);
            int y = topPos + TOP + i * ROW_HEIGHT + 4;
            String key = switch (entry.state()) {
                case QuestBoardMenu.AVAILABLE -> "accept";
                case QuestBoardMenu.READY -> "turn_in";
                case QuestBoardMenu.HUNT -> "summon";
                default -> "active";
            };
            Button primary = Button.builder(Component.translatable("gui.livingadventurers." + key), press(i * 2))
                    .bounds(leftPos + 234, y, 60, 20).build();
            primary.active = entry.state() != QuestBoardMenu.IN_PROGRESS;
            addRenderableWidget(primary);
            if (entry.state() != QuestBoardMenu.AVAILABLE) {
                addRenderableWidget(Button.builder(Component.literal("X"), press(i * 2 + 1))
                        .bounds(leftPos + 296, y, 18, 20).build());
            }
        }
    }

    private Button.OnPress press(int buttonId) {
        return button -> {
            if (minecraft != null && minecraft.gameMode != null) {
                button.active = false;
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
            }
        };
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF02B1D10);
        graphics.fill(leftPos + 2, topPos + 2, leftPos + imageWidth - 2, topPos + imageHeight - 2, 0xF04A3420);
        for (int i = 0; i < menu.state().entries().size(); i++) {
            int y = topPos + TOP + i * ROW_HEIGHT;
            graphics.fill(leftPos + 5, y + 1, leftPos + imageWidth - 5, y + ROW_HEIGHT - 1, 0xFFD9C49A);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 8, 0xFFF1D28A, false);
        graphics.drawString(font, menu.state().header(), 8, 21, 0xFFFFFFFF, false);
        var entries = menu.state().entries();
        if (entries.isEmpty()) {
            graphics.drawString(font, Component.translatable("gui.livingadventurers.empty"), 8, TOP + 8, 0xFFFFFFFF, false);
        }
        for (int i = 0; i < entries.size(); i++) {
            QuestBoardMenu.Entry entry = entries.get(i);
            int y = TOP + i * ROW_HEIGHT + 5;
            Component line = entry.state() == QuestBoardMenu.AVAILABLE ? entry.title()
                    : entry.title().copy().append(" (" + entry.progress() + "/" + entry.count() + ")");
            drawClipped(graphics, line, y, 0xFF2B1D10);
            drawClipped(graphics, entry.reward(), y + 12, 0xFF5E4426);
        }
    }

    private void drawClipped(GuiGraphics graphics, Component text, int y, int color) {
        var lines = font.split(text, TEXT_WIDTH);
        if (!lines.isEmpty()) graphics.drawString(font, lines.get(0), 9, y, color, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        // Full reward text on hover, since rows are clipped.
        for (int i = 0; i < menu.state().entries().size(); i++) {
            if (isHovering(6, TOP + i * ROW_HEIGHT, 224, ROW_HEIGHT, mouseX, mouseY)) {
                graphics.renderTooltip(font, font.split(menu.state().entries().get(i).reward(), 200), mouseX, mouseY);
            }
        }
    }
}
