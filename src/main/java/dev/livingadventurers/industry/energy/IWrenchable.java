package dev.livingadventurers.industry.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Implemented by industrial blocks to support Industrial Wrench rotation, side configuration, and lossless pickup. */
public interface IWrenchable {
    /** Called on plain RMB with Industrial Wrench. Default rotates HorizontalDirectionalBlock clockwise. */
    default InteractionResult onWrenchRotate(BlockState state, Level level, BlockPos pos, Player player, Direction clickedFace) {
        if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            if (!level.isClientSide()) {
                Direction next = state.getValue(HorizontalDirectionalBlock.FACING).getClockWise();
                level.setBlock(pos, state.setValue(HorizontalDirectionalBlock.FACING, next), 3);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return InteractionResult.PASS;
    }

    /** Creates the dropped item (with stored RF if applicable) on Shift+RMB dismantle. */
    default ItemStack createWrenchDrop(BlockState state, Level level, BlockPos pos) {
        ItemStack stack = new ItemStack(state.getBlock());
        if (level.getBlockEntity(pos) instanceof EnergyMachineBlockEntity be) {
            EnergyUtil.saveEnergy(stack, be.energy().getEnergyStored());
        } else if (level.getBlockEntity(pos) instanceof dev.livingadventurers.industry.machine.AbstractPoweredMachineBlockEntity mbe) {
            EnergyUtil.saveEnergy(stack, mbe.energy().getEnergyStored());
        }
        return stack;
    }
}
