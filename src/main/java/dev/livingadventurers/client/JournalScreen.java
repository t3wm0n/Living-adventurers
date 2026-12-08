package dev.livingadventurers.client;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.item.Magestone;
import dev.livingadventurers.journal.JournalMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** An open leather-bound book: missions and rumors on the pages, tabs as bookmarks on the edge. */
public class JournalScreen extends AbstractContainerScreen<JournalMenu> {
    private static final ResourceLocation BOOK = LivingAdventurers.id("textures/gui/journal.png");
    private static final int MISSIONS = 0;
    private static final int PROFILE = 1;
    private static final int PARTY = 2;
    private static final int RUMORS = 3;
    private static final int LEFT = 20;
    private static final int RIGHT = 190;
    private static final int PAGE_W = 148;
    private static final int TOP = 18;
    private static final int ENTRY = 38;
    private static final int MAX_ENTRIES = 5;
    private static final int INK = 0xFF2B1D10;
    private static final int INK_SOFT = 0xFF5E4426;
    private static final int GREEN = 0xFF1F6B1F;
    private static final String[] TABS = {"missions", "profile", "party", "rumors"};

    /** Survive the reopening that follows every action. */
    private static int tab = MISSIONS;
    private static int selected = 0;
    private static boolean actionPending;

    private final boolean quiet;
    private boolean opened;

    public JournalScreen(JournalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 360;
        imageHeight = 224;
        quiet = actionPending;
    }

    private void play(net.neoforged.neoforge.registries.DeferredHolder<SoundEvent, SoundEvent> sound, float pitch) {
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound.get(), pitch, 0.9F));
    }

    @Override
    protected void init() {
        super.init();
        if (!opened) {
            opened = true;
            if (!quiet) play(ModRegistry.JOURNAL_OPEN, 1.0F);
        }
        actionPending = false;
        JournalMenu.State state = menu.state();
        if (tab == MISSIONS) {
            if (!state.missions().isEmpty()) {
                selected = Math.max(0, Math.min(selected, state.missions().size() - 1));
                addRenderableWidget(ink("abandon", JournalMenu.ABANDON + selected, RIGHT + 30, TOP + 168, 88));
            }
        } else if (tab == PARTY) {
            initParty(state);
        }
    }

    @Override
    public void removed() {
        super.removed();
        if (!actionPending) play(ModRegistry.JOURNAL_CLOSE, 1.0F);
    }

    private void initParty(JournalMenu.State state) {
        if (!state.inParty()) {
            addRenderableWidget(ink("create", JournalMenu.CREATE, LEFT + 4, TOP + 150, 120));
            for (int i = 0; i < state.invites().size() && i < 3; i++) {
                int y = TOP + 40 + i * 24;
                addRenderableWidget(ink("accept", JournalMenu.ACCEPT + i, RIGHT + 4, y + 10, 66));
                addRenderableWidget(ink("decline", JournalMenu.DECLINE + i, RIGHT + 74, y + 10, 66));
            }
            return;
        }
        for (int i = 0; i < state.members().size() && i < JournalMenu.MAX_ROWS; i++) {
            if (state.leader() && !state.members().get(i).leader()) {
                addRenderableWidget(new InkButton(leftPos + LEFT + 126, topPos + TOP + 33 + i * 18, 16, 14, Component.literal("X"),
                        press(JournalMenu.KICK + i)));
            }
        }
        if (state.leader()) {
            for (int i = 0; i < state.candidates().size() && i < JournalMenu.MAX_ROWS; i++) {
                addRenderableWidget(ink("invite", JournalMenu.INVITE + i, RIGHT + 86, TOP + 31 + i * 18, 58));
            }
            addRenderableWidget(ink("disband", JournalMenu.DISBAND, LEFT, TOP + 172, 68));
        }
        addRenderableWidget(ink("leave", JournalMenu.LEAVE, LEFT + (state.leader() ? 72 : 0), TOP + 172, 68));
    }

    private Button ink(String key, int id, int x, int y, int width) {
        return new InkButton(leftPos + x, topPos + y, width, 15, Component.translatable("gui.livingadventurers.journal." + key), press(id));
    }

    private Button.OnPress press(int id) {
        return b -> {
            if (minecraft != null && minecraft.gameMode != null) {
                b.active = false;
                actionPending = true;
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
            }
        };
    }

    // ---- input ----

    private int tabAt(double mx, double my) {
        for (int i = 0; i < TABS.length; i++) {
            int x = leftPos + imageWidth - 3;
            int y = topPos + 14 + i * 30;
            if (mx >= x && mx < x + 30 && my >= y && my < y + 26) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            int index = tabAt(mx, my);
            if (index >= 0) {
                if (index != tab) {
                    tab = index;
                    play(ModRegistry.JOURNAL_PAGE, 1.0F);
                    rebuildWidgets();
                }
                return true;
            }
            if (tab == MISSIONS) {
                int size = menu.state().missions().size();
                double rx = mx - leftPos;
                double ry = my - topPos;
                if (rx >= LEFT - 2 && rx < LEFT + PAGE_W && ry >= TOP + 22) {
                    int i = (int) ((ry - TOP - 22) / ENTRY);
                    if (i >= 0 && i < Math.min(size, MAX_ENTRIES) && i != selected) {
                        selected = i;
                        play(ModRegistry.JOURNAL_SCRATCH, 1.0F);
                        rebuildWidgets();
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    // ---- drawing ----

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BOOK, leftPos, topPos, 0, 0, 360, 224, 512, 288);
        for (int i = 0; i < TABS.length; i++) {
            boolean active = i == tab;
            graphics.blit(BOOK, leftPos + imageWidth - 3 + (active ? 3 : 0), topPos + 14 + i * 30, i * 32 + (active ? 132 : 0), 232, 30, 26, 512, 288);
        }
        if (tab == PROFILE) {
            for (Magestone stone : Magestone.values()) {
                int col = stone.ordinal() % 2;
                int row = stone.ordinal() / 2;
                graphics.renderItem(stone.stack(1), leftPos + RIGHT + 8 + col * 70, topPos + TOP + 40 + row * 30);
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
        // Page numbers, like the folio of a real book.
        graphics.drawString(font, String.valueOf(tab * 2 + 1), LEFT + 2, 204, INK_SOFT, false);
        graphics.drawString(font, String.valueOf(tab * 2 + 2), RIGHT + PAGE_W - 8, 204, INK_SOFT, false);
    }

    private void heading(GuiGraphics graphics, Component text, int x) {
        Component bold = text.copy().withStyle(ChatFormatting.BOLD);
        int w = font.width(bold);
        graphics.drawString(font, bold, x + (PAGE_W - w) / 2, TOP, INK, false);
        divider(graphics, x, TOP + 12);
    }

    private void divider(GuiGraphics graphics, int x, int y) {
        graphics.fill(x + 4, y, x + PAGE_W / 2 - 5, y + 1, INK_SOFT);
        graphics.fill(x + PAGE_W / 2 + 5, y, x + PAGE_W - 4, y + 1, INK_SOFT);
        graphics.fill(x + PAGE_W / 2 - 1, y - 1, x + PAGE_W / 2 + 1, y + 2, INK_SOFT);
    }

    /** Wraps text over as many lines as fit; returns the y after the last line. */
    private int wrapped(GuiGraphics graphics, Component text, int x, int y, int width, int color, int maxLines) {
        int line = 0;
        List<FormattedCharSequence> lines = font.split(text, width);
        for (FormattedCharSequence sequence : lines) {
            if (line >= maxLines) break;
            graphics.drawString(font, sequence, x, y + line * 10, color, false);
            line++;
        }
        return y + line * 10;
    }

    private void bar(GuiGraphics graphics, int x, int y, int w, int h, double fraction, int color) {
        graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, INK);
        graphics.fill(x, y, x + w, y + h, 0xFFB89F6E);
        graphics.fill(x, y, x + (int) (w * Math.max(0.0D, Math.min(1.0D, fraction))), y + h, color);
    }

    private void labelsMissions(GuiGraphics graphics, JournalMenu.State state) {
        heading(graphics, Component.translatable("gui.livingadventurers.journal.tab.missions"), LEFT);
        if (state.missions().isEmpty()) {
            wrapped(graphics, Component.translatable(state.member() ? "gui.livingadventurers.journal.no_missions"
                    : "gui.livingadventurers.journal.not_member"), LEFT + 4, TOP + 28, PAGE_W - 8, INK, 12);
            return;
        }
        for (int i = 0; i < state.missions().size() && i < MAX_ENTRIES; i++) {
            JournalMenu.Mission m = state.missions().get(i);
            int y = TOP + 22 + i * ENTRY;
            if (i == selected) {
                graphics.fill(LEFT - 3, y - 2, LEFT + PAGE_W - 2, y + ENTRY - 3, 0x30502A10);
                graphics.fill(LEFT - 3, y - 2, LEFT - 1, y + ENTRY - 3, 0xFF8C2A2A);
            }
            wrapped(graphics, m.title(), LEFT + 2, y, PAGE_W - 22, INK, 2);
            Component mark = Component.literal(switch (m.state()) {
                case JournalMenu.READY -> "✔";
                case JournalMenu.HUNT -> "!";
                default -> "…";
            });
            graphics.drawString(font, mark, LEFT + PAGE_W - 14, y, m.state() == JournalMenu.READY ? GREEN : INK_SOFT, false);
            double fraction = m.count() <= 0 ? 0 : (double) m.progress() / m.count();
            bar(graphics, LEFT + 2, y + 24, PAGE_W - 40, 4, fraction, m.state() == JournalMenu.READY ? 0xFF3FA34D : 0xFFB5651D);
            graphics.drawString(font, m.progress() + "/" + m.count(), LEFT + PAGE_W - 34, y + 22, INK_SOFT, false);
        }
        JournalMenu.Mission m = state.missions().get(Math.max(0, Math.min(selected, state.missions().size() - 1)));
        int y = wrapped(graphics, m.title().copy().withStyle(ChatFormatting.BOLD), RIGHT + 2, TOP, PAGE_W - 4, INK, 2);
        divider(graphics, RIGHT, y + 1);
        y += 7;
        Component status = switch (m.state()) {
            case JournalMenu.READY -> Component.translatable("gui.livingadventurers.journal.mission.ready");
            case JournalMenu.HUNT -> Component.translatable("gui.livingadventurers.journal.mission.hunt");
            default -> Component.translatable(m.errand() ? "gui.livingadventurers.journal.mission.errand"
                    : "gui.livingadventurers.journal.mission.board");
        };
        graphics.drawString(font, status, RIGHT + 2, y, m.state() == JournalMenu.READY ? GREEN : INK_SOFT, false);
        y += 11;
        bar(graphics, RIGHT + 2, y, PAGE_W - 40, 5, m.count() <= 0 ? 0 : (double) m.progress() / m.count(),
                m.state() == JournalMenu.READY ? 0xFF3FA34D : 0xFFB5651D);
        graphics.drawString(font, m.progress() + "/" + m.count(), RIGHT + PAGE_W - 34, y - 2, INK, false);
        y += 11;
        if (!m.detail().getString().isEmpty()) {
            graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.where").withStyle(ChatFormatting.ITALIC), RIGHT + 2, y, INK_SOFT, false);
            y = wrapped(graphics, m.detail(), RIGHT + 2, y + 10, PAGE_W - 4, INK, 8) + 4;
        }
        graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.reward").withStyle(ChatFormatting.ITALIC), RIGHT + 2, y, INK_SOFT, false);
        wrapped(graphics, m.reward(), RIGHT + 2, y + 10, PAGE_W - 4, INK, Math.max(2, (TOP + 164 - y - 10) / 10));
    }

    private void labelsProfile(GuiGraphics graphics, JournalMenu.State state) {
        heading(graphics, Component.translatable("gui.livingadventurers.journal.tab.profile"), LEFT);
        graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.rank_label"), LEFT + 4, TOP + 24, INK_SOFT, false);
        graphics.pose().pushPose();
        graphics.pose().translate(LEFT + 4, TOP + 36, 0);
        graphics.pose().scale(2.0F, 2.0F, 1.0F);
        graphics.drawString(font, state.rank(), 0, 0, INK, false);
        graphics.pose().popPose();
        if (state.prestige() > 0) {
            graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.prestige", state.prestige()).withStyle(ChatFormatting.DARK_PURPLE),
                    LEFT + 4, TOP + 56, INK, false);
        }
        Component xp = Component.translatable("gui.livingadventurers.journal.xp", state.xp(), state.xpToNext());
        graphics.drawString(font, xp, LEFT + 4, TOP + 70, INK, false);
        double fraction = state.xpToNext() <= 0 ? 1.0D : (double) state.xp() / state.xpToNext();
        bar(graphics, LEFT + 4, TOP + 82, PAGE_W - 12, 7, fraction, 0xFF3FA34D);
        graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.completed", state.completed()), LEFT + 4, TOP + 100, INK, false);
        graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.party_size",
                state.members().size(), state.maxParty()), LEFT + 4, TOP + 114, INK, false);
        if (!state.member()) {
            wrapped(graphics, Component.translatable("gui.livingadventurers.journal.not_member"), LEFT + 4, TOP + 134, PAGE_W - 8, INK_SOFT, 5);
        }
        heading(graphics, Component.translatable("gui.livingadventurers.journal.wallet"), RIGHT);
        for (Magestone stone : Magestone.values()) {
            int col = stone.ordinal() % 2;
            int row = stone.ordinal() / 2;
            graphics.drawString(font, "x" + state.stones()[stone.ordinal()], RIGHT + 28 + col * 70, TOP + 44 + row * 30, INK, false);
        }
    }

    private void labelsRumors(GuiGraphics graphics, JournalMenu.State state) {
        heading(graphics, Component.translatable("gui.livingadventurers.journal.tab.rumors"), LEFT);
        if (state.rumors().isEmpty()) {
            wrapped(graphics, Component.translatable("gui.livingadventurers.journal.no_rumors"), LEFT + 4, TOP + 28, PAGE_W - 8, INK, 12);
            return;
        }
        int[] y = {TOP + 22, TOP + 22};
        for (int i = 0; i < state.rumors().size() && i < 8; i++) {
            int page = i < 4 ? 0 : 1;
            int x = page == 0 ? LEFT : RIGHT;
            graphics.drawString(font, "•", x + 2, y[page], INK_SOFT, false);
            y[page] = wrapped(graphics, state.rumors().get(i), x + 10, y[page], PAGE_W - 14, INK, 5) + 6;
        }
    }

    private void labelsParty(GuiGraphics graphics, JournalMenu.State state) {
        heading(graphics, Component.translatable("gui.livingadventurers.journal.tab.party"), LEFT);
        if (!state.inParty()) {
            wrapped(graphics, Component.translatable("gui.livingadventurers.journal.no_party"), LEFT + 4, TOP + 24, PAGE_W - 8, INK, 3);
            wrapped(graphics, Component.translatable("gui.livingadventurers.journal.party_hint"), LEFT + 4, TOP + 60, PAGE_W - 8, INK_SOFT, 8);
            heading(graphics, Component.translatable("gui.livingadventurers.journal.invites"), RIGHT);
            for (int i = 0; i < state.invites().size() && i < 3; i++) {
                wrapped(graphics, Component.translatable("gui.livingadventurers.journal.invite_from", state.invites().get(i).from()),
                        RIGHT + 4, TOP + 28 + i * 24, PAGE_W - 8, INK, 1);
            }
            return;
        }
        for (int i = 0; i < state.members().size() && i < JournalMenu.MAX_ROWS; i++) {
            JournalMenu.Member m = state.members().get(i);
            int y = TOP + 36 + i * 18;
            Component line = Component.literal(m.name() + " ").append(m.rank());
            if (m.leader()) line = line.copy().append(Component.literal(" ★"));
            Component shown = m.online() ? line : Component.literal(m.name() + " (")
                    .append(Component.translatable("gui.livingadventurers.journal.offline")).append(")");
            graphics.drawString(font, font.plainSubstrByWidth(shown.getString(), PAGE_W - 26), LEFT + 4, y, m.online() ? INK : INK_SOFT, false);
        }
        graphics.drawString(font, Component.translatable("gui.livingadventurers.journal.party_size",
                state.members().size(), state.maxParty()), LEFT + 4, TOP + 22, INK_SOFT, false);
        if (state.leader()) {
            heading(graphics, Component.translatable("gui.livingadventurers.journal.players"), RIGHT);
            if (state.candidates().isEmpty()) {
                wrapped(graphics, Component.translatable("gui.livingadventurers.journal.no_players"), RIGHT + 4, TOP + 28, PAGE_W - 8, INK_SOFT, 4);
            }
            for (int i = 0; i < state.candidates().size() && i < JournalMenu.MAX_ROWS; i++) {
                JournalMenu.Candidate c = state.candidates().get(i);
                graphics.drawString(font, font.plainSubstrByWidth(c.name() + " " + c.rank().getString(), 80), RIGHT + 4, TOP + 35 + i * 18, INK, false);
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int hovered = tabAt(mouseX, mouseY);
        if (hovered >= 0) {
            graphics.renderTooltip(font, Component.translatable("gui.livingadventurers.journal.tab." + TABS[hovered]), mouseX, mouseY);
        }
    }
}
