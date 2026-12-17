package dev.livingadventurers.industry.energy;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.machine.HeavyMachineFrameBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

import javax.annotation.Nullable;

/**
 * Tier 3 Monocrystalline Solar Panel (3x2x3):
 * - Bottom 3x3 (y = core.y - 1): 9 Heavy Machine Frames
 * - Top 3x3 (y = core.y): 8 Monocrystalline Solar Modules + 1 Monocrystalline Solar Core in center
 */
public class HelioCoreBlockEntity extends EnergyMachineBlockEntity {
    public static final int CAPACITY = 5_000_000;
    public static final int MAX_OUT = 10_000;
    public static final int GEN_DAY = 1_600;
    public static final int GEN_RAIN = 640;
    public static final int GEN_NIGHT = 320;

    private final IEnergyStorage extractView;
    private boolean checked;
    private boolean formed;
    private boolean clientActive;

    public HelioCoreBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.HELIO_CORE_BE.get(), pos, state, CAPACITY, 0, MAX_OUT);
        this.extractView = energy.view(false, true);
    }

    public boolean formed() { return formed; }
    public boolean clientActive() { return clientActive; }

    public boolean containsPart(BlockPos p) {
        return Math.abs(p.getX() - worldPosition.getX()) <= 1
                && Math.abs(p.getZ() - worldPosition.getZ()) <= 1
                && (p.getY() == worldPosition.getY() || p.getY() == worldPosition.getY() - 1);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.helio_core");
    }

    @Nullable @Override
    public IEnergyStorage energyForSide(@Nullable Direction side) {
        return (formed && side != Direction.UP) ? extractView : null;
    }

    public void recount(Level level) {
        if (level.isClientSide()) return;
        checked = true;
        boolean ok = true;
        for (int dx = -1; dx <= 1 && ok; dx++) {
            for (int dz = -1; dz <= 1 && ok; dz++) {
                if (!level.getBlockState(worldPosition.offset(dx, -1, dz)).is(IndustryRegistry.HEAVY_MACHINE_FRAME.get())) {
                    ok = false;
                    break;
                }
                if (dx == 0 && dz == 0) continue;
                if (!level.getBlockState(worldPosition.offset(dx, 0, dz)).is(IndustryRegistry.HELIO_COLLECTOR.get())) {
                    ok = false;
                    break;
                }
            }
        }
        formed = ok;
        setPartsFormed(level, ok);
    }

    public void setPartsFormed(Level level, boolean value) {
        if (level.isClientSide()) return;
        for (int dy = -1; dy <= 0; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = worldPosition.offset(dx, dy, dz);
                    BlockState s = level.getBlockState(p);
                    if (s.hasProperty(HelioCollectorBlock.FORMED) && s.getValue(HelioCollectorBlock.FORMED) != value) {
                        level.setBlock(p, s.setValue(HelioCollectorBlock.FORMED, value), 2 | 16);
                        EnergyCableBlock.refreshAdjacentCables(level, p);
                    } else if (s.hasProperty(HeavyMachineFrameBlock.FORMED) && s.getValue(HeavyMachineFrameBlock.FORMED) != value) {
                        level.setBlock(p, s.setValue(HeavyMachineFrameBlock.FORMED, value), 2 | 16);
                        EnergyCableBlock.refreshAdjacentCables(level, p);
                    }
                }
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HelioCoreBlockEntity be) {
        if (level.isClientSide()) return;
        if (!be.checked || level.getGameTime() % 20 == 0) {
            be.recount(level);
        }
        if (!be.formed) {
            be.currentRate = 0;
            be.statusCode = STATUS_IDLE;
            return;
        }

        boolean sky = level.dimensionType().hasSkyLight();
        int clearCells = 0;
        if (sky) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (level.canSeeSky(pos.offset(dx, 1, dz))) clearCells++;
                }
            }
        }

        int gen = 0;
        if (!sky || clearCells == 0) {
            be.statusCode = STATUS_SOLAR_BLOCKED;
        } else if (!level.isDay()) {
            gen = (level.isRaining() || level.isThundering()) ? (GEN_NIGHT / 2) * clearCells / 9 : GEN_NIGHT * clearCells / 9;
            be.statusCode = STATUS_SOLAR_NIGHT;
        } else if (level.isRaining() || level.isThundering()) {
            gen = GEN_RAIN * clearCells / 9;
            be.statusCode = STATUS_SOLAR_RAIN;
        } else {
            gen = GEN_DAY * clearCells / 9;
            be.statusCode = STATUS_SOLAR_CLEAR;
        }
        be.currentRate = gen;
        be.extraInfo = clearCells * 100 / 9;

        if (gen > 0) be.energy.addEnergyInternal(gen);

        if (be.energy.getEnergyStored() > 0) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (be.energy.getEnergyStored() <= 0) break;
                    EnergyUtil.pushEnergy(level, pos.offset(dx, -1, dz), be.energy, MAX_OUT / 4, d -> d != Direction.UP);
                    EnergyUtil.pushEnergy(level, pos.offset(dx, 0, dz), be.energy, MAX_OUT / 4, d -> d != Direction.UP);
                }
            }
        }

        boolean activeNow = gen > 0;
        if (activeNow != be.clientActive) {
            be.clientActive = activeNow;
            level.sendBlockUpdated(pos, state, state, 2);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Active", clientActive);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        clientActive = tag.getBoolean("Active");
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider lookupProvider) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) handleUpdateTag(tag, lookupProvider);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
