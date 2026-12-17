package dev.livingadventurers.industry.energy;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.Direction;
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
import net.neoforged.neoforge.capabilities.Capabilities;

import javax.annotation.Nullable;

/** Unified menu for Solar Panel, Storm Generator, Thermal Turbine, and Energy Cells (optional item charging slot). */
public class EnergyMachineMenu extends AbstractContainerMenu {
    public static final int BTN_CYCLE_VOLUME = 99;
    @Nullable
    private final Container chargeContainer;
    private final ContainerData data;
    private final boolean hasChargeSlot;
    @Nullable private final EnergyMachineBlockEntity owner;

    public EnergyMachineMenu(int id, Inventory inventory, @Nullable FriendlyByteBuf buf) {
        this(id, inventory,
                (buf != null && buf.isReadable() && buf.readBoolean()) ? new SimpleContainer(1) : null,
                new SimpleContainerData(EnergyMachineBlockEntity.DATA_COUNT),
                false, null);
    }

    public EnergyMachineMenu(int id, Inventory inventory, @Nullable Container chargeContainer, ContainerData data, boolean forceCharge, @Nullable EnergyMachineBlockEntity owner) {
        super(IndustryRegistry.ENERGY_MACHINE_MENU.get(), id);
        checkContainerDataCount(data, EnergyMachineBlockEntity.DATA_COUNT);
        this.chargeContainer = chargeContainer;
        this.data = data;
        this.hasChargeSlot = forceCharge || chargeContainer != null;
        this.owner = owner;

        if (this.chargeContainer != null) {
            addSlot(new Slot(this.chargeContainer, 0, 144, 48) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getCapability(Capabilities.EnergyStorage.ITEM) != null;
                }
            });
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
    }

    public boolean hasChargeSlot() {
        return hasChargeSlot;
    }

    public int storedEnergy() {
        return EnergyUtil.combine32(data.get(0), data.get(1));
    }

    public int maxEnergy() {
        return Math.max(1, EnergyUtil.combine32(data.get(2), data.get(3)));
    }

    public int rate() {
        return EnergyUtil.combine32(data.get(4), data.get(5));
    }

    public int status() {
        return data.get(6);
    }

    public int extraInfo() {
        return data.get(7);
    }

    public int soundVolumePct() { return Math.max(0, Math.min(4, data.get(9))) * 25; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BTN_CYCLE_VOLUME && owner != null) { owner.cycleSoundVolume(); return true; }
        return false;
    }

    public int sideModeOrdinal(Direction dir) {
        return (data.get(8) >>> (dir.ordinal() * 2)) & 0x3;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (!hasChargeSlot) return ItemStack.EMPTY;
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();
            if (index == 0) {
                if (!moveItemStackTo(stack, 1, slots.size(), true)) return ItemStack.EMPTY;
            } else if (stack.getCapability(Capabilities.EnergyStorage.ITEM) != null) {
                if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
            } else {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
            if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
            slot.onTake(player, stack);
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return chargeContainer == null || chargeContainer.stillValid(player);
    }
}
