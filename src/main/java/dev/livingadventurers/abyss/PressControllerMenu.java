package dev.livingadventurers.abyss;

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

/** Wide 212x186 Vacuum Press Menu: read-only Flux/Pedestal/Preview slots + Real Output Slot + Volume & Start buttons. */
public class PressControllerMenu extends AbstractContainerMenu {
    public static final int BTN_START = 0;
    public static final int BTN_CYCLE_VOLUME = 99;

    private final Container outputContainer;
    private final Container displayContainer;
    private final ContainerData data;
    @Nullable
    private final PressControllerBlockEntity owner;

    public PressControllerMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, new SimpleContainer(1), new SimpleContainer(6),
                new SimpleContainerData(PressControllerBlockEntity.MENU_DATA_COUNT), null);
    }

    public PressControllerMenu(int id, Inventory inv, Container outputContainer, Container displayContainer,
                               ContainerData data, @Nullable PressControllerBlockEntity owner) {
        super(AbyssRegistry.PRESS_CONTROLLER_MENU.get(), id);
        checkContainerSize(outputContainer, 1);
        checkContainerSize(displayContainer, 6);
        checkContainerDataCount(data, PressControllerBlockEntity.MENU_DATA_COUNT);
        this.outputContainer = outputContainer;
        this.displayContainer = displayContainer;
        this.data = data;
        this.owner = owner;

        // Slots 0..3: 4 Abyssal Flux cells (cross around center) — strictly read-only
        int[][] fluxCoords = {{48, 18}, {48, 58}, {28, 38}, {68, 38}};
        for (int i = 0; i < 4; i++) {
            addSlot(new DisplayOnlySlot(displayContainer, i, fluxCoords[i][0], fluxCoords[i][1]));
        }
        // Slot 4: Central Pedestal block — read-only
        addSlot(new DisplayOnlySlot(displayContainer, 4, 48, 38));
        // Slot 5: Expected recipe output preview — read-only
        addSlot(new DisplayOnlySlot(displayContainer, 5, 114, 24));
        // Slot 6: Real Output Slot (extractable)
        addSlot(new Slot(outputContainer, 0, 178, 38) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });

        // Centered player inventory inside wide 212px window (x = 26 .. 186)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 26 + c * 18, 102 + r * 18));
        }
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 26 + c * 18, 160));
        addDataSlots(data);
    }

    private static final class DisplayOnlySlot extends Slot {
        DisplayOnlySlot(Container c, int idx, int x, int y) { super(c, idx, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
        @Override public boolean mayPickup(Player player) { return false; }
        @Override public boolean isHighlightable() { return false; }
    }

    public int batteryEnergy() { return data.get(0); }
    public int batteryMax() { return Math.max(1, data.get(1)); }
    public int progressPermille() { return data.get(2); }
    public int recipeCost() { return data.get(3); }
    public int batchSize() { return Math.max(1, data.get(4)); }
    public int statusCode() { return data.get(5); }
    public boolean hasConveyor() { return data.get(6) == 1; }
    public int soundVolumePct() { return Math.max(0, Math.min(4, data.get(7))) * 25; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (owner == null) return false;
        if (id == BTN_START) { owner.tryStart(player); return true; }
        if (id == BTN_CYCLE_VOLUME) { owner.cycleSoundVolume(); return true; }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index != 6) return ItemStack.EMPTY;
        Slot slot = slots.get(6);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (!moveItemStackTo(stack, 7, slots.size(), true)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return outputContainer.stillValid(player);
    }
}
