package dev.livingadventurers.guild;

import dev.livingadventurers.ModRegistry;
import net.minecraft.core.BlockPos;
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

/** Slotless menu. The server sends a snapshot on open and reopens it after each action. */
public class QuestBoardMenu extends AbstractContainerMenu {
    public static final int AVAILABLE = 0;
    public static final int IN_PROGRESS = 1;
    public static final int READY = 2;
    public static final int HUNT = 3;

    public record Entry(ResourceLocation id, int state, int progress, int count, Component title, Component reward) {}

    public record BoardState(BlockPos pos, Component header, List<Entry> entries) {
        public void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            ComponentSerialization.STREAM_CODEC.encode(buf, header);
            buf.writeVarInt(entries.size());
            for (Entry e : entries) {
                buf.writeResourceLocation(e.id());
                buf.writeVarInt(e.state());
                buf.writeVarInt(e.progress());
                buf.writeVarInt(e.count());
                ComponentSerialization.STREAM_CODEC.encode(buf, e.title());
                ComponentSerialization.STREAM_CODEC.encode(buf, e.reward());
            }
        }

        static BoardState read(RegistryFriendlyByteBuf buf) {
            BlockPos pos = buf.readBlockPos();
            Component header = ComponentSerialization.STREAM_CODEC.decode(buf);
            int size = buf.readVarInt();
            List<Entry> entries = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                entries.add(new Entry(buf.readResourceLocation(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                        ComponentSerialization.STREAM_CODEC.decode(buf), ComponentSerialization.STREAM_CODEC.decode(buf)));
            }
            return new BoardState(pos, header, entries);
        }
    }

    private final BoardState state;

    /** Client constructor. */
    public QuestBoardMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(containerId, BoardState.read(buf));
    }

    QuestBoardMenu(int containerId, BoardState state) {
        super(ModRegistry.QUEST_BOARD_MENU.get(), containerId);
        this.state = state;
    }

    public BoardState state() {
        return state;
    }

    /** Button id is row * 2, plus 1 for abandon. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        int row = id / 2;
        if (!(player instanceof ServerPlayer serverPlayer) || id < 0 || row >= state.entries().size()) return false;
        QuestManager.boardAction(serverPlayer, state.entries().get(row).id(), id % 2 == 1);
        QuestManager.openBoard(serverPlayer, state.pos());
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(state.pos()).is(ModRegistry.QUEST_BOARD.get())
                && player.distanceToSqr(state.pos().getCenter()) <= 64.0D;
    }
}
