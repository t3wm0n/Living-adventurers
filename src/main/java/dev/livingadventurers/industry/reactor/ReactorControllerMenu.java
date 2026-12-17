package dev.livingadventurers.industry.reactor;

import dev.livingadventurers.ModRegistry;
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

import javax.annotation.Nullable;

public class ReactorControllerMenu extends AbstractContainerMenu {
    public static final int BTN_TOGGLE_POWER = 0;
    public static final int BTN_TOGGLE_FUSE = 1;
    public static final int BTN_CYCLE_VOLUME = 99;

    private final Container container;
    private final ContainerData data;
    @Nullable
    private final ReactorControllerBlockEntity owner;

    public ReactorControllerMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, new SimpleContainer(1), new SimpleContainerData(ReactorControllerBlockEntity.DATA_COUNT), null);
    }

    public ReactorControllerMenu(int id, Inventory inv, Container container, ContainerData data,
                                 @Nullable ReactorControllerBlockEntity owner) {
        super(IndustryRegistry.REACTOR_CONTROLLER_MENU.get(), id);
        checkContainerSize(container, 1);
        checkContainerDataCount(data, ReactorControllerBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        this.owner = owner;

        // Reserve Singularity Core autoload slot
        addSlot(new Slot(container, 0, 150, 22) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.is(ModRegistry.SINGULARITY_CORE.get()); }
        });

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 108 + r * 18));
        }
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 166));
        addDataSlots(data);
    }

    public int storedEnergy() { return EnergyUtil.combine32(data.get(0), data.get(1)); }
    public int maxEnergy() { return Math.max(1, EnergyUtil.combine32(data.get(2), data.get(3))); }
    public int rfPerTick() { return EnergyUtil.combine32(data.get(4), data.get(5)); }
    public int temperature() { return data.get(6); }
    public int instabilityPermille() { return data.get(7); }
    public int heatTick() { return data.get(8); }
    public int coolingPower() { return data.get(9); }
    public int activeCores() { return data.get(10); }
    public int totalStabilizers() { return data.get(11); }
    public int balancedCores() { return data.get(12); }
    public int graphiteReductionPct() { return data.get(13); }
    public boolean running() { return (data.get(14) & 1) != 0; }
    public boolean safetyFuse() { return (data.get(14) & 2) != 0; }
    public int unbalancedCores() { return data.get(15); }
    public int soundVolumePct() { return Math.max(0, Math.min(4, data.get(16))) * 25; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (owner == null) return false;
        if (id == BTN_TOGGLE_POWER) {
            owner.toggleRunning();
            return true;
        }
        if (id == BTN_TOGGLE_FUSE) {
            owner.toggleSafetyFuse();
            return true;
        }
        if (id == BTN_CYCLE_VOLUME) {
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
            } else if (stack.is(ModRegistry.SINGULARITY_CORE.get())) {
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
