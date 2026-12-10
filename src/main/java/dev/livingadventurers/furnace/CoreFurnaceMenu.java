package dev.livingadventurers.furnace;

import dev.livingadventurers.ModRegistry;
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
import net.minecraft.world.item.crafting.RecipeType;

public class CoreFurnaceMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerData data;

    public CoreFurnaceMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
        this(id, inventory, new SimpleContainer(CoreFurnaceBlockEntity.SIZE), new SimpleContainerData(CoreFurnaceBlockEntity.DATA));
    }

    public CoreFurnaceMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(ModRegistry.CORE_FURNACE_MENU.get(), id);
        checkContainerSize(container, CoreFurnaceBlockEntity.SIZE);
        checkContainerDataCount(data, CoreFurnaceBlockEntity.DATA);
        this.container = container;
        this.data = data;
        for (int i = 0; i < CoreFurnaceBlockEntity.INPUTS; i++) addSlot(new Slot(container, i, 35 + i * 24, 20));
        for (int i = 0; i < CoreFurnaceBlockEntity.INPUTS; i++) {
            addSlot(new Slot(container, CoreFurnaceBlockEntity.INPUTS + i, 35 + i * 24, 56) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        addSlot(new Slot(container, CoreFurnaceBlockEntity.FUEL, 8, 38) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getBurnTime(RecipeType.SMELTING) > 0;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 94 + row * 18));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 152));
        addDataSlots(data);
    }

    public int data(int index) {
        return data.get(index);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();
            if (index < CoreFurnaceBlockEntity.SIZE) {
                if (!moveItemStackTo(stack, CoreFurnaceBlockEntity.SIZE, slots.size(), true)) return ItemStack.EMPTY;
            } else if (stack.getBurnTime(RecipeType.SMELTING) > 0) {
                if (!moveItemStackTo(stack, 8, 9, false) && !moveItemStackTo(stack, 0, CoreFurnaceBlockEntity.INPUTS, false)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(stack, 0, CoreFurnaceBlockEntity.INPUTS, false)) {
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
