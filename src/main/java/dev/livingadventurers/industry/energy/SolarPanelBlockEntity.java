package dev.livingadventurers.industry.energy;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

import javax.annotation.Nullable;

/** Generates 32 RF/t in direct sunlight (16 RF/t in rain). Outputs from bottom and horizontal sides. */
public class SolarPanelBlockEntity extends EnergyMachineBlockEntity {
    public static final int CAPACITY = 20_000;
    public static final int MAX_OUT = 128;
    public static final int CLEAR_RF = 32;
    public static final int RAIN_RF = 16;

    private final IEnergyStorage extractOnly;

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.SOLAR_PANEL_BE.get(), pos, state, CAPACITY, 0, MAX_OUT);
        this.extractOnly = energy.view(false, true);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.solar_panel");
    }

    @Nullable
    @Override
    public IEnergyStorage energyForSide(@Nullable Direction side) {
        return side == Direction.UP ? null : extractOnly;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SolarPanelBlockEntity be) {
        if (level.isClientSide()) return;
        boolean hasSky = level.dimensionType().hasSkyLight() && level.canSeeSky(pos.above());
        int gen = 0;
        if (!hasSky) {
            be.statusCode = STATUS_SOLAR_BLOCKED;
        } else if (!level.isDay()) {
            be.statusCode = STATUS_SOLAR_NIGHT;
        } else if (level.isRaining() || level.isThundering()) {
            gen = RAIN_RF;
            be.statusCode = STATUS_SOLAR_RAIN;
        } else {
            gen = CLEAR_RF;
            be.statusCode = STATUS_SOLAR_CLEAR;
        }
        be.currentRate = gen;
        if (gen > 0) {
            be.energy.addEnergyInternal(gen);
        }
        if (be.energy.getEnergyStored() > 0) {
            EnergyUtil.pushEnergy(level, pos, be.energy, MAX_OUT, d -> d != Direction.UP);
        }
    }
}
