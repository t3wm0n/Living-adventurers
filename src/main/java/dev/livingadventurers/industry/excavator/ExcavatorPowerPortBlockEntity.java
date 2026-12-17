package dev.livingadventurers.industry.excavator;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyCableBlock;
import dev.livingadventurers.industry.energy.EnergySideMode;
import dev.livingadventurers.industry.energy.ISideConfigurable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

import javax.annotation.Nullable;
import java.util.Arrays;

public class ExcavatorPowerPortBlockEntity extends BlockEntity implements ISideConfigurable {
    private final EnergySideMode[] sides = new EnergySideMode[6];
    @Nullable
    private BlockPos controllerPos;

    public ExcavatorPowerPortBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.EXCAVATOR_POWER_PORT_BE.get(), pos, state);
        Arrays.fill(sides, EnergySideMode.INPUT);
    }

    public void bindController(@Nullable BlockPos pos) {
        if ((controllerPos == null && pos == null) || (controllerPos != null && controllerPos.equals(pos))) return;
        controllerPos = pos;
        setChanged();
        if (level != null && !level.isClientSide()) level.invalidateCapabilities(worldPosition);
    }

    @Nullable
    private RotaryExcavatorBlockEntity controller() {
        if (level == null || controllerPos == null || !level.isLoaded(controllerPos)) return null;
        return level.getBlockEntity(controllerPos) instanceof RotaryExcavatorBlockEntity c && c.formed() ? c : null;
    }

    @Override public EnergySideMode getSideMode(Direction side) { return sides[side.ordinal()]; }

    @Override
    public EnergySideMode cycleSideMode(Direction side) {
        sides[side.ordinal()] = sides[side.ordinal()].toggleInputOnly();
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            EnergyCableBlock.refreshAdjacentCables(level, worldPosition);
        }
        return sides[side.ordinal()];
    }

    @Nullable
    public IEnergyStorage energyForSide(@Nullable Direction side) {
        if (side != null && sides[side.ordinal()] != EnergySideMode.INPUT) return null;
        RotaryExcavatorBlockEntity ctrl = controller();
        return ctrl != null ? ctrl.inputView() : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        int[] packed = new int[6];
        for (int i = 0; i < 6; i++) packed[i] = sides[i].ordinal();
        tag.putIntArray("Sides", packed);
        if (controllerPos != null) tag.putLong("Ctrl", controllerPos.asLong());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int[] packed = tag.getIntArray("Sides");
        if (packed.length == 6) {
            for (int i = 0; i < 6; i++) {
                EnergySideMode m = EnergySideMode.byOrdinal(packed[i]);
                sides[i] = m == EnergySideMode.DISABLED ? EnergySideMode.DISABLED : EnergySideMode.INPUT;
            }
        }
        controllerPos = tag.contains("Ctrl") ? BlockPos.of(tag.getLong("Ctrl")) : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        int[] packed = new int[6];
        for (int i = 0; i < 6; i++) packed[i] = sides[i].ordinal();
        tag.putIntArray("Sides", packed);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        int[] packed = tag.getIntArray("Sides");
        if (packed.length == 6) {
            for (int i = 0; i < 6; i++) {
                EnergySideMode m = EnergySideMode.byOrdinal(packed[i]);
                sides[i] = m == EnergySideMode.DISABLED ? EnergySideMode.DISABLED : EnergySideMode.INPUT;
            }
        }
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
