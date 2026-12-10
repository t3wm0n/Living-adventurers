package dev.livingadventurers.abyss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class PressBatteryBlockEntity extends BlockEntity {
    public static final int MAX = 4000;
    public static final int CELL = 1000;
    private int energy;

    public PressBatteryBlockEntity(BlockPos pos, BlockState state) {
        super(AbyssRegistry.PRESS_BATTERY_BE.get(), pos, state);
    }

    public int energy() {
        return energy;
    }

    public void setEnergy(int value) {
        energy = Math.max(0, Math.min(MAX, value));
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
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy = tag.getInt("Energy");
    }
}
