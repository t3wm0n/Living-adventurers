package dev.livingadventurers.furnace;

import dev.livingadventurers.ModRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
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

import javax.annotation.Nullable;

/**
 * Supports two layouts when the Furnace Crucible is installed, switchable via button 0 in the GUI:
 * - Standard Smelting mode: 4 parallel input slots (0..3) above 4 output slots (4..7) + fuel (8).
 * - Alloy Crucible mode: 2x2 alloy input grid (0..3) feeding a single central output slot (4) + fuel (8).
 */
public class CoreFurnaceMenu extends AbstractContainerMenu {
    public static final int BTN_TOGGLE_MODE = 0;
    public static final int BTN_CYCLE_VOLUME = 99;

    private final Container container;
    private final ContainerData data;
    private final boolean hasCrucible;
    private final boolean crucibleMode;
    private final int machineSlots;
    @Nullable
    private final CoreFurnaceBlockEntity owner;

    public CoreFurnaceMenu(int id, Inventory inventory, @Nullable FriendlyByteBuf buf) {
        this(id, inventory, new SimpleContainer(CoreFurnaceBlockEntity.SIZE),
                new SimpleContainerData(CoreFurnaceBlockEntity.DATA),
                buf != null && buf.isReadable() && buf.readBoolean(),
                buf != null && buf.isReadable() && buf.readBoolean(),
                null);
    }

    public CoreFurnaceMenu(int id, Inventory inventory, Container container, ContainerData data,
                           boolean hasCrucible, boolean crucibleMode, @Nullable CoreFurnaceBlockEntity owner) {
        super(ModRegistry.CORE_FURNACE_MENU.get(), id);
        checkContainerSize(container, CoreFurnaceBlockEntity.SIZE);
        checkContainerDataCount(data, CoreFurnaceBlockEntity.DATA);
        this.container = container;
        this.data = data;
        this.hasCrucible = hasCrucible;
        this.crucibleMode = hasCrucible && crucibleMode;
        this.owner = owner;

        if (this.crucibleMode) {
            addSlot(new Slot(container, 0, 40, 24));
            addSlot(new Slot(container, 1, 58, 24));
            addSlot(new Slot(container, 2, 40, 42));
            addSlot(new Slot(container, 3, 58, 42));
            addSlot(new Slot(container, CoreFurnaceBlockEntity.INPUTS, 114, 33) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
            addSlot(new Slot(container, CoreFurnaceBlockEntity.FUEL, 10, 33) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getBurnTime(RecipeType.SMELTING) > 0;
                }
            });
            this.machineSlots = 6;
        } else {
            for (int i = 0; i < CoreFurnaceBlockEntity.INPUTS; i++) {
                addSlot(new Slot(container, i, 35 + i * 24, 22));
            }
            for (int i = 0; i < CoreFurnaceBlockEntity.INPUTS; i++) {
                addSlot(new Slot(container, CoreFurnaceBlockEntity.INPUTS + i, 35 + i * 24, 58) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
            addSlot(new Slot(container, CoreFurnaceBlockEntity.FUEL, 8, 40) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getBurnTime(RecipeType.SMELTING) > 0;
                }
            });
            this.machineSlots = CoreFurnaceBlockEntity.SIZE;
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 94 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 152));
        }
        addDataSlots(data);
    }

    public boolean hasCrucible() {
        return hasCrucible;
    }

    public boolean isCrucibleMode() {
        return crucibleMode;
    }

    public int data(int index) {
        return data.get(index);
    }

    public int soundVolumePct() { return Math.max(0, Math.min(4, data.get(18))) * 25; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BTN_TOGGLE_MODE && hasCrucible && owner != null && player instanceof ServerPlayer sp) {
            owner.toggleAlloyMode(sp);
            return true;
        }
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
            int fuelSlotIndex = crucibleMode ? 5 : 8;
            if (index < machineSlots) {
                if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) return ItemStack.EMPTY;
            } else if (stack.getBurnTime(RecipeType.SMELTING) > 0) {
                if (!moveItemStackTo(stack, fuelSlotIndex, fuelSlotIndex + 1, false)
                        && !moveItemStackTo(stack, 0, CoreFurnaceBlockEntity.INPUTS, false)) return ItemStack.EMPTY;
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
