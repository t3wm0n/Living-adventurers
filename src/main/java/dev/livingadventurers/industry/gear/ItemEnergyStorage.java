package dev.livingadventurers.industry.gear;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Standard NeoForge IEnergyStorage wrapper backed by the item's STORED_ENERGY DataComponent. */
public final class ItemEnergyStorage implements IEnergyStorage {
    private final ItemStack stack;
    private final int capacity;
    private final int maxReceive;
    private final int maxExtract;

    public ItemEnergyStorage(ItemStack stack, int capacity, int maxReceive, int maxExtract) {
        this.stack = stack;
        this.capacity = capacity;
        this.maxReceive = maxReceive;
        this.maxExtract = maxExtract;
    }

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        if (maxReceive <= 0 || toReceive <= 0) return 0;
        int cur = getEnergyStored();
        int accepted = Math.min(capacity - cur, Math.min(maxReceive, toReceive));
        if (!simulate && accepted > 0) {
            stack.set(IndustryRegistry.STORED_ENERGY.get(), cur + accepted);
        }
        return accepted;
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        if (maxExtract <= 0 || toExtract <= 0) return 0;
        int cur = getEnergyStored();
        int taken = Math.min(cur, Math.min(maxExtract, toExtract));
        if (!simulate && taken > 0) {
            stack.set(IndustryRegistry.STORED_ENERGY.get(), cur - taken);
        }
        return taken;
    }

    @Override
    public int getEnergyStored() {
        return Math.max(0, Math.min(capacity, stack.getOrDefault(IndustryRegistry.STORED_ENERGY.get(), 0)));
    }

    @Override
    public int getMaxEnergyStored() {
        return capacity;
    }

    @Override public boolean canExtract() { return maxExtract > 0; }
    @Override public boolean canReceive() { return maxReceive > 0; }
}
