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

/** Single unified Atomic Assembler GUI: 3 polymer bars + blueprint slot (Blue Assembly / Red Replication) + feed + 2 catalysts + output. */
public class AtomicAssemblerMenu extends AbstractContainerMenu {
    public static final int BTN_CYCLE_VOLUME = 99;
    private final Container container;
    private final ContainerData data;
    @javax.annotation.Nullable private final AtomicAssemblerBlockEntity owner;

    public AtomicAssemblerMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, new SimpleContainer(AtomicAssemblerBlockEntity.SIZE),
                new SimpleContainerData(AtomicAssemblerBlockEntity.DATA_COUNT), null);
    }

    public AtomicAssemblerMenu(int id, Inventory inv, Container container, ContainerData data, @javax.annotation.Nullable AtomicAssemblerBlockEntity owner) {
        super(IndustryRegistry.ATOMIC_ASSEMBLER_MENU.get(), id);
        checkContainerSize(container, AtomicAssemblerBlockEntity.SIZE);
        checkContainerDataCount(data, AtomicAssemblerBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        this.owner = owner;

        // Slot 0: Blueprint (Blue Assembly or Red Replication)
        addSlot(new Slot(container, 0, 62, 22) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof BlueprintItem; }
            @Override public int getMaxStackSize() { return 1; }
        });
        // Slot 1: Polymer Cartridge Loader
        addSlot(new Slot(container, 1, 62, 48) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof PolymerCartridgeItem; }
        });
        // Slots 2..3: Catalysts (used in Blue Assembly mode)
        addSlot(new Slot(container, 2, 88, 22));
        addSlot(new Slot(container, 3, 88, 48));
        // Slot 4: Output
        addSlot(new Slot(container, 4, 148, 35) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 92 + r * 18));
        }
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 150));
        addDataSlots(data);
    }

    public int storedEnergy() { return EnergyUtil.combine32(data.get(0), data.get(1)); }
    public int maxEnergy() { return Math.max(1, EnergyUtil.combine32(data.get(2), data.get(3))); }
    public int progressPermille() { return data.get(4); }
    public int rfPerTick() { return EnergyUtil.combine32(data.get(5), data.get(16)); }
    public int soundVolumePct() { return Math.max(0, Math.min(4, data.get(15))) * 25; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BTN_CYCLE_VOLUME && owner != null) { owner.cycleSoundVolume(); return true; }
        return false;
    }

    public AddonStats addons() { return AddonStats.unpack(data.get(6)); }
    public int mode() { return data.get(7); }
    public int carbonMl() { return data.get(8); }
    public int ferroMl() { return data.get(9); }
    public int aetherMl() { return data.get(10); }
    public int reqCarbon() { return data.get(11); }
    public int reqFerro() { return data.get(12); }
    public int reqAether() { return data.get(13); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();
            if (index < AtomicAssemblerBlockEntity.SIZE) {
                if (!moveItemStackTo(stack, AtomicAssemblerBlockEntity.SIZE, slots.size(), true)) return ItemStack.EMPTY;
            } else if (stack.getItem() instanceof BlueprintItem) {
                if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
            } else if (stack.getItem() instanceof PolymerCartridgeItem) {
                if (!moveItemStackTo(stack, 1, 2, false)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(stack, 2, 4, false)) {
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
