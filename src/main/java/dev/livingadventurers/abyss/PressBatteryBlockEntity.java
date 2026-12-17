package dev.livingadventurers.abyss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Vacuum Press Battery: stores up to 4,000 Abyssal Energy, rechargeable by Power Cells or RF cables (100 RF = 1 AE). */
public class PressBatteryBlockEntity extends BlockEntity {
    public static final int MAX = 4000;
    public static final int CELL = 1000;
    public static final int RF_PER_AE = 100;
    public static final int MAX_RF_RECEIVE = 1000;

    private int energy;
    private int rfRemainder;

    private final IEnergyStorage rfAdapter = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            if (toReceive <= 0) return 0;
            int maxRf = MAX * RF_PER_AE;
            int currentRf = energy * RF_PER_AE + rfRemainder;
            int room = maxRf - currentRf;
            if (room <= 0) return 0;
            int accepted = Math.min(room, Math.min(toReceive, MAX_RF_RECEIVE));
            if (!simulate && accepted > 0) {
                int nextRf = currentRf + accepted;
                rfRemainder = nextRf % RF_PER_AE;
                setEnergy(nextRf / RF_PER_AE);
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return energy * RF_PER_AE + rfRemainder;
        }

        @Override
        public int getMaxEnergyStored() {
            return MAX * RF_PER_AE;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return energy < MAX;
        }
    };

    public PressBatteryBlockEntity(BlockPos pos, BlockState state) {
        super(AbyssRegistry.PRESS_BATTERY_BE.get(), pos, state);
    }

    public IEnergyStorage rfStorage() {
        return rfAdapter;
    }

    public int energy() {
        return energy;
    }

    public void setEnergy(int value) {
        energy = Math.max(0, Math.min(MAX, value));
        if (energy >= MAX) rfRemainder = 0;
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            int shown = Math.min(4, energy * 4 / MAX);
            if (state.getValue(PressBatteryBlock.CHARGE_LEVEL) != shown) {
                level.setBlock(worldPosition, state.setValue(PressBatteryBlock.CHARGE_LEVEL, shown), 3);
            }
        }
    }

    public boolean extract(int amount) {
        if (energy < amount) return false;
        setEnergy(energy - amount);
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy);
        tag.putInt("RfRem", rfRemainder);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy = tag.getInt("Energy");
        rfRemainder = Math.max(0, Math.min(RF_PER_AE - 1, tag.getInt("RfRem")));
    }
}
