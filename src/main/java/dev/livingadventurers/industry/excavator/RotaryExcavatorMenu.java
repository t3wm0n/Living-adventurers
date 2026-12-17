package dev.livingadventurers.industry.excavator;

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
import net.neoforged.neoforge.capabilities.Capabilities;

import javax.annotation.Nullable;

public class RotaryExcavatorMenu extends AbstractContainerMenu {
    public static final int BTN_POWER = 0;
    public static final int BTN_FILTER = 1;
    public static final int BTN_SILK = 2;
    public static final int BTN_MARKERS = 3;
    public static final int BTN_RESET = 4;
    public static final int BTN_DISASSEMBLE = 5;
    public static final int BTN_CYCLE_VOLUME = 99;

    private final Container buffer;
    private final Container fluidSlots;
    private final ContainerData data;
    @Nullable
    private final RotaryExcavatorBlockEntity owner;

    public RotaryExcavatorMenu(int id, Inventory inv, @Nullable FriendlyByteBuf buf) {
        this(id, inv, new SimpleContainer(RotaryExcavatorBlockEntity.BUFFER_SLOTS), new SimpleContainer(2),
                new SimpleContainerData(RotaryExcavatorBlockEntity.DATA_COUNT), null);
    }

    public RotaryExcavatorMenu(int id, Inventory inv, Container buffer, Container fluidSlots,
                               ContainerData data, @Nullable RotaryExcavatorBlockEntity owner) {
        super(IndustryRegistry.ROTARY_EXCAVATOR_MENU.get(), id);
        checkContainerSize(buffer, RotaryExcavatorBlockEntity.BUFFER_SLOTS);
        checkContainerSize(fluidSlots, 2);
        checkContainerDataCount(data, RotaryExcavatorBlockEntity.DATA_COUNT);
        this.buffer = buffer;
        this.fluidSlots = fluidSlots;
        this.data = data;
        this.owner = owner;

        // Slots 0..26: 27-slot mined item buffer (3 rows x 9 cols)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(buffer, c + r * 9, 8 + c * 18, 76 + r * 18) {
                    @Override public boolean mayPlace(ItemStack stack) { return false; }
                });
            }
        }
        // Slots 27..28: Fluid bucket drain slots (top-right beside fluid tank bar)
        addSlot(new Slot(fluidSlots, 0, 174, 22) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.getCapability(Capabilities.FluidHandler.ITEM) != null; }
        });
        addSlot(new Slot(fluidSlots, 1, 174, 48) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });

        // Player inventory (Slots 29..64)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 144 + r * 18));
        }
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 202));
        addDataSlots(data);
    }

    public int storedEnergy() { return EnergyUtil.combine32(data.get(0), data.get(1)); }
    public int maxEnergy() { return Math.max(1, EnergyUtil.combine32(data.get(2), data.get(3))); }
    public int rfPerTick() { return EnergyUtil.combine32(data.get(4), data.get(5)); }
    public int blocksMined() { return EnergyUtil.combine32(data.get(6), data.get(7)); }
    public int scanY() { return data.get(8); }
    public boolean running() { return (data.get(9) & 1) != 0; }
    public boolean oresOnly() { return (data.get(9) & 2) != 0; }
    public boolean silkTouch() { return (data.get(9) & 4) != 0; }
    public boolean finished() { return (data.get(9) & 8) != 0; }
    public boolean hasFluidModule() { return (data.get(9) & 16) != 0; }
    public boolean hasOreModule() { return (data.get(9) & 32) != 0; }
    public boolean showMarkers() { return (data.get(9) & 64) != 0; }
    public boolean canDisassemble() { return (data.get(9) & 128) != 0; }
    public int speedAddons() { return data.get(10) & 3; }
    public int effAddons() { return (data.get(10) >>> 2) & 3; }
    public int soundVolumePct() { return Math.max(0, Math.min(4, data.get(11))) * 25; }
    public int fluidAmount() { return EnergyUtil.combine32(data.get(12), data.get(13)); }
    public int fluidId() { return data.get(14); }
    public boolean isItemsEmpty() { return (data.get(15) & 1) != 0; }
    public boolean isFluidEmpty() { return (data.get(15) & 2) != 0; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (owner == null) return false;
        switch (id) {
            case BTN_POWER -> owner.toggleRunning();
            case BTN_FILTER -> owner.toggleFilter();
            case BTN_SILK -> owner.toggleSilk();
            case BTN_MARKERS -> owner.toggleMarkers();
            case BTN_RESET -> owner.resetQuarry();
            case BTN_DISASSEMBLE -> owner.tryDisassemble(player);
            case BTN_CYCLE_VOLUME -> owner.cycleSoundVolume();
            default -> { return false; }
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < 29) {
            if (!moveItemStackTo(stack, 29, slots.size(), true)) return ItemStack.EMPTY;
        } else if (stack.getCapability(Capabilities.FluidHandler.ITEM) != null) {
            if (!moveItemStackTo(stack, 27, 28, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return copy;
    }

    @Override public boolean stillValid(Player player) { return buffer.stillValid(player); }
}
