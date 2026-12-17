package dev.livingadventurers.industry.teleport;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Slotless configuration menu for naming a Teleport Anchor and viewing its RF buffer. */
public class TeleportAnchorMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final String name;
    private final int storedRf;

    public TeleportAnchorMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, buf.readBlockPos(), buf.readUtf(), buf.readInt());
    }

    public TeleportAnchorMenu(int id, BlockPos pos, String name, int storedRf) {
        super(IndustryRegistry.TELEPORT_ANCHOR_MENU.get(), id);
        this.pos = pos;
        this.name = name;
        this.storedRf = storedRf;
    }

    public BlockPos pos() { return pos; }
    public String anchorName() { return name; }
    public int storedRf() { return storedRf; }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player player) { return player.distanceToSqr(pos.getCenter()) <= 64.0; }
}
