package dev.livingadventurers.industry.energy;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * High-throughput RF Energy Cable BlockEntity with per-side Wrench disconnection support.
 * Uses single-tick BFS distribution across connected non-cut cable links so energy arrives at machines immediately.
 */
public class EnergyCableBlockEntity extends BlockEntity {
    private static final int MAX_BFS_NODES = 256;

    private final int transfer;
    private final ModEnergyStorage buffer;
    private final IEnergyStorage[] sideViews = new IEnergyStorage[6];
    /** Bitmask (1 << dir.ordinal()) of faces manually cut with the Industrial Wrench. */
    private int disconnectedMask;
    /** Bitmask of sides that injected energy into this cable during the current tick (prevents immediate bounce-back). */
    private int receivedFromMask;

    public EnergyCableBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.ENERGY_CABLE_BE.get(), pos, state);
        EnergyCableTier tier = state.getBlock() instanceof EnergyCableBlock b ? b.tier() : EnergyCableTier.CUPROSILVER;
        this.transfer = transferForTier(tier);
        this.buffer = new ModEnergyStorage(this.transfer * 2, this.transfer, this.transfer, this::setChanged);
        for (Direction dir : Direction.values()) {
            final int bit = 1 << dir.ordinal();
            this.sideViews[dir.ordinal()] = new IEnergyStorage() {
                @Override
                public int receiveEnergy(int toReceive, boolean simulate) {
                    if (isDisconnected(dir)) return 0;
                    int accepted = buffer.receiveEnergy(toReceive, simulate);
                    if (!simulate && accepted > 0) {
                        receivedFromMask |= bit;
                    }
                    return accepted;
                }

                @Override
                public int extractEnergy(int toExtract, boolean simulate) {
                    if (isDisconnected(dir)) return 0;
                    return buffer.extractEnergy(toExtract, simulate);
                }

                @Override public int getEnergyStored() { return buffer.getEnergyStored(); }
                @Override public int getMaxEnergyStored() { return buffer.getMaxEnergyStored(); }
                @Override public boolean canExtract() { return !isDisconnected(dir); }
                @Override public boolean canReceive() { return !isDisconnected(dir); }
            };
        }
    }

    private static int transferForTier(EnergyCableTier tier) {
        return switch (tier) {
            case CUPROSILVER -> 5_000;
            case CHROMENICKEL -> 25_000;
            case SUPERCONDUCTOR -> 50_000;
        };
    }

    public int transferRate() {
        return transfer;
    }

    public boolean isDisconnected(Direction dir) {
        return (disconnectedMask & (1 << dir.ordinal())) != 0;
    }

    public void setDisconnected(Direction dir, boolean cut) {
        int bit = 1 << dir.ordinal();
        int next = cut ? (disconnectedMask | bit) : (disconnectedMask & ~bit);
        if (next != disconnectedMask) {
            disconnectedMask = next;
            setChanged();
            if (level != null && !level.isClientSide()) {
                level.invalidateCapabilities(worldPosition);
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    }

    public boolean toggleDisconnected(Direction dir) {
        boolean next = !isDisconnected(dir);
        setDisconnected(dir, next);
        return next;
    }

    @Nullable
    public IEnergyStorage energyForSide(@Nullable Direction side) {
        if (side == null) return buffer;
        return isDisconnected(side) ? null : sideViews[side.ordinal()];
    }

    private record CableNode(BlockPos pos, EnergyCableBlockEntity be, int pathLimit) {}
    private record SinkTarget(IEnergyStorage storage, int maxTransfer) {}

    public static void serverTick(Level level, BlockPos pos, BlockState state, EnergyCableBlockEntity be) {
        if (level.isClientSide()) return;
        int stored = be.buffer.getEnergyStored();
        int skipMask = be.receivedFromMask;
        be.receivedFromMask = 0;
        if (stored <= 0) return;

        // BFS through all connected non-cut cables to find active RF receivers (machines, cells, ports)
        Set<BlockPos> visitedCables = new HashSet<>();
        ArrayDeque<CableNode> queue = new ArrayDeque<>();
        List<SinkTarget> sinks = new ArrayList<>();
        Set<Long> seenSinks = new HashSet<>();

        visitedCables.add(pos);
        queue.add(new CableNode(pos, be, be.transfer));

        while (!queue.isEmpty() && visitedCables.size() < MAX_BFS_NODES) {
            CableNode cur = queue.poll();
            for (Direction dir : Direction.values()) {
                if (cur.be.isDisconnected(dir)) continue;
                // Don't immediately bounce energy back into the exact face that just fed this root cable
                if (cur.pos.equals(pos) && (skipMask & (1 << dir.ordinal())) != 0) continue;

                BlockPos nextPos = cur.pos.relative(dir);
                if (!level.isLoaded(nextPos)) continue;

                BlockEntity nextBe = level.getBlockEntity(nextPos);
                if (nextBe instanceof EnergyCableBlockEntity nextCable) {
                    if (nextCable.isDisconnected(dir.getOpposite())) continue;
                    if (visitedCables.add(nextPos)) {
                        queue.add(new CableNode(nextPos, nextCable, Math.min(cur.pathLimit, nextCable.transfer)));
                    }
                } else {
                    Direction opp = dir.getOpposite();
                    if (nextBe instanceof ISideConfigurable cfg && cfg.getSideMode(opp) == EnergySideMode.DISABLED) {
                        continue;
                    }
                    long sinkKey = (nextPos.asLong() << 3) | opp.ordinal();
                    if (!seenSinks.add(sinkKey)) continue;
                    IEnergyStorage cap = level.getCapability(Capabilities.EnergyStorage.BLOCK, nextPos, opp);
                    if (cap != null && cap.canReceive() && cap.receiveEnergy(1, true) > 0) {
                        sinks.add(new SinkTarget(cap, cur.pathLimit));
                    }
                }
            }
        }

        if (sinks.isEmpty()) return;

        int remaining = Math.min(stored, be.transfer);
        int share = Math.max(1, remaining / sinks.size());
        for (SinkTarget sink : sinks) {
            if (remaining <= 0) break;
            int offer = Math.min(remaining, Math.min(share, sink.maxTransfer));
            int accepted = sink.storage.receiveEnergy(offer, false);
            if (accepted > 0) {
                be.buffer.consumeEnergyInternal(accepted);
                remaining -= accepted;
            }
        }
        // Second pass for any remaining budget
        if (remaining > 0) {
            for (SinkTarget sink : sinks) {
                if (remaining <= 0) break;
                int offer = Math.min(remaining, sink.maxTransfer);
                int accepted = sink.storage.receiveEnergy(offer, false);
                if (accepted > 0) {
                    be.buffer.consumeEnergyInternal(accepted);
                    remaining -= accepted;
                }
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", buffer.getEnergyStored());
        if (disconnectedMask != 0) tag.putInt("DisconnectedMask", disconnectedMask);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        buffer.setEnergy(tag.getInt("Energy"));
        disconnectedMask = tag.getInt("DisconnectedMask") & 0x3F;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("DisconnectedMask", disconnectedMask);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        disconnectedMask = tag.getInt("DisconnectedMask") & 0x3F;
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
