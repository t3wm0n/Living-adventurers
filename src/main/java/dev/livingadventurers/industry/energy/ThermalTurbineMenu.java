package dev.livingadventurers.industry.energy;

import dev.livingadventurers.industry.IndustryRegistry;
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

import javax.annotation.Nullable;

public class ThermalTurbineMenu extends AbstractContainerMenu {
    public static final int BTN_CYCLE_VOLUME = 99;

    private final Container container;
    private final ContainerData data;
    @Nullable
    private final ThermalTurbineBlockEntity owner;

    public ThermalTurbineMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, new SimpleContainer(1), new SimpleContainerData(ThermalTurbineBlockEntity.TURBINE_DATA_COUNT), null);
    }

    public ThermalTurbineMenu(int id, Inventory inv, Container container, ContainerData data, @Nullable ThermalTurbineBlockEntity owner) {
        super(IndustryRegistry.THERMAL_TURBINE_MENU.get(), id);
        checkContainerSize(container, 1);
        checkContainerDataCount(data, ThermalTurbineBlockEntity.TURBINE_DATA_COUNT);
        this.container = container;
        this.data = data;
        this.owner = owner;

        addSlot(new Slot(container, 0, 144, 34) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof TurbineRotorItem; }
            @Override public int getMaxStackSize() { return 1; }
        });

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
        }
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 142));
        addDataSlots(data);
    }

    public int storedEnergy() { return EnergyUtil.combine32(data.get(0), data.get(1)); }
    public int maxEnergy() { return Math.max(1, EnergyUtil.combine32(data.get(2), data.get(3))); }
    public int rate() { return EnergyUtil.combine32(data.get(4), data.get(5)); }
    public int heatSourceId() { return data.get(6); }
    public int heatTempC() { return data.get(7); }
    public int rotorTierPlusOne() { return data.get(8); }
    public int rotorPct() { return data.get(9); }
    public boolean steamBoost() { return data.get(10) == 1; }
    public int soundVolumePct() { return Math.max(0, Math.min(4, data.get(11))) * 25; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BTN_CYCLE_VOLUME && owner != null) {
            owner.cycleSoundVolume();
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();
            if (index == 0) {
                if (!moveItemStackTo(stack, 1, slots.size(), true)) return ItemStack.EMPTY;
            } else if (stack.getItem() instanceof TurbineRotorItem) {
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

    @Override public boolean stillValid(Player player) { return container.stillValid(player); }
}
