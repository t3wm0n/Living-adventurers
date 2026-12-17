package dev.livingadventurers.industry.energy;

import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** EnergyStorage with change notifications, internal generation helpers, and directional side views. */
public class ModEnergyStorage extends EnergyStorage {
    private final Runnable onChanged;

    public ModEnergyStorage(int capacity, int maxReceive, int maxExtract, Runnable onChanged) {
        super(capacity, maxReceive, maxExtract);
        this.onChanged = onChanged;
    }

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        int got = super.receiveEnergy(toReceive, simulate);
        if (got > 0 && !simulate) onChanged.run();
        return got;
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        int taken = super.extractEnergy(toExtract, simulate);
        if (taken > 0 && !simulate) onChanged.run();
        return taken;
    }

    public void setEnergy(int value) {
        int clamped = Math.max(0, Math.min(capacity, value));
        if (clamped != energy) {
            energy = clamped;
            onChanged.run();
        }
    }

    /** Adds internally generated energy even when external maxReceive is 0. */
    public int addEnergyInternal(int amount) {
        if (amount <= 0) return 0;
        int added = Math.min(capacity - energy, amount);
        if (added > 0) {
            energy += added;
            onChanged.run();
        }
        return added;
    }

    /** Extracts energy internally bypassing external maxExtract. */
    public int consumeEnergyInternal(int amount) {
        if (amount <= 0) return 0;
        int taken = Math.min(energy, amount);
        if (taken > 0) {
            energy -= taken;
            onChanged.run();
        }
        return taken;
    }

    public int maxReceive() {
        return maxReceive;
    }

    public int maxExtract() {
        return maxExtract;
    }

    public IEnergyStorage view(boolean allowReceive, boolean allowExtract) {
        return new SideView(this, allowReceive, allowExtract);
    }

    private record SideView(ModEnergyStorage delegate, boolean allowReceive, boolean allowExtract) implements IEnergyStorage {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            return allowReceive ? delegate.receiveEnergy(toReceive, simulate) : 0;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return allowExtract ? delegate.extractEnergy(toExtract, simulate) : 0;
        }

        @Override
        public int getEnergyStored() {
            return delegate.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return delegate.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            return allowExtract && delegate.canExtract();
        }

        @Override
        public boolean canReceive() {
            return allowReceive && delegate.canReceive();
        }
    }
}
