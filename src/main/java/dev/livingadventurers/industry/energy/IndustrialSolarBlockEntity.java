package dev.livingadventurers.industry.energy;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.machine.SteelMachineFrameBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

import javax.annotation.Nullable;

/**
 * 2x2x2 Industrial Solar Array (v2):
 * - Bottom 2x2 (y = master.y - 1): 4 Steel Machine Frames
 * - Top 2x2 (y = master.y): 4 Industrial Solar Array blocks (Master at minX, minZ)
 */
public class IndustrialSolarBlockEntity extends EnergyMachineBlockEntity {
    public static final int CAPACITY = 1_000_000;
    public static final int MAX_OUT = 2_048;
    public static final int GEN_CLEAR = 256;
    public static final int GEN_RAIN = 96;

    private final IEnergyStorage extractView;

    public IndustrialSolarBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.INDUSTRIAL_SOLAR_BE.get(), pos, state, CAPACITY, 0, MAX_OUT);
        this.extractView = energy.view(false, true);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.industrial_solar_array");
    }

    @Nullable
    @Override
    public IEnergyStorage energyForSide(@Nullable Direction side) {
        if (side == Direction.UP || level == null) return null;
        BlockState s = getBlockState();
        if (!s.getValue(IndustrialSolarBlock.FORMED)) return null;
        if (s.getValue(IndustrialSolarBlock.MASTER)) return extractView;
        BlockPos mPos = findTopMaster(level, worldPosition);
        if (mPos != null && level.getBlockEntity(mPos) instanceof IndustrialSolarBlockEntity master) {
            return master.extractView;
        }
        return null;
    }

    private static boolean isSolar(Level level, BlockPos p) {
        return level.getBlockState(p).is(IndustryRegistry.INDUSTRIAL_SOLAR.get());
    }

    private static boolean isFrame(Level level, BlockPos p) {
        return level.getBlockState(p).is(IndustryRegistry.STEEL_MACHINE_FRAME.get());
    }

    private static boolean isValidAtMaster(Level level, BlockPos masterTop) {
        for (int x = 0; x <= 1; x++) {
            for (int z = 0; z <= 1; z++) {
                if (!isSolar(level, masterTop.offset(x, 0, z))) return false;
                if (!isFrame(level, masterTop.offset(x, -1, z))) return false;
            }
        }
        return true;
    }

    @Nullable
    public static BlockPos findTopMaster(Level level, BlockPos solarPos) {
        for (int ox = -1; ox <= 0; ox++) {
            for (int oz = -1; oz <= 0; oz++) {
                BlockPos cand = solarPos.offset(ox, 0, oz);
                if (isValidAtMaster(level, cand)) return cand;
            }
        }
        return null;
    }

    @Nullable
    public static BlockPos findMasterForBase(Level level, BlockPos framePos) {
        return findTopMaster(level, framePos.above());
    }

    public static void recheckAround(Level level, BlockPos changed) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = changed.offset(dx, dy, dz);
                    BlockState s = level.getBlockState(p);
                    if (s.is(IndustryRegistry.INDUSTRIAL_SOLAR.get())) {
                        BlockPos m = findTopMaster(level, p);
                        boolean formed = m != null;
                        boolean master = formed && m.equals(p);
                        if (s.getValue(IndustrialSolarBlock.FORMED) != formed || s.getValue(IndustrialSolarBlock.MASTER) != master) {
                            level.setBlock(p, s.setValue(IndustrialSolarBlock.FORMED, formed).setValue(IndustrialSolarBlock.MASTER, master), 3);
                            EnergyCableBlock.refreshAdjacentCables(level, p);
                        }
                    } else if (s.is(IndustryRegistry.STEEL_MACHINE_FRAME.get()) && s.hasProperty(SteelMachineFrameBlock.FORMED)) {
                        boolean formed = findMasterForBase(level, p) != null;
                        if (s.getValue(SteelMachineFrameBlock.FORMED) != formed) {
                            level.setBlock(p, s.setValue(SteelMachineFrameBlock.FORMED, formed), 3);
                            EnergyCableBlock.refreshAdjacentCables(level, p);
                        }
                    }
                }
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, IndustrialSolarBlockEntity be) {
        if (level.isClientSide()) return;
        if (level.getGameTime() % 40 == 0) {
            recheckAround(level, pos);
            state = level.getBlockState(pos);
        }
        if (!state.getValue(IndustrialSolarBlock.FORMED) || !state.getValue(IndustrialSolarBlock.MASTER)) {
            return;
        }

        boolean sky = level.dimensionType().hasSkyLight();
        int clearCells = 0;
        if (sky) {
            for (int x = 0; x <= 1; x++) {
                for (int z = 0; z <= 1; z++) {
                    if (level.canSeeSky(pos.offset(x, 1, z))) clearCells++;
                }
            }
        }

        int gen = 0;
        if (!sky || clearCells == 0) {
            be.statusCode = STATUS_SOLAR_BLOCKED;
        } else if (!level.isDay()) {
            be.statusCode = STATUS_SOLAR_NIGHT;
        } else if (level.isRaining() || level.isThundering()) {
            gen = GEN_RAIN * clearCells / 4;
            be.statusCode = STATUS_SOLAR_RAIN;
        } else {
            gen = GEN_CLEAR * clearCells / 4;
            be.statusCode = STATUS_SOLAR_CLEAR;
        }
        be.currentRate = gen;
        be.extraInfo = clearCells * 25;

        if (gen > 0) be.energy.addEnergyInternal(gen);

        if (be.energy.getEnergyStored() > 0) {
            for (int x = 0; x <= 1; x++) {
                for (int z = 0; z <= 1; z++) {
                    if (be.energy.getEnergyStored() <= 0) break;
                    EnergyUtil.pushEnergy(level, pos.offset(x, -1, z), be.energy, MAX_OUT / 2, d -> d != Direction.UP);
                    EnergyUtil.pushEnergy(level, pos.offset(x, 0, z), be.energy, MAX_OUT / 2, d -> d != Direction.UP);
                }
            }
        }
    }
}
