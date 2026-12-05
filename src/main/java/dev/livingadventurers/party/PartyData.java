package dev.livingadventurers.party;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Player parties, saved with the world. Invitations are short-lived and kept in memory only. */
public class PartyData extends SavedData {
    private static final String NAME = "livingadventurers_parties";

    public static final class Party {
        public final UUID id;
        public UUID leader;
        /** Insertion order is the display order; values are the last known names. */
        public final Map<UUID, String> members = new LinkedHashMap<>();

        Party(UUID id, UUID leader) {
            this.id = id;
            this.leader = leader;
        }
    }

    public record Invite(UUID party, String inviterName, long expires) {}

    private final Map<UUID, Party> parties = new HashMap<>();
    private final Map<UUID, UUID> partyOfPlayer = new HashMap<>();
    private final Map<UUID, Invite> invites = new HashMap<>();

    public static PartyData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(PartyData::new, PartyData::load), NAME);
    }

    public Party partyOf(UUID player) {
        UUID id = partyOfPlayer.get(player);
        return id == null ? null : parties.get(id);
    }

    public Party party(UUID id) {
        return parties.get(id);
    }

    public Party create(UUID leader, String name) {
        Party party = new Party(UUID.randomUUID(), leader);
        party.members.put(leader, name);
        parties.put(party.id, party);
        partyOfPlayer.put(leader, party.id);
        setDirty();
        return party;
    }

    public void join(Party party, UUID player, String name) {
        party.members.put(player, name);
        partyOfPlayer.put(player, party.id);
        invites.remove(player);
        setDirty();
    }

    /** Removes a member; a leaving leader hands over to the next member and an empty party disappears. */
    public UUID remove(Party party, UUID player) {
        party.members.remove(player);
        partyOfPlayer.remove(player);
        UUID newLeader = null;
        if (party.members.isEmpty()) {
            parties.remove(party.id);
        } else if (party.leader.equals(player)) {
            party.leader = party.members.keySet().iterator().next();
            newLeader = party.leader;
        }
        setDirty();
        return newLeader;
    }

    public void disband(Party party) {
        for (UUID member : new ArrayList<>(party.members.keySet())) partyOfPlayer.remove(member);
        parties.remove(party.id);
        invites.values().removeIf(invite -> invite.party().equals(party.id));
        setDirty();
    }

    public void rename(Party party, UUID player, String name) {
        if (name.equals(party.members.get(player))) return;
        party.members.put(player, name);
        setDirty();
    }

    public void addInvite(UUID target, Invite invite) {
        invites.put(target, invite);
    }

    public Invite invite(UUID target, long now) {
        Invite invite = invites.get(target);
        if (invite != null && (invite.expires() < now || !parties.containsKey(invite.party()))) {
            invites.remove(target);
            return null;
        }
        return invite;
    }

    public void clearInvite(UUID target) {
        invites.remove(target);
    }

    private static PartyData load(CompoundTag tag, HolderLookup.Provider registries) {
        PartyData data = new PartyData();
        ListTag list = tag.getList("Parties", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            Party party = new Party(entry.getUUID("Id"), entry.getUUID("Leader"));
            ListTag members = entry.getList("Members", Tag.TAG_COMPOUND);
            for (int j = 0; j < members.size(); j++) {
                CompoundTag member = members.getCompound(j);
                party.members.put(member.getUUID("Id"), member.getString("Name"));
                data.partyOfPlayer.put(member.getUUID("Id"), party.id);
            }
            if (party.members.isEmpty()) continue;
            if (!party.members.containsKey(party.leader)) party.leader = party.members.keySet().iterator().next();
            data.parties.put(party.id, party);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Party party : parties.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", party.id);
            entry.putUUID("Leader", party.leader);
            ListTag members = new ListTag();
            party.members.forEach((id, name) -> {
                CompoundTag member = new CompoundTag();
                member.putUUID("Id", id);
                member.putString("Name", name);
                members.add(member);
            });
            entry.put("Members", members);
            list.add(entry);
        }
        tag.put("Parties", list);
        return tag;
    }

    public List<Party> all() {
        return new ArrayList<>(parties.values());
    }
}
