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

public class AbyssalGeneratorMenu extends AbstractContainerMenu {
    public static final int BTN_CYCLE_VOLUME = 99;
    private final Container container;
    private final ContainerData data;
    @javax.annotation.Nullable private final AbyssalGeneratorBlockEntity owner;

    public AbyssalGeneratorMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, new SimpleContainer(1), new SimpleContainerData(AbyssalGeneratorBlockEntity.MENU_DATA_COUNT), null);
    }

    public AbyssalGeneratorMenu(int id, Inventory inv, Container container, ContainerData data, @javax.annotation.Nullable AbyssalGeneratorBlockEntity owner) {
        super(IndustryRegistry.ABYSSAL_GENERATOR_MENU.get(), id);
        checkContainerSize(container, 1);
        checkContainerDataCount(data, AbyssalGeneratorBlockEntity.MENU_DATA_COUNT);
        this.container = container;
        this.data = data;
        this.owner = owner;

        addSlot(new Slot(container, 0, 56, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return AbyssalGeneratorBlockEntity.fuelFor(stack) != null;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, 8 + col * 18, 142));
        }
        addDataSlots(data);
    }

    public int storedEnergy() {
        return EnergyUtil.combine32(data.get(0), data.get(1));
    }

    public int maxEnergy() {
        return Math.max(1, EnergyUtil.combine32(data.get(2), data.get(3)));
    }

    public int rate() {
        return data.get(4);
    }

    public int soundVolumePct() { return Math.max(0, Math.min(4, data.get(8))) * 25; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BTN_CYCLE_VOLUME && owner != null) { owner.cycleSoundVolume(); return true; }
        return false;
    }

    public int burnProgressPermille() {
        return data.get(5);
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
            } else if (AbyssalGeneratorBlockEntity.fuelFor(stack) != null) {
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
        return container.stillValid(player);
    }
}
