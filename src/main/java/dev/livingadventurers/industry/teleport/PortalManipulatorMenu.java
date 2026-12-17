package dev.livingadventurers.industry.teleport;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Slotless menu carrying a live snapshot of all registered Teleport Anchors & jump RF costs. */
public class PortalManipulatorMenu extends AbstractContainerMenu {
    public record Target(BlockPos pos, ResourceLocation dim, String name, int costRf) {}

    private final int manipulatorRf;
    private final List<Target> targets;

    public PortalManipulatorMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, buf.readInt(), readTargets(buf));
    }

    public PortalManipulatorMenu(int id, int manipulatorRf, List<Target> targets) {
        super(IndustryRegistry.PORTAL_MANIPULATOR_MENU.get(), id);
        this.manipulatorRf = manipulatorRf;
        this.targets = targets;
    }

    public static void write(FriendlyByteBuf buf, int rf, List<Target> targets) {
        buf.writeInt(rf);
        buf.writeVarInt(targets.size());
        for (Target t : targets) {
            buf.writeBlockPos(t.pos());
            buf.writeResourceLocation(t.dim());
            buf.writeUtf(t.name());
            buf.writeVarInt(t.costRf());
        }
    }

    private static List<Target> readTargets(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<Target> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(new Target(buf.readBlockPos(), buf.readResourceLocation(), buf.readUtf(), buf.readVarInt()));
        }
        return list;
    }

    public int manipulatorRf() { return manipulatorRf; }
    public List<Target> targets() { return targets; }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player player) { return true; }
}
