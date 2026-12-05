package dev.livingadventurers.client;

import dev.livingadventurers.dialog.DialogMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

/** A dialogue wheel: the speaker in the middle, one sector per reply, speech above and details below. */
public class RadialDialogScreen extends AbstractContainerScreen<DialogMenu> {
    private static final long OPEN_MILLIS = 140L;
    private static final int PANEL = 0xE01A120C;
    private static final int TRIM = 0xFFC9A15A;
    private static final int SECTOR = 0xD83B2A1B;
    private static final int SECTOR_HOVER = 0xF07A5528;
    private static final int SECTOR_DISABLED = 0xB0262019;

    /** Horizontal pixel run relative to the wheel centre, precomputed so drawing stays cheap. */
    private record Run(int y, int x1, int x2) {}

    private final List<List<Run>> sectors = new ArrayList<>();
    private final List<List<Run>> hoverRims = new ArrayList<>();
    private final List<Run> disc = new ArrayList<>();
    private final List<Run> discRim = new ArrayList<>();
    private long openedAt;
    private int centerX;
    private int centerY;
    private int outer;
    private int inner;

    public RadialDialogScreen(DialogMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        imageWidth = width;
        imageHeight = height;
        super.init();
        centerX = width / 2;
        centerY = height / 2;
        outer = Math.max(70, Math.min(112, Math.min((height - 96) / 2, width / 2 - 12)));
        inner = outer * 46 / 100;
        buildShapes();
        if (openedAt == 0) openedAt = System.currentTimeMillis();
    }

    private void buildShapes() {
        sectors.clear();
        hoverRims.clear();
        disc.clear();
        discRim.clear();
        int count = menu.page().options().size();
        for (int i = 0; i < count; i++) {
            int index = i;
            sectors.add(runs(outer, (x, y) -> sectorAt(x, y, inner, outer, true) == index));
            hoverRims.add(runs(outer + 5, (x, y) -> sectorAt(x, y, outer + 1, outer + 5, true) == index));
        }
        int radius = inner - 4;
        disc.addAll(runs(radius, (x, y) -> x * x + y * y <= radius * radius));
        discRim.addAll(runs(radius + 2, (x, y) -> {
            int d = x * x + y * y;
            return d > radius * radius && d <= (radius + 2) * (radius + 2);
        }));
    }

    private interface Mask {
        boolean test(int x, int y);
    }

    private static List<Run> runs(int radius, Mask mask) {
        List<Run> result = new ArrayList<>();
        for (int y = -radius; y <= radius; y++) {
            int start = Integer.MIN_VALUE;
            for (int x = -radius; x <= radius + 1; x++) {
                boolean inside = x <= radius && mask.test(x, y);
                if (inside && start == Integer.MIN_VALUE) {
                    start = x;
                } else if (!inside && start != Integer.MIN_VALUE) {
                    result.add(new Run(y, start, x));
                    start = Integer.MIN_VALUE;
                }
            }
        }
        return result;
    }

    /** Sector 0 is centred at the top; indexes grow clockwise. Returns -1 outside the ring or in a gap. */
    private int sectorAt(double x, double y, int from, int to, boolean withGaps) {
        int count = menu.page().options().size();
        double distance = Math.sqrt(x * x + y * y);
        if (count == 0 || distance < from || distance > to) return -1;
        double step = Math.PI * 2 / count;
        double angle = Math.atan2(x, -y) + step / 2;
        angle = (angle % (Math.PI * 2) + Math.PI * 2) % (Math.PI * 2);
        int index = Math.min(count - 1, (int) (angle / step));
        if (withGaps && count > 1) {
            double within = angle - index * step;
            if (Math.min(within, step - within) * distance < 1.5D) return -1;
        }
        return index;
    }

    private int hovered(double mouseX, double mouseY) {
        return sectorAt(mouseX - centerX, mouseY - centerY, inner, outer + 6, false);
    }

    private void paint(GuiGraphics graphics, List<Run> shape, int color) {
        for (Run run : shape) {
            graphics.fill(centerX + run.x1(), centerY + run.y(), centerX + run.x2(), centerY + run.y() + 1, color);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        float progress = Math.min(1.0F, (System.currentTimeMillis() - openedAt) / (float) OPEN_MILLIS);
        float scale = 0.6F + 0.4F * (1 - (1 - progress) * (1 - progress));
        int hover = hovered(mouseX, mouseY);
        var options = menu.page().options();

        graphics.pose().pushPose();
        graphics.pose().translate(centerX, centerY, 0);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.pose().translate(-centerX, -centerY, 0);

        for (int i = 0; i < options.size(); i++) {
            boolean enabled = options.get(i).enabled();
            paint(graphics, sectors.get(i), !enabled ? SECTOR_DISABLED : i == hover ? SECTOR_HOVER : SECTOR);
            if (i == hover && enabled) paint(graphics, hoverRims.get(i), TRIM);
        }
        paint(graphics, disc, PANEL);
        paint(graphics, discRim, TRIM);

        double step = Math.PI * 2 / Math.max(1, options.size());
        int middle = (inner + outer) / 2;
        int labelWidth = options.size() > 5 ? 52 : 70;
        for (int i = 0; i < options.size(); i++) {
            DialogMenu.Option option = options.get(i);
            int x = centerX + (int) Math.round(Math.sin(i * step) * middle);
            int y = centerY - (int) Math.round(Math.cos(i * step) * middle);
            graphics.renderItem(option.icon(), x - 8, y - 14);
            List<FormattedCharSequence> lines = font.split(option.label(), labelWidth);
            int color = option.enabled() ? 0xFFFFF1D0 : 0xFF8A7F6C;
            for (int line = 0; line < Math.min(2, lines.size()); line++) {
                graphics.drawString(font, lines.get(line), x - font.width(lines.get(line)) / 2, y + 4 + line * 9, color, true);
            }
        }
        graphics.pose().popPose();

        // The portrait uses a scissor box, which ignores the pose, so it waits for the animation to finish.
        if (progress >= 1.0F && minecraft != null && minecraft.level != null
                && minecraft.level.getEntity(menu.page().entityId()) instanceof LivingEntity speaker) {
            int half = (inner - 4) * 7 / 10;
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, centerX - half, centerY - half,
                    centerX + half, centerY + half, half * 8 / 10, 0.0625F, mouseX, mouseY, speaker);
        }

        drawSpeech(graphics);
        drawDetails(graphics, hover);
    }

    private void drawSpeech(GuiGraphics graphics) {
        int boxWidth = Math.min(340, width - 16);
        List<FormattedCharSequence> lines = font.split(menu.page().speech(), boxWidth - 16);
        int space = centerY - outer - 8;
        int shown = Math.max(1, Math.min(lines.size(), (space - 18) / 10));
        int boxHeight = 18 + shown * 10;
        int top = Math.max(2, space - boxHeight);
        panel(graphics, centerX - boxWidth / 2, top, boxWidth, boxHeight);
        graphics.drawCenteredString(font, menu.page().speaker(), centerX, top + 4, 0xFFF1D28A);
        for (int i = 0; i < Math.min(shown, lines.size()); i++) {
            graphics.drawString(font, lines.get(i), centerX - font.width(lines.get(i)) / 2, top + 15 + i * 10, 0xFFFFFFFF, false);
        }
    }

    private void drawDetails(GuiGraphics graphics, int hover) {
        int boxWidth = Math.min(340, width - 16);
        Component text = hover >= 0 ? menu.page().options().get(hover).details()
                : Component.translatable("dialog.livingadventurers.choose");
        List<FormattedCharSequence> lines = font.split(text, boxWidth - 16);
        int top = centerY + outer + 8;
        int shown = Math.max(1, Math.min(lines.size(), (height - top - 10) / 10));
        panel(graphics, centerX - boxWidth / 2, top, boxWidth, 8 + shown * 10);
        for (int i = 0; i < Math.min(shown, lines.size()); i++) {
            graphics.drawString(font, lines.get(i), centerX - font.width(lines.get(i)) / 2, top + 5 + i * 10, 0xFFE8DCC0, false);
        }
    }

    private void panel(GuiGraphics graphics, int x, int y, int w, int h) {
        graphics.fill(x, y, x + w, y + h, PANEL);
        graphics.fill(x, y, x + w, y + 1, TRIM);
        graphics.fill(x, y + h - 1, x + w, y + h, TRIM);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) choose(hovered(mouseX, mouseY));
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return true;
    }

    /** Number keys 1-8 pick a reply. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode >= '1' && keyCode <= '8') {
            choose(keyCode - '1');
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void choose(int index) {
        var options = menu.page().options();
        if (index < 0 || index >= options.size() || !options.get(index).enabled()
                || minecraft == null || minecraft.gameMode == null) return;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
    }
}
