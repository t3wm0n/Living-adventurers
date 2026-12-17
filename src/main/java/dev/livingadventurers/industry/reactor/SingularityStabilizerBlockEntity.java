package dev.livingadventurers.industry.reactor;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Stores 1 Singularity Core (~120,000 ticks base lifespan, extended up to 4x by adjacent Graphite Blocks). */
public class SingularityStabilizerBlockEntity extends BlockEntity {
    public static final float MAX_CORE_LIFE = 120_000.0F;

    private boolean hasCore;
    private float coreLife;

    public SingularityStabilizerBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.SINGULARITY_STABILIZER_BE.get(), pos, state);
    }

    public boolean hasCore() {
        return hasCore && coreLife > 0.0F;
    }

    public float lifeFraction() {
        return hasCore ? Math.max(0.0F, Math.min(1.0F, coreLife / MAX_CORE_LIFE)) : 0.0F;
    }

    public void insertCore() {
        hasCore = true;
        coreLife = MAX_CORE_LIFE;
        updateActiveState(true);
        sync();
    }

    public void removeCore() {
        hasCore = false;
        coreLife = 0.0F;
        updateActiveState(false);
        sync();
    }

    /** Consumes wear ticks (reduced by adjacent graphite blocks). Returns true if the core was depleted. */
    public boolean consumeWear(double wearAmount) {
        if (!hasCore) return false;
        coreLife -= (float) Math.max(0.05, wearAmount);
        if (coreLife <= 0.0F) {
            removeCore();
            return true;
        }
        setChanged();
        return false;
    }

    private void updateActiveState(boolean active) {
        if (level != null && !level.isClientSide()) {
            BlockState s = getBlockState();
            if (s.hasProperty(SingularityStabilizerBlock.ACTIVE) && s.getValue(SingularityStabilizerBlock.ACTIVE) != active) {
                level.setBlock(worldPosition, s.setValue(SingularityStabilizerBlock.ACTIVE, active), 3);
            }
        }
    }

    public void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("HasCore", hasCore);
        tag.putFloat("CoreLife", coreLife);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        hasCore = tag.getBoolean("HasCore");
        coreLife = tag.getFloat("CoreLife");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("HasCore", hasCore);
        tag.putFloat("CoreLife", coreLife);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        hasCore = tag.getBoolean("HasCore");
        coreLife = tag.getFloat("CoreLife");
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
