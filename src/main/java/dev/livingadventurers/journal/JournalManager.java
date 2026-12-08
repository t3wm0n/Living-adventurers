package dev.livingadventurers.journal;

import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.core.AdventurerData;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.core.RankSettings;
import dev.livingadventurers.explore.ExploreManager;
import dev.livingadventurers.guild.JourneyManager;
import dev.livingadventurers.guild.PlayerQuests;
import dev.livingadventurers.guild.QuestDefinition;
import dev.livingadventurers.guild.QuestManager;
import dev.livingadventurers.item.Magestone;
import dev.livingadventurers.party.PartyData;
import dev.livingadventurers.party.PartyManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Builds journal snapshots and applies the actions the journal GUI can ask for. */
public final class JournalManager {
    public static void open(ServerPlayer player) {
        JournalMenu.State state = snapshot(player);
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new JournalMenu(id, state),
                Component.translatable("container.livingadventurers.journal")), state::write);
    }

    public static boolean hasJournal(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(ModRegistry.JOURNAL.get())) return true;
        }
        return false;
    }

    private static Component rankName(AdventurerRank rank) {
        return Component.literal(rank.name()).withStyle(rank.color());
    }

    static JournalMenu.State snapshot(ServerPlayer player) {
        PlayerQuests quests = QuestManager.quests(player);
        AdventurerData data = QuestManager.rankData(player);
        int[] stones = new int[4];
        for (Magestone stone : Magestone.values()) stones[stone.ordinal()] = stone.count(player);

        List<JournalMenu.Mission> missions = new ArrayList<>();
        for (PlayerQuests.Active active : quests.active()) {
            QuestDefinition def = QuestDefinition.get(active.quest());
            if (def == null) continue;
            int progress = QuestManager.progress(player, active, def);
            int state = progress >= def.required(active) ? JournalMenu.READY
                    : def.type() == QuestDefinition.Type.ELITE ? JournalMenu.HUNT : JournalMenu.IN_PROGRESS;
            missions.add(new JournalMenu.Mission(active.quest(), def.title(), def.rewardText(active.seed()), JourneyManager.detail(player, active, def), state, progress,
                    def.required(active), active.giver().isPresent()));
        }

        PartyData.Party party = PartyManager.partyOf(player);
        List<JournalMenu.Member> members = new ArrayList<>();
        List<JournalMenu.Candidate> candidates = new ArrayList<>();
        List<JournalMenu.Invite> invites = new ArrayList<>();
        PartyData partyData = PartyData.get(player.server);
        if (party != null) {
            for (var entry : party.members.entrySet()) {
                ServerPlayer online = player.server.getPlayerList().getPlayer(entry.getKey());
                Component rank = online != null ? rankName(QuestManager.rankData(online).rank()) : Component.empty();
                members.add(new JournalMenu.Member(entry.getKey(), entry.getValue(), online != null,
                        entry.getKey().equals(party.leader), rank));
            }
            if (party.leader.equals(player.getUUID())) {
                player.server.getPlayerList().getPlayers().stream()
                        .filter(p -> p != player && partyData.partyOf(p.getUUID()) == null)
                        .sorted(Comparator.comparingDouble(p -> p.level() == player.level() ? p.distanceToSqr(player) : Double.MAX_VALUE))
                        .limit(JournalMenu.MAX_ROWS)
                        .forEach(p -> candidates.add(new JournalMenu.Candidate(p.getUUID(), p.getGameProfile().getName(),
                                rankName(QuestManager.rankData(p).rank()))));
            }
        } else {
            PartyData.Invite invite = partyData.invite(player.getUUID(), player.level().getGameTime());
            if (invite != null) invites.add(new JournalMenu.Invite(invite.party(), invite.inviterName()));
        }

        int needed = data.rank() == AdventurerRank.SSS ? dev.livingadventurers.core.AdventurerData.prestigeCost(data.prestige()) : RankSettings.get(data.rank()).xpToNext();
        return new JournalMenu.State(quests.member(), rankName(data.rank()), data.xp(), needed, quests.completed(), stones,
                missions, party != null, party != null && party.leader.equals(player.getUUID()),
                dev.livingadventurers.Config.PARTY_MAX.get(), members, candidates, invites, ExploreManager.lines(player), data.prestige());
    }

    /** The menu's snapshot decides which player or quest an index means; the client only sends the index. */
    static void click(ServerPlayer player, JournalMenu.State state, int id) {
        if (id == JournalMenu.CREATE) {
            PartyManager.create(player);
        } else if (id == JournalMenu.LEAVE) {
            PartyManager.leave(player);
        } else if (id == JournalMenu.DISBAND) {
            PartyManager.disband(player);
        } else if (id >= JournalMenu.KICK && id < JournalMenu.KICK + 100) {
            int index = id - JournalMenu.KICK;
            if (index < state.members().size()) PartyManager.kick(player, state.members().get(index).id());
        } else if (id >= JournalMenu.DECLINE && id < JournalMenu.DECLINE + 100) {
            int index = id - JournalMenu.DECLINE;
            if (index < state.invites().size()) PartyManager.decline(player, state.invites().get(index).party());
        } else if (id >= JournalMenu.ACCEPT && id < JournalMenu.ACCEPT + 100) {
            int index = id - JournalMenu.ACCEPT;
            if (index < state.invites().size()) PartyManager.accept(player, state.invites().get(index).party());
        } else if (id >= JournalMenu.INVITE && id < JournalMenu.INVITE + 100) {
            int index = id - JournalMenu.INVITE;
            if (index < state.candidates().size()) {
                UUID target = state.candidates().get(index).id();
                PartyManager.invite(player, player.server.getPlayerList().getPlayer(target));
            }
        } else if (id >= JournalMenu.ABANDON && id < JournalMenu.ABANDON + 100) {
            int index = id - JournalMenu.ABANDON;
            if (index < state.missions().size()) QuestManager.abandonQuest(player, state.missions().get(index).quest());
        }
        open(player);
    }

    private JournalManager() {}
}
