package dev.livingadventurers.abyss;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nonnull;

/**
 * Buffer for extra central blocks on the Vacuum Press pedestal when a Flux Conveyor is installed.
 * Supports up to 63 buffered blocks (+ 1 physically placed on top = 64 total) and hopper/pipe feeding from below.
 */
public class PressPedestalBlockEntity extends BlockEntity {
    public static final int MAX_BUFFER = 63;

    private ItemStack buffered = ItemStack.EMPTY;

    private final IItemHandler itemHandler = new IItemHandler() {
        @Override public int getSlots() { return 1; }
        @Nonnull @Override public ItemStack getStackInSlot(int slot) { return buffered; }
        @Override public int getSlotLimit(int slot) { return MAX_BUFFER; }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return hasConveyor() && stack.getItem() instanceof BlockItem;
        }

        @Nonnull @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            if (slot != 0 || stack.isEmpty() || !hasConveyor() || !(stack.getItem() instanceof BlockItem bi)) {
                return stack;
            }
            if (level == null) return stack;
            BlockPos above = worldPosition.above();
            BlockState aboveState = level.getBlockState(above);
            Block incomingBlock = bi.getBlock();

            if (!aboveState.isAir() && !aboveState.is(incomingBlock)) {
                return stack;
            }
            if (!buffered.isEmpty() && !ItemStack.isSameItemSameComponents(buffered, stack)) {
                return stack;
            }

            int totalLeft = stack.getCount();
            int moved = 0;

            if (aboveState.isAir()) {
                if (!simulate) {
                    level.setBlock(above, incomingBlock.defaultBlockState(), 3);
                }
                totalLeft--;
                moved++;
            }

            if (totalLeft > 0) {
                int room = buffered.isEmpty() ? MAX_BUFFER : Math.max(0, MAX_BUFFER - buffered.getCount());
                int toBuf = Math.min(room, totalLeft);
                if (toBuf > 0) {
                    if (!simulate) {
                        if (buffered.isEmpty()) buffered = stack.copyWithCount(toBuf);
                        else buffered.grow(toBuf);
                        sync();
                    }
                    moved += toBuf;
                }
            }
            if (moved <= 0) return stack;
            return moved >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - moved);
        }

        @Nonnull @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot != 0 || amount <= 0 || buffered.isEmpty()) return ItemStack.EMPTY;
            int take = Math.min(amount, buffered.getCount());
            ItemStack out = buffered.copyWithCount(take);
            if (!simulate) {
                buffered.shrink(take);
                if (buffered.isEmpty()) buffered = ItemStack.EMPTY;
                sync();
            }
            return out;
        }
    };

    public PressPedestalBlockEntity(BlockPos pos, BlockState state) {
        super(AbyssRegistry.PRESS_PEDESTAL_BE.get(), pos, state);
    }

    public boolean hasConveyor() {
        return level != null && level.getBlockState(worldPosition.above(3)).is(IndustryRegistry.FLUX_CONVEYOR.get());
    }

    public IItemHandler itemHandler() {
        return itemHandler;
    }

    public ItemStack buffered() {
        return buffered;
    }

    /** Total available count of the block currently standing on top of the pedestal (1 placed + matching buffer). */
    public int totalCenterCount(Block placedBlock) {
        if (buffered.isEmpty()) return 1;
        if (buffered.getItem() instanceof BlockItem bi && bi.getBlock() == placedBlock) {
            return 1 + buffered.getCount();
        }
        return 1;
    }

    /** Inserts up to maxCount items of the same BlockItem into buffer (placing 1 on top if empty). Returns count taken. */
    public int insertFromHand(ItemStack handStack, int maxCount) {
        if (level == null || !hasConveyor() || !(handStack.getItem() instanceof BlockItem bi) || maxCount <= 0) return 0;
        BlockPos above = worldPosition.above();
        BlockState aboveState = level.getBlockState(above);
        Block block = bi.getBlock();
        if (!aboveState.isAir() && !aboveState.is(block)) return 0;
        if (!buffered.isEmpty() && !ItemStack.isSameItemSameComponents(buffered, handStack)) return 0;

        int budget = Math.min(maxCount, handStack.getCount());
        int taken = 0;
        if (aboveState.isAir() && budget > 0) {
            level.setBlock(above, block.defaultBlockState(), 3);
            budget--;
            taken++;
        }
        if (budget > 0) {
            int room = buffered.isEmpty() ? MAX_BUFFER : Math.max(0, MAX_BUFFER - buffered.getCount());
            int toBuf = Math.min(room, budget);
            if (toBuf > 0) {
                if (buffered.isEmpty()) buffered = handStack.copyWithCount(toBuf);
                else buffered.grow(toBuf);
                taken += toBuf;
            }
        }
        if (taken > 0) {
            handStack.shrink(taken);
            sync();
        }
        return taken;
    }

    /**
     * Consumes batchSize center blocks (including the 1 standing on top).
     * Returns true if the physical block on centerPos should remain (because buffer refilled it),
     * or false if centerPos should be cleared to AIR.
     */
    public boolean consumeCenterBatch(Block placedBlock, int batchSize) {
        if (batchSize <= 0) return true;
        int matchingBuf = (buffered.getItem() instanceof BlockItem bi && bi.getBlock() == placedBlock)
                ? buffered.getCount() : 0;
        if (matchingBuf >= batchSize) {
            buffered.shrink(batchSize);
            if (buffered.isEmpty()) buffered = ItemStack.EMPTY;
            sync();
            return true;
        }
        // Consume all matching buffered blocks + the physical block on centerPos
        int extra = Math.min(matchingBuf, batchSize - 1);
        if (extra > 0) {
            buffered.shrink(extra);
            if (buffered.isEmpty()) buffered = ItemStack.EMPTY;
            sync();
        }
        return false;
    }

    public ItemStack takeBuffered() {
        ItemStack out = buffered;
        buffered = ItemStack.EMPTY;
        sync();
        return out;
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
        if (!buffered.isEmpty()) tag.put("Buffered", buffered.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        buffered = tag.contains("Buffered") ? ItemStack.parseOptional(registries, tag.getCompound("Buffered")) : ItemStack.EMPTY;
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
