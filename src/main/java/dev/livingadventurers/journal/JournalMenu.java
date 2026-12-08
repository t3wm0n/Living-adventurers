package dev.livingadventurers.journal;

import dev.livingadventurers.ModRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Slotless menu holding a snapshot of the player's progress. Actions reopen it with a fresh snapshot. */
public class JournalMenu extends AbstractContainerMenu {
    public static final int CREATE = 0;
    public static final int LEAVE = 1;
    public static final int DISBAND = 2;
    public static final int ABANDON = 100;
    public static final int INVITE = 200;
    public static final int ACCEPT = 300;
    public static final int DECLINE = 400;
    public static final int KICK = 500;
    public static final int MAX_ROWS = 8;

    public static final int AVAILABLE = 0;
    public static final int IN_PROGRESS = 1;
    public static final int READY = 2;
    public static final int HUNT = 3;

    public record Mission(ResourceLocation quest, Component title, Component reward, Component detail, int state, int progress,
                          int count, boolean errand) {}

    public record Member(UUID id, String name, boolean online, boolean leader, Component rank) {}

    public record Candidate(UUID id, String name, Component rank) {}

    public record Invite(UUID party, String from) {}

    public record State(boolean member, Component rank, int xp, int xpToNext, int completed, int[] stones,
                        List<Mission> missions, boolean inParty, boolean leader, int maxParty,
                        List<Member> members, List<Candidate> candidates, List<Invite> invites, List<Component> rumors,
                        int prestige) {
        public void write(RegistryFriendlyByteBuf buf) {
            buf.writeBoolean(member);
            ComponentSerialization.STREAM_CODEC.encode(buf, rank);
            buf.writeVarInt(xp);
            buf.writeVarInt(xpToNext);
            buf.writeVarInt(completed);
            for (int i = 0; i < 4; i++) buf.writeVarInt(stones[i]);
            buf.writeVarInt(missions.size());
            for (Mission m : missions) {
                buf.writeResourceLocation(m.quest());
                ComponentSerialization.STREAM_CODEC.encode(buf, m.title());
                ComponentSerialization.STREAM_CODEC.encode(buf, m.reward());
                ComponentSerialization.STREAM_CODEC.encode(buf, m.detail());
                buf.writeVarInt(m.state());
                buf.writeVarInt(m.progress());
                buf.writeVarInt(m.count());
                buf.writeBoolean(m.errand());
            }
            buf.writeBoolean(inParty);
            buf.writeBoolean(leader);
            buf.writeVarInt(maxParty);
            buf.writeVarInt(members.size());
            for (Member m : members) {
                buf.writeUUID(m.id());
                buf.writeUtf(m.name());
                buf.writeBoolean(m.online());
                buf.writeBoolean(m.leader());
                ComponentSerialization.STREAM_CODEC.encode(buf, m.rank());
            }
            buf.writeVarInt(candidates.size());
            for (Candidate c : candidates) {
                buf.writeUUID(c.id());
                buf.writeUtf(c.name());
                ComponentSerialization.STREAM_CODEC.encode(buf, c.rank());
            }
            buf.writeVarInt(invites.size());
            for (Invite i : invites) {
                buf.writeUUID(i.party());
                buf.writeUtf(i.from());
            }
            buf.writeVarInt(rumors.size());
            for (Component r : rumors) ComponentSerialization.STREAM_CODEC.encode(buf, r);
            buf.writeVarInt(prestige);
        }

        static State read(RegistryFriendlyByteBuf buf) {
            boolean member = buf.readBoolean();
            Component rank = ComponentSerialization.STREAM_CODEC.decode(buf);
            int xp = buf.readVarInt();
            int xpToNext = buf.readVarInt();
            int completed = buf.readVarInt();
            int[] stones = new int[4];
            for (int i = 0; i < 4; i++) stones[i] = buf.readVarInt();
            int missionCount = buf.readVarInt();
            List<Mission> missions = new ArrayList<>();
            for (int i = 0; i < missionCount; i++) {
                missions.add(new Mission(buf.readResourceLocation(), ComponentSerialization.STREAM_CODEC.decode(buf),
                        ComponentSerialization.STREAM_CODEC.decode(buf), ComponentSerialization.STREAM_CODEC.decode(buf),
                        buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));
            }
            boolean inParty = buf.readBoolean();
            boolean leader = buf.readBoolean();
            int maxParty = buf.readVarInt();
            int memberCount = buf.readVarInt();
            List<Member> members = new ArrayList<>();
            for (int i = 0; i < memberCount; i++) {
                members.add(new Member(buf.readUUID(), buf.readUtf(), buf.readBoolean(), buf.readBoolean(),
                        ComponentSerialization.STREAM_CODEC.decode(buf)));
            }
            int candidateCount = buf.readVarInt();
            List<Candidate> candidates = new ArrayList<>();
            for (int i = 0; i < candidateCount; i++) {
                candidates.add(new Candidate(buf.readUUID(), buf.readUtf(), ComponentSerialization.STREAM_CODEC.decode(buf)));
            }
            int inviteCount = buf.readVarInt();
            List<Invite> invites = new ArrayList<>();
            for (int i = 0; i < inviteCount; i++) invites.add(new Invite(buf.readUUID(), buf.readUtf()));
            int rumorCount = buf.readVarInt();
            List<Component> rumors = new ArrayList<>();
            for (int i = 0; i < rumorCount; i++) rumors.add(ComponentSerialization.STREAM_CODEC.decode(buf));
            return new State(member, rank, xp, xpToNext, completed, stones, missions, inParty, leader, maxParty,
                    members, candidates, invites, rumors, buf.readVarInt());
        }
    }

    private final State state;

    /** Client constructor. */
    public JournalMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(containerId, State.read(buf));
    }

    JournalMenu(int containerId, State state) {
        super(ModRegistry.JOURNAL_MENU.get(), containerId);
        this.state = state;
    }

    public State state() {
        return state;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || id < 0 || !stillValid(player)) return false;
        JournalManager.click(serverPlayer, state, id);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(ModRegistry.JOURNAL.get())) return true;
        }
        return false;
    }
}
