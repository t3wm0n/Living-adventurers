package dev.livingadventurers.dialog;

import dev.livingadventurers.Config;
import dev.livingadventurers.core.AdventurerData;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.core.RankSettings;
import dev.livingadventurers.entity.AdventurerEntity;
import dev.livingadventurers.explore.ExploreManager;
import dev.livingadventurers.entity.GuildmasterEntity;
import dev.livingadventurers.guild.PlayerQuests;
import dev.livingadventurers.guild.QuestBoardMenu;
import dev.livingadventurers.guild.QuestDefinition;
import dev.livingadventurers.guild.QuestManager;
import dev.livingadventurers.item.Magestone;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import dev.livingadventurers.guild.Tavern;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Server side of the radial conversations. Nothing sent by the client is trusted beyond the chosen index. */
public final class DialogManager {
    private static final String CONTRACT = "contract|";
    private static final String DO = "do|";
    private static final String DROP = "drop|";

    public static void openRoot(ServerPlayer player, LivingEntity speaker) {
        if (speaker instanceof AdventurerEntity adventurer) {
            adventurerRoot(player, adventurer);
        } else if (speaker instanceof GuildmasterEntity) {
            guildRoot(player, speaker);
        }
    }

    static void handle(ServerPlayer player, @Nullable Entity entity, String action) {
        if (action.equals("bye")) {
            player.closeContainer();
        } else if (entity instanceof AdventurerEntity adventurer) {
            handleAdventurer(player, adventurer, action);
        } else if (entity instanceof GuildmasterEntity guildmaster) {
            handleGuildmaster(player, guildmaster, action);
        }
    }

    private static void open(ServerPlayer player, LivingEntity speaker, Component speech, List<DialogMenu.Option> options) {
        DialogMenu.Page page = new DialogMenu.Page(speaker.getId(), speaker.getDisplayName(), speech,
                List.copyOf(options.subList(0, Math.min(DialogMenu.MAX_OPTIONS, options.size()))));
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new DialogMenu(id, page), speaker.getDisplayName()),
                page::write);
        if (speaker instanceof AdventurerEntity adventurer) adventurer.setConversationPartner(player);
    }

    private static DialogMenu.Option option(String action, Item icon, String key) {
        return option(action, icon, text(key), text(key + ".hint"), true);
    }

    private static DialogMenu.Option option(String action, Item icon, Component label, Component details, boolean enabled) {
        return new DialogMenu.Option(action, new ItemStack(icon), label, details, enabled);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("dialog.livingadventurers." + key, args);
    }

    // ---- adventurer ----

    private static void adventurerRoot(ServerPlayer player, AdventurerEntity adventurer) {
        boolean hasErrand = QuestManager.errandFrom(player, adventurer.getUUID()).isPresent();
        List<DialogMenu.Option> options = new ArrayList<>();
        options.add(option("trade", Magestone.COMMON.item(), "trade"));
        options.add(option("errand", hasErrand ? Items.FILLED_MAP : Items.WRITABLE_BOOK, hasErrand ? "report" : "errand"));
        options.add(option("rumor", Items.MAP, "rumor"));
        options.add(option("about", Items.NAME_TAG, "about"));
        options.add(option("bye", Items.OAK_DOOR, "bye"));
        open(player, adventurer, text("greeting." + adventurer.style().getSerializedName()), options);
    }

    private static void handleAdventurer(ServerPlayer player, AdventurerEntity adventurer, String action) {
        switch (action) {
            case "trade" -> {
                player.closeContainer();
                adventurer.startTrading(player);
            }
            case "errand" -> errandPage(player, adventurer);
            case "rumor" -> rumorOffer(player, adventurer);
            case "rumor_pay" -> open(player, adventurer,
                    ExploreManager.adventurerRumor(player, adventurer.getUUID(), adventurer.rank()).text(),
                    List.of(option("root", Items.ARROW, "back"), option("bye", Items.OAK_DOOR, "bye")));
            case "errand_accept" -> {
                QuestManager.acceptErrand(player, adventurer);
                errandPage(player, adventurer);
            }
            case "errand_turn_in" -> {
                QuestManager.turnInErrand(player, adventurer);
                adventurerRoot(player, adventurer);
            }
            case "errand_drop" -> {
                QuestManager.abandonErrand(player, adventurer.getUUID());
                adventurerRoot(player, adventurer);
            }
            case "about" -> open(player, adventurer, text("about.speech", adventurer.rank().name(),
                            Component.translatable("style.livingadventurers." + adventurer.style().getSerializedName()),
                            (int) adventurer.getHealth(), (int) adventurer.getMaxHealth()),
                    List.of(option("root", Items.ARROW, "back"), option("bye", Items.OAK_DOOR, "bye")));
            default -> adventurerRoot(player, adventurer);
        }
    }

    private static void rumorOffer(ServerPlayer player, AdventurerEntity adventurer) {
        List<DialogMenu.Option> options = new ArrayList<>();
        int cost = ExploreManager.rumorCost(adventurer.rank());
        Component speech;
        if (ExploreManager.askedBefore(player, adventurer.getUUID())) {
            speech = text("rumor.asked");
        } else {
            speech = text("rumor.price", cost, Magestone.COMMON.count(player));
            options.add(option("rumor_pay", Magestone.COMMON.item(), text("rumor.pay", cost), text("rumor.pay.hint"),
                    Magestone.COMMON.count(player) >= cost));
        }
        options.add(option("root", Items.ARROW, "back"));
        open(player, adventurer, speech, options);
    }

    private static void errandPage(ServerPlayer player, AdventurerEntity adventurer) {
        List<DialogMenu.Option> options = new ArrayList<>();
        Component speech;
        Optional<PlayerQuests.Active> active = QuestManager.errandFrom(player, adventurer.getUUID());
        QuestDefinition def = active.map(a -> QuestDefinition.get(a.quest())).orElse(null);
        if (def != null) {
            int done = QuestManager.progress(player, active.get(), def);
            boolean ready = done >= def.required(active.get());
            speech = text(ready ? "errand.ready" : "errand.waiting", def.title(), done, def.required(active.get()));
            options.add(option("errand_turn_in", Items.CHEST, text("turn_in"), def.rewardText(active.get().seed()), ready));
            options.add(option("errand_drop", Items.BARRIER, "drop"));
        } else if (QuestManager.errandLimitReached(player)) {
            speech = text("errand.limit");
        } else {
            Optional<QuestDefinition> offer = QuestManager.errandOffer(player, adventurer);
            if (offer.isPresent()) {
                speech = text("errand.offer", offer.get().title());
                options.add(option("errand_accept", Items.LIME_DYE, text("accept"), offer.get().rewardText(), true));
            } else {
                speech = text("errand.none");
            }
        }
        options.add(option("root", Items.ARROW, "back"));
        open(player, adventurer, speech, options);
    }

    // ---- guildmaster ----

    private static void guildRoot(ServerPlayer player, LivingEntity guildmaster) {
        boolean member = QuestManager.quests(player).member();
        List<DialogMenu.Option> options = new ArrayList<>();
        if (member) {
            options.add(option("contracts", Items.WRITABLE_BOOK, "contracts"));
            options.add(option("rumor", Items.MAP, "guild_rumor"));
            options.add(option("status", Items.EXPERIENCE_BOTTLE, "status"));
            options.add(option("tavern", Items.CAKE, "tavern"));
            if (QuestManager.rankData(player).rank() != AdventurerRank.SSS && Config.EXAMS_ENABLED.get()) {
                options.add(option("exam", Items.ENCHANTED_BOOK, "exam"));
            }
        } else {
            options.add(option("join", Items.GOLD_INGOT, "join"));
        }
        options.add(option("guild_info", Items.BOOK, "guild_info"));
        options.add(option("bye", Items.OAK_DOOR, "bye"));
        open(player, guildmaster, text(member ? "guild.welcome_back" : "guild.welcome"), options);
    }

    private static void handleGuildmaster(ServerPlayer player, GuildmasterEntity guildmaster, String action) {
        if (action.equals("join")) {
            QuestManager.join(player);
            guildRoot(player, guildmaster);
        } else if (action.equals("guild_info")) {
            open(player, guildmaster, text("guild_info.speech"),
                    List.of(option("root", Items.ARROW, "back"), option("bye", Items.OAK_DOOR, "bye")));
        } else if (!QuestManager.quests(player).member()) {
            guildRoot(player, guildmaster);
        } else if (action.equals("shop")) {
            player.closeContainer();
            guildmaster.openShop(player);
        } else if (action.equals("rumor")) {
            open(player, guildmaster, ExploreManager.guildRumor(player).text(),
                    List.of(option("root", Items.ARROW, "back"), option("bye", Items.OAK_DOOR, "bye")));
        } else if (action.equals("status")) {
            AdventurerData data = QuestManager.rankData(player);
            open(player, guildmaster, Component.translatable("guild.livingadventurers.status", data.rank().name(),
                            data.xp(), RankSettings.get(data.rank()).xpToNext(), QuestManager.quests(player).completed()),
                    List.of(option("root", Items.ARROW, "back")));
        } else if (action.equals("tavern")) {
            tavernPage(player, guildmaster);
        } else if (action.equals("tavern_up")) {
            Tavern.upgrade(player, guildmaster);
            tavernPage(player, guildmaster);
        } else if (action.equals("exam")) {
            examPage(player, guildmaster);
        } else if (action.equals("exam_go") || action.startsWith("exam_go|")) {
            QuestManager.examAction(player, action.contains("|") ? ResourceLocation.parse(action.substring(action.indexOf('|') + 1))
                    : ResourceLocation.parse("livingadventurers:none"));
            examPage(player, guildmaster);
        } else if (action.equals("exam_drop")) {
            QuestManager.abandonExam(player);
            examPage(player, guildmaster);
        } else if (action.equals("contracts")) {
            contractList(player, guildmaster);
        } else if (action.startsWith(CONTRACT)) {
            contractDetail(player, guildmaster, ResourceLocation.parse(action.substring(CONTRACT.length())));
        } else if (action.startsWith(DO) || action.startsWith(DROP)) {
            boolean drop = action.startsWith(DROP);
            ResourceLocation quest = ResourceLocation.parse(action.substring(action.indexOf('|') + 1));
            QuestManager.boardAction(player, quest, drop);
            contractList(player, guildmaster);
        } else {
            guildRoot(player, guildmaster);
        }
    }

    private static void tavernPage(ServerPlayer player, GuildmasterEntity guildmaster) {
        int level = guildmaster.tavernLevel();
        List<DialogMenu.Option> options = new ArrayList<>();
        Component speech;
        if (level >= Tavern.ROLES.length) {
            speech = text("tavern.max", level);
        } else {
            Magestone stone = Tavern.STONES[level];
            int cost = Tavern.cost(level);
            Component role = Component.translatable("entity.livingadventurers.staff." + Tavern.ROLES[level].id());
            speech = text("tavern.speech", level, Tavern.ROLES.length, stone.count(player), stone.item().getDescription());
            options.add(option("tavern_up", Items.EMERALD, text("tavern.up", cost, stone.item().getDescription()),
                    text("tavern.up.hint", role), stone.count(player) >= cost));
        }
        options.add(option("root", Items.ARROW, "back"));
        open(player, guildmaster, speech, options);
    }

    private static void examPage(ServerPlayer player, GuildmasterEntity guildmaster) {
        AdventurerData data = QuestManager.rankData(player);
        List<DialogMenu.Option> options = new ArrayList<>();
        Component speech;
        int needed = RankSettings.get(data.rank()).xpToNext();
        Optional<PlayerQuests.Active> active = QuestManager.activeExam(player);
        QuestDefinition def = active.map(a -> QuestDefinition.get(a.quest())).orElse(null);
        List<QuestDefinition> exams = QuestDefinition.examsFor(data.rank());
        if (!QuestManager.examReady(player)) {
            speech = text("exam.not_ready", data.xp(), needed);
        } else if (active.isPresent() && def != null) {
            int done = QuestManager.progress(player, active.get(), def);
            boolean ready = done >= def.required(active.get());
            speech = text("exam.active", def.title(), done, def.required(active.get()));
            options.add(option("exam_go", ready ? Items.CHEST : Items.COMPASS, text(ready ? "turn_in" : "hunt"), def.rewardText(),
                    ready || def.type() == QuestDefinition.Type.ELITE));
            options.add(option("exam_drop", Items.BARRIER, "drop"));
        } else {
            QuestManager.Fee fee = QuestManager.examFee(data.rank());
            boolean paid = QuestManager.quests(player).examPaid();
            int owned = fee.stone().count(player);
            Component titles = Component.empty();
            for (int i = 0; i < exams.size(); i++) {
                if (i > 0) ((net.minecraft.network.chat.MutableComponent) titles).append(" / ");
                ((net.minecraft.network.chat.MutableComponent) titles).append(exams.get(i).title());
            }
            speech = paid ? text("exam.paid", data.rank().next().name(), titles)
                    : text("exam.offer", data.rank().next().name(), fee.count(), fee.stone().item().getDescription(), owned, titles);
            boolean can = paid || owned >= fee.count();
            if (exams.isEmpty()) {
                options.add(option("exam_go", Items.ENCHANTED_BOOK, text(paid ? "exam.retry" : "exam.pay", fee.count(), fee.stone().item().getDescription()),
                        text("exam.pay.hint"), can));
            }
            for (QuestDefinition exam : exams) {
                options.add(option("exam_go|" + exam.id(), Items.ENCHANTED_BOOK, exam.title(), exam.rewardText(), can));
            }
        }
        options.add(option("root", Items.ARROW, "back"));
        open(player, guildmaster, speech, options);
    }

    private static void contractList(ServerPlayer player, GuildmasterEntity guildmaster) {
        List<DialogMenu.Option> options = new ArrayList<>();
        for (QuestBoardMenu.Entry entry : QuestManager.boardEntries(player)) {
            QuestDefinition def = QuestDefinition.get(entry.id());
            if (def == null) continue;
            String state = switch (entry.state()) {
                case QuestBoardMenu.AVAILABLE -> "new";
                case QuestBoardMenu.READY -> "ready";
                default -> "active";
            };
            options.add(option(CONTRACT + entry.id(), icon(def.type()), text("short." + state, def.rank().name()),
                    details(entry), true));
        }
        options.add(option("root", Items.ARROW, "back"));
        AdventurerData data = QuestManager.rankData(player);
        open(player, guildmaster, Component.translatable("gui.livingadventurers.header", data.rank().name(),
                data.xp(), RankSettings.get(data.rank()).xpToNext()), options);
    }

    private static void contractDetail(ServerPlayer player, GuildmasterEntity guildmaster, ResourceLocation id) {
        Optional<QuestBoardMenu.Entry> found = QuestManager.boardEntries(player).stream()
                .filter(e -> e.id().equals(id)).findFirst();
        if (found.isEmpty()) {
            contractList(player, guildmaster);
            return;
        }
        QuestBoardMenu.Entry entry = found.get();
        String key = switch (entry.state()) {
            case QuestBoardMenu.AVAILABLE -> "accept";
            case QuestBoardMenu.READY -> "turn_in";
            case QuestBoardMenu.HUNT -> "hunt";
            default -> "in_progress";
        };
        List<DialogMenu.Option> options = new ArrayList<>();
        options.add(option(DO + id, entry.state() == QuestBoardMenu.HUNT ? Items.COMPASS : Items.LIME_DYE,
                text(key), entry.reward(), entry.state() != QuestBoardMenu.IN_PROGRESS));
        if (entry.state() != QuestBoardMenu.AVAILABLE) options.add(option(DROP + id, Items.BARRIER, "drop"));
        options.add(option("contracts", Items.ARROW, "back"));
        open(player, guildmaster, details(entry), options);
    }

    private static Component details(QuestBoardMenu.Entry entry) {
        Component title = entry.state() == QuestBoardMenu.AVAILABLE ? entry.title()
                : entry.title().copy().append(" (" + entry.progress() + "/" + entry.count() + ")");
        return title.copy().append("\n").append(entry.reward());
    }

    private static Item icon(QuestDefinition.Type type) {
        return switch (type) {
            case KILL -> Items.IRON_SWORD;
            case FETCH -> Items.CHEST;
            case ELITE -> Items.WITHER_SKELETON_SKULL;
            case JOURNEY -> Items.FILLED_MAP;
            case CONTRACT -> Items.PAPER;
        };
    }

    private DialogManager() {}
}
