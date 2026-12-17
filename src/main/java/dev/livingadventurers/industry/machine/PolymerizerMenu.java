package dev.livingadventurers.industry.machine;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class PolymerizerMenu extends AbstractContainerMenu {
    public static final int BTN_CYCLE_VOLUME = 99;
    private final Container container;
    private final ContainerData data;
    @javax.annotation.Nullable private final PolymerizerBlockEntity owner;

    public PolymerizerMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, new SimpleContainer(PolymerizerBlockEntity.SIZE),
                new SimpleContainerData(PolymerizerBlockEntity.DATA_COUNT), null);
    }

    public PolymerizerMenu(int id, Inventory inv, Container container, ContainerData data, @javax.annotation.Nullable PolymerizerBlockEntity owner) {
        super(IndustryRegistry.POLYMERIZER_MENU.get(), id);
        checkContainerSize(container, PolymerizerBlockEntity.SIZE);
        checkContainerDataCount(data, PolymerizerBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        this.owner = owner;

        addSlot(new Slot(container, 0, 40, 34));
        addSlot(new Slot(container, 1, 60, 34));
        addSlot(new Slot(container, 2, 124, 34) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
        }
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 142));
        addDataSlots(data);
    }

    public int storedEnergy() { return EnergyUtil.combine32(data.get(0), data.get(1)); }
    public int maxEnergy() { return Math.max(1, EnergyUtil.combine32(data.get(2), data.get(3))); }
    public int progressPermille() { return data.get(4); }
    public int rfPerTick() { return data.get(5); }
    public int soundVolumePct() { return Math.max(0, Math.min(4, data.get(8))) * 25; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BTN_CYCLE_VOLUME && owner != null) { owner.cycleSoundVolume(); return true; }
        return false;
    }

    public AddonStats addons() { return AddonStats.unpack(data.get(6)); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();
            if (index < PolymerizerBlockEntity.SIZE) {
                if (!moveItemStackTo(stack, PolymerizerBlockEntity.SIZE, slots.size(), true)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(stack, 0, 2, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
            if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
            slot.onTake(player, stack);
        }
        return copy;
    }

    @Override public boolean stillValid(Player player) { return container.stillValid(player); }
}
