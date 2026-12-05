package dev.livingadventurers.dialog;

import dev.livingadventurers.ModRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** One page of a conversation. Each choice is sent as a button id; the server answers with a new page. */
public class DialogMenu extends AbstractContainerMenu {
    public static final int MAX_OPTIONS = 8;

    /** action is interpreted by the server only. */
    public record Option(String action, ItemStack icon, Component label, Component details, boolean enabled) {}

    public record Page(int entityId, Component speaker, Component speech, List<Option> options) {
        void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
            ComponentSerialization.STREAM_CODEC.encode(buf, speaker);
            ComponentSerialization.STREAM_CODEC.encode(buf, speech);
            buf.writeVarInt(options.size());
            for (Option option : options) {
                buf.writeUtf(option.action());
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, option.icon());
                ComponentSerialization.STREAM_CODEC.encode(buf, option.label());
                ComponentSerialization.STREAM_CODEC.encode(buf, option.details());
                buf.writeBoolean(option.enabled());
            }
        }

        static Page read(RegistryFriendlyByteBuf buf) {
            int entityId = buf.readVarInt();
            Component speaker = ComponentSerialization.STREAM_CODEC.decode(buf);
            Component speech = ComponentSerialization.STREAM_CODEC.decode(buf);
            int size = buf.readVarInt();
            List<Option> options = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                options.add(new Option(buf.readUtf(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                        ComponentSerialization.STREAM_CODEC.decode(buf), ComponentSerialization.STREAM_CODEC.decode(buf),
                        buf.readBoolean()));
            }
            return new Page(entityId, speaker, speech, options);
        }
    }

    private final Page page;

    /** Client constructor. */
    public DialogMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(containerId, Page.read(buf));
    }

    DialogMenu(int containerId, Page page) {
        super(ModRegistry.DIALOG_MENU.get(), containerId);
        this.page = page;
    }

    public Page page() {
        return page;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || id < 0 || id >= page.options().size()) return false;
        Option option = page.options().get(id);
        if (!option.enabled() || !stillValid(player)) return false;
        DialogManager.handle(serverPlayer, player.level().getEntity(page.entityId()), option.action());
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        Entity speaker = player.level().getEntity(page.entityId());
        return speaker != null && speaker.isAlive() && player.distanceToSqr(speaker) <= 64.0D;
    }
}
