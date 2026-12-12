package dev.livingadventurers.abyss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Holds the single reagent of one pressing cell. */
public class AbyssalFluxBlockEntity extends BlockEntity {
    private ItemStack stored = ItemStack.EMPTY;
    private boolean locked;

    public AbyssalFluxBlockEntity(BlockPos pos, BlockState state) {
        super(AbyssRegistry.FLUX_BE.get(), pos, state);
    }

    public ItemStack stored() {
        return stored;
    }

    public boolean locked() {
        return locked;
    }

    public void setLocked(boolean value) {
        locked = value;
        setChanged();
    }

    public boolean accepts(ItemStack stack) {
        return stored.isEmpty() && !locked && !stack.isEmpty() && !stack.is(AbyssRegistry.ICHOR.get())
                && !stack.is(AbyssRegistry.FLUX_BUCKET.get()) && getBlockState().getValue(AbyssalFluxBlock.CHARGES) >= 1;
    }

    public void store(ItemStack one) {
        stored = one;
        sync();
    }

    public ItemStack take() {
        ItemStack out = stored;
        stored = ItemStack.EMPTY;
        sync();
        return out;
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AbyssalFluxBlockEntity be) {
        if (level.getGameTime() % 5 != 0 || !be.stored.isEmpty() || be.locked || state.getValue(AbyssalFluxBlock.ANIMATING)) return;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos))) {
            ItemStack stack = item.getItem();
            if (!be.accepts(stack)) continue;
            be.store(stack.split(1));
            if (stack.isEmpty()) item.discard();
            return;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!stored.isEmpty()) tag.put("Item", stored.save(registries));
        tag.putBoolean("Locked", locked);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = tag.contains("Item") ? ItemStack.parse(registries, tag.get("Item")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        locked = tag.getBoolean("Locked");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
