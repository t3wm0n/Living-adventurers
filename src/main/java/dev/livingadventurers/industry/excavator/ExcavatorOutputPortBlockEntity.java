package dev.livingadventurers.industry.excavator;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nullable;

/** Exposes BOTH the 27-slot mined item buffer AND the 64,000 mB pumped fluid tank to pipes/chests. */
public class ExcavatorOutputPortBlockEntity extends BlockEntity {
    @Nullable
    private BlockPos controllerPos;

    public ExcavatorOutputPortBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.EXCAVATOR_OUTPUT_PORT_BE.get(), pos, state);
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
        return level.getBlockEntity(controllerPos) instanceof RotaryExcavatorBlockEntity ctrl && ctrl.formed() ? ctrl : null;
    }

    @Nullable
    public IItemHandler itemHandlerForSide(@Nullable Direction side) {
        RotaryExcavatorBlockEntity ctrl = controller();
        return ctrl != null ? ctrl.outputHandler() : null;
    }

    @Nullable
    public IFluidHandler fluidHandlerForSide(@Nullable Direction side) {
        RotaryExcavatorBlockEntity ctrl = controller();
        return ctrl != null ? ctrl.fluidTank() : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (controllerPos != null) tag.putLong("Ctrl", controllerPos.asLong());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        controllerPos = tag.contains("Ctrl") ? BlockPos.of(tag.getLong("Ctrl")) : null;
    }
}
