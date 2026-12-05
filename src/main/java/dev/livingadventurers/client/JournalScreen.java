package dev.livingadventurers.client;

import dev.livingadventurers.item.Magestone;
import dev.livingadventurers.journal.JournalMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class JournalScreen extends AbstractContainerScreen<JournalMenu> {
    private static final int MISSIONS = 0;
    private static final int PROFILE = 1;
    private static final int PARTY = 2;
    private static final int RUMORS = 3;
    private static final int TOP = 32;
    private static final int ROW = 34;
    private static final int INK = 0xFF2B1D10;
    private static final int INK_SOFT = 0xFF5E4426;

    /** Survives the reopening that follows every action. */
    private static int tab = MISSIONS;

    public JournalScreen(JournalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 320;
        imageHeight = 226;
    }

    @Override
    protected void init() {
        super.init();
        String[] keys = {"missions", "profile", "party", "rumors"};
        for (int i = 0; i < keys.length; i++) {
            int index = i;
            Button button = Button.builder(Component.translatable("gui.livingadventurers.journal.tab." + keys[i]), b -> {
                tab = index;
                rebuildWidgets();
            }).bounds(leftPos + 6 + i * 78, topPos + 6, 76, 18).build();
            button.active = tab != i;
            addRenderableWidget(button);
        }
        JournalMenu.State state = menu.state();
        if (tab == MISSIONS) {
            for (int i = 0; i < state.missions().size() && i < 5; i++) {
                addRenderableWidget(button("abandon", JournalMenu.ABANDON + i, leftPos + 240, topPos + TOP + i * ROW + 7, 68));
            }
        } else if (tab == PARTY) {
            initParty(state);
        }
    }

    private void initParty(JournalMenu.State state) {
        if (!state.inParty()) {
            addRenderableWidget(button("create", JournalMenu.CREATE, leftPos + 8, topPos + TOP + 8, 120));
            for (int i = 0; i < state.invites().size() && i < 3; i++) {
                int y = topPos + TOP + 70 + i * 22;
                addRenderableWidget(button("accept", JournalMenu.ACCEPT + i, leftPos + 160, y, 70));
                addRenderableWidget(button("decline", JournalMenu.DECLINE + i, leftPos + 234, y, 74));
            }
            return;
        }
        for (int i = 0; i < state.members().size() && i < JournalMenu.MAX_ROWS; i++) {
            if (state.leader() && !state.members().get(i).leader()) {
                addRenderableWidget(Button.builder(Component.literal("X"), press(JournalMenu.KICK + i))
                        .bounds(leftPos + 134, topPos + TOP + 16 + i * 18, 16, 16).build());
            }
        }
        if (state.leader()) {
            for (int i = 0; i < state.candidates().size() && i < JournalMenu.MAX_ROWS; i++) {
                addRenderableWidget(button("invite", JournalMenu.INVITE + i, leftPos + 250, topPos + TOP + 16 + i * 18, 58));
            }
            addRenderableWidget(button("disband", JournalMenu.DISBAND, leftPos + 8, topPos + imageHeight - 26, 80));
        }
        addRenderableWidget(button("leave", JournalMenu.LEAVE, leftPos + (state.leader() ? 92 : 8), topPos + imageHeight - 26, 80));
    }

    private Button button(String key, int id, int x, int y, int width) {
        return Button.builder(Component.translatable("gui.livingadventurers.journal." + key), press(id))
                .bounds(x, y, width, 16).build();
    }

    private Button.OnPress press(int id) {
        return b -> {
            if (minecraft != null && minecraft.gameMode != null) {
                b.active = false;
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
            }
        };
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF02B1D10);
        graphics.fill(leftPos + 2, topPos + 2, leftPos + imageWidth - 2, topPos + imageHeight - 2, 0xF04A3420);
        graphics.fill(leftPos + 4, topPos + TOP - 4, leftPos + imageWidth - 4, topPos + imageHeight - 4, 0xFFD9C49A);
        if (tab == PROFILE) {
            for (Magestone stone : Magestone.values()) {
                ItemStack stack = stone.stack(1);
                graphics.renderItem(stack, leftPos + 14 + stone.ordinal() * 74, topPos + TOP + 112);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        JournalMenu.State state = menu.state();
        switch (tab) {
            case MISSIONS -> labelsMissions(graphics, state);
            case PROFILE -> labelsProfile(graphics, state);
            case RUMORS -> labelsRumors(graphics, state);
            default -> labelsParty(graphics, state);
        }
    }

    private void text(GuiGraphics graphics, Component text, int x, int y, int width, int color) {
        List<FormattedCharSequence> lines = font.split(text, width);
        if (!lines.isEmpty()) graphics.drawString(font, lines.get(0), x, y, color, false);
    }

    private void wrapped(GuiGraphics graphics, Component text, int x, int y, int width, int color) {
        int line = 0;
        for (FormattedCharSequence sequence : font.split(text, width)) {
            graphics.drawString(font, sequence, x, y + line * 10, color, false);
            line++;
        }
    }

    private void labelsMissions(GuiGraphics graphics, JournalMenu.State state) {
        if (state.missions().isEmpty()) {
            wrapped(graphics, Component.translatable(state.member() ? "gui.livingadventurers.journal.no_missions"
                    : "gui.livingadventurers.journal.not_member"), 10, TOP + 6, 296, INK);
            return;
        }
        for (int i = 0; i < state.missions().size() && i < 5; i++) {
            JournalMenu.Mission m = state.missions().get(i);
            int y = TOP + i * ROW;
            graphics.fill(8, y + 1, 312, y + ROW - 2, 0x22000000);
            text(graphics, Component.translatable("gui.livingadventurers.journal.mission.progress",
                    m.title(), m.progress(), m.count()), 12, y + 4, 224, INK);
            Component status = switch (m.state()) {
                case JournalMenu.READY -> Component.translatable("gui.livingadventurers.journal.mission.ready");
                case JournalMenu.HUNT -> Component.translatable("gui.livingadventurers.journal.mission.hunt");
                default -> Component.translatable(m.errand() ? "gui.livingadventurers.journal.mission.errand"
                        : "gui.livingadventurers.journal.mission.board");
            };
            text(graphics, status, 12, y + 15, 224, m.state() == JournalMenu.READY ? 0xFF1F6B1F : INK_SOFT);
            text(graphics, m.detail().getString().isEmpty() ? m.reward() : m.detail(), 12, y + 25, 224, INK_SOFT);
        }
    }

    private void labelsProfile(GuiGraphics graphics, JournalMenu.State state) {
        graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.rank", state.rank()), 12, TOP + 4, INK, false);
        Component xp = state.xpToNext() <= 0
                ? Component.translatable("gui.livingadventurers.journal.xp_max", state.xp())
                : Component.translatable("gui.livingadventurers.journal.xp", state.xp(), state.xpToNext());
        graphics.drawString(font, xp, 12, TOP + 20, INK, false);
        int barX = 12;
        int barY = TOP + 34;
        int barWidth = 296;
        graphics.fill(barX - 1, barY - 1, barX + barWidth + 1, barY + 9, 0xFF2B1D10);
        graphics.fill(barX, barY, barX + barWidth, barY + 8, 0xFF8C7650);
        double fraction = state.xpToNext() <= 0 ? 1.0D : Math.min(1.0D, (double) state.xp() / state.xpToNext());
        graphics.fill(barX, barY, barX + (int) (barWidth * fraction), barY + 8, 0xFF3FA34D);
        graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.completed", state.completed()),
                12, TOP + 52, INK, false);
        if (!state.member()) {
            text(graphics, Component.translatable("gui.livingadventurers.journal.not_member"), 12, TOP + 66, 296, INK_SOFT);
        }
        graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.wallet"), 12, TOP + 98, INK, false);
        for (Magestone stone : Magestone.values()) {
            int x = 14 + stone.ordinal() * 74;
            graphics.drawString(font, "x" + state.stones()[stone.ordinal()], x + 20, TOP + 116, INK, false);
        }
        graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.party_size",
                state.members().size(), state.maxParty()), 12, TOP + 142, INK, false);
    }

    private void labelsRumors(GuiGraphics graphics, JournalMenu.State state) {
        if (state.rumors().isEmpty()) {
            wrapped(graphics, Component.translatable("gui.livingadventurers.journal.no_rumors"), 10, TOP + 6, 296, INK);
            return;
        }
        for (int i = 0; i < state.rumors().size() && i < 8; i++) {
            wrapped(graphics, state.rumors().get(i), 10, TOP + 4 + i * 22, 296, INK);
        }
    }

    private void labelsParty(GuiGraphics graphics, JournalMenu.State state) {
        if (!state.inParty()) {
            wrapped(graphics, Component.translatable("gui.livingadventurers.journal.no_party"), 140, TOP + 8, 170, INK);
            wrapped(graphics, Component.translatable("gui.livingadventurers.journal.party_hint"), 10, TOP + 34, 296, INK_SOFT);
            if (!state.invites().isEmpty()) {
                graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.invites"), 160, TOP + 58, INK, false);
            }
            for (int i = 0; i < state.invites().size() && i < 3; i++) {
                text(graphics, Component.translatable("gui.livingadventurers.journal.invite_from", state.invites().get(i).from()),
                        10, TOP + 74 + i * 22, 146, INK);
            }
            return;
        }
        graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.members"), 10, TOP + 2, INK, false);
        for (int i = 0; i < state.members().size() && i < JournalMenu.MAX_ROWS; i++) {
            JournalMenu.Member m = state.members().get(i);
            int y = TOP + 20 + i * 18;
            Component line = Component.literal(m.name() + " ").append(m.rank());
            if (m.leader()) line = line.copy().append(Component.literal(" *"));
            text(graphics, m.online() ? line : Component.literal(m.name() + " (")
                    .append(Component.translatable("gui.livingadventurers.journal.offline")).append(")"), 10, y, 120,
                    m.online() ? INK : INK_SOFT);
        }
        if (state.leader()) {
            graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.players"), 160, TOP + 2, INK, false);
            if (state.candidates().isEmpty()) {
                text(graphics, Component.translatable("gui.livingadventurers.journal.no_players"), 160, TOP + 20, 150, INK_SOFT);
            }
            for (int i = 0; i < state.candidates().size() && i < JournalMenu.MAX_ROWS; i++) {
                JournalMenu.Candidate c = state.candidates().get(i);
                text(graphics, Component.literal(c.name() + " ").append(c.rank()), 160, TOP + 20 + i * 18, 86, INK);
            }
        }
        graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.party_size",
                state.members().size(), state.maxParty()), 200, imageHeight - 22, INK, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (tab == MISSIONS) {
            for (int i = 0; i < menu.state().missions().size() && i < 5; i++) {
                if (isHovering(8, TOP + i * ROW, 228, ROW, mouseX, mouseY)) {
                    graphics.renderTooltip(font, font.split(menu.state().missions().get(i).reward(), 200), mouseX, mouseY);
                }
            }
        }
    }
}
