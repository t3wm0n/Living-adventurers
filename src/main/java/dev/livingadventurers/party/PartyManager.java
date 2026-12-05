package dev.livingadventurers.party;

import dev.livingadventurers.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Manual player parties. Every rule is enforced here; the journal GUI only sends button ids. */
public final class PartyManager {
    private static final long INVITE_TICKS = 6000L;

    private static PartyData data(ServerPlayer player) {
        return PartyData.get(player.server);
    }

    @Nullable
    public static PartyData.Party partyOf(ServerPlayer player) {
        PartyData.Party party = data(player).partyOf(player.getUUID());
        if (party != null) data(player).rename(party, player.getUUID(), player.getGameProfile().getName());
        return party;
    }

    public static boolean isLeader(ServerPlayer player) {
        PartyData.Party party = partyOf(player);
        return party != null && party.leader.equals(player.getUUID());
    }

    /** Salt for the contract board: a party shares one board, every other player has their own. */
    public static int boardSalt(ServerPlayer player) {
        PartyData.Party party = data(player).partyOf(player.getUUID());
        return party != null ? party.id.hashCode() : player.getUUID().hashCode();
    }

    /** Party members other than the player who are close enough to share kill progress. */
    public static List<ServerPlayer> nearbyMembers(ServerPlayer player) {
        List<ServerPlayer> result = new ArrayList<>();
        PartyData.Party party = data(player).partyOf(player.getUUID());
        if (party == null) return result;
        double radius = Config.PARTY_SHARE_RADIUS.get();
        for (UUID id : party.members.keySet()) {
            if (id.equals(player.getUUID())) continue;
            ServerPlayer mate = player.server.getPlayerList().getPlayer(id);
            if (mate != null && mate.level() == player.level() && mate.distanceToSqr(player) <= radius * radius) {
                result.add(mate);
            }
        }
        return result;
    }

    public static void create(ServerPlayer player) {
        if (data(player).partyOf(player.getUUID()) != null) {
            player.sendSystemMessage(Component.translatable("party.livingadventurers.in_party"));
            return;
        }
        data(player).create(player.getUUID(), player.getGameProfile().getName());
        player.sendSystemMessage(Component.translatable("party.livingadventurers.created").withStyle(ChatFormatting.GREEN));
    }

    public static void invite(ServerPlayer leader, @Nullable ServerPlayer target) {
        PartyData data = data(leader);
        PartyData.Party party = data.partyOf(leader.getUUID());
        if (party == null || target == null || target == leader) return;
        if (!party.leader.equals(leader.getUUID())) {
            leader.sendSystemMessage(Component.translatable("party.livingadventurers.not_leader"));
            return;
        }
        if (party.members.size() >= Config.PARTY_MAX.get()) {
            leader.sendSystemMessage(Component.translatable("party.livingadventurers.full"));
            return;
        }
        if (data.partyOf(target.getUUID()) != null) {
            leader.sendSystemMessage(Component.translatable("party.livingadventurers.already"));
            return;
        }
        String leaderName = leader.getGameProfile().getName();
        data.addInvite(target.getUUID(), new PartyData.Invite(party.id, leaderName,
                leader.level().getGameTime() + INVITE_TICKS));
        leader.sendSystemMessage(Component.translatable("party.livingadventurers.invite_sent",
                target.getGameProfile().getName()));
        target.sendSystemMessage(Component.translatable("party.livingadventurers.invite_received", leaderName)
                .withStyle(ChatFormatting.GOLD));
    }

    public static void accept(ServerPlayer player, UUID partyId) {
        PartyData data = data(player);
        PartyData.Invite invite = data.invite(player.getUUID(), player.level().getGameTime());
        if (invite == null || !invite.party().equals(partyId)) {
            player.sendSystemMessage(Component.translatable("party.livingadventurers.expired"));
            return;
        }
        PartyData.Party party = data.party(partyId);
        if (party == null || data.partyOf(player.getUUID()) != null) return;
        if (party.members.size() >= Config.PARTY_MAX.get()) {
            player.sendSystemMessage(Component.translatable("party.livingadventurers.full"));
            return;
        }
        data.join(party, player.getUUID(), player.getGameProfile().getName());
        broadcast(player.server, party, Component.translatable("party.livingadventurers.joined",
                player.getGameProfile().getName()).withStyle(ChatFormatting.GREEN));
    }

    public static void decline(ServerPlayer player, UUID partyId) {
        PartyData data = data(player);
        PartyData.Invite invite = data.invite(player.getUUID(), player.level().getGameTime());
        data.clearInvite(player.getUUID());
        if (invite == null || !invite.party().equals(partyId)) return;
        PartyData.Party party = data.party(partyId);
        if (party == null) return;
        ServerPlayer leader = player.server.getPlayerList().getPlayer(party.leader);
        if (leader != null) {
            leader.sendSystemMessage(Component.translatable("party.livingadventurers.declined",
                    player.getGameProfile().getName()));
        }
    }

    public static void leave(ServerPlayer player) {
        PartyData data = data(player);
        PartyData.Party party = data.partyOf(player.getUUID());
        if (party == null) return;
        String name = player.getGameProfile().getName();
        UUID newLeader = data.remove(party, player.getUUID());
        player.sendSystemMessage(Component.translatable("party.livingadventurers.left", name));
        if (!party.members.isEmpty()) {
            broadcast(player.server, party, Component.translatable("party.livingadventurers.left", name));
            if (newLeader != null) {
                broadcast(player.server, party, Component.translatable("party.livingadventurers.new_leader",
                        party.members.get(newLeader)).withStyle(ChatFormatting.GOLD));
            }
        }
    }

    public static void kick(ServerPlayer leader, UUID target) {
        PartyData data = data(leader);
        PartyData.Party party = data.partyOf(leader.getUUID());
        if (party == null || target.equals(leader.getUUID()) || !party.members.containsKey(target)) return;
        if (!party.leader.equals(leader.getUUID())) {
            leader.sendSystemMessage(Component.translatable("party.livingadventurers.not_leader"));
            return;
        }
        String name = party.members.get(target);
        data.remove(party, target);
        ServerPlayer kicked = leader.server.getPlayerList().getPlayer(target);
        if (kicked != null) kicked.sendSystemMessage(Component.translatable("party.livingadventurers.you_kicked"));
        broadcast(leader.server, party, Component.translatable("party.livingadventurers.kicked", name));
    }

    public static void disband(ServerPlayer leader) {
        PartyData data = data(leader);
        PartyData.Party party = data.partyOf(leader.getUUID());
        if (party == null) return;
        if (!party.leader.equals(leader.getUUID())) {
            leader.sendSystemMessage(Component.translatable("party.livingadventurers.not_leader"));
            return;
        }
        Component message = Component.translatable("party.livingadventurers.disbanded").withStyle(ChatFormatting.GOLD);
        broadcast(leader.server, party, message);
        data.disband(party);
    }

    private static void broadcast(MinecraftServer server, PartyData.Party party, Component message) {
        for (UUID id : party.members.keySet()) {
            ServerPlayer member = server.getPlayerList().getPlayer(id);
            if (member != null) member.sendSystemMessage(message);
        }
    }

    private PartyManager() {}
}
