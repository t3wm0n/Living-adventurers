package dev.livingadventurers.furnace;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/** Core Furnace body block; hidden while part of an assembled furnace (the maw renders the 3D monolith). */
public class FurnacePartBlock extends Block {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public FurnacePartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(FORMED)) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            CoreFurnaceBlockEntity owner = findOwner(level, pos);
            if (owner != null) {
                owner.recount(level);
                if (owner.formed()) {
                    if (player instanceof ServerPlayer sp) {
                        sp.openMenu(owner, buf -> { buf.writeBoolean(owner.hasCrucible()); buf.writeBoolean(owner.isAlloyModeActive()); });
                    } else {
                        player.openMenu(owner);
                    }
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !state.is(oldState.getBlock())) {
            notifyNearby(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!level.isClientSide() && !state.is(newState.getBlock())) {
            notifyNearby(level, pos);
        }
    }

    @Nullable
    private static CoreFurnaceBlockEntity findOwner(Level level, BlockPos pos) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos p = pos.offset(dx, dy, dz);
                    if (level.getBlockEntity(p) instanceof CoreFurnaceBlockEntity be && be.containsPart(pos)) {
                        return be;
                    }
                }
            }
        }
        return null;
    }

    private static void notifyNearby(Level level, BlockPos pos) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos p = pos.offset(dx, dy, dz);
                    if (level.getBlockEntity(p) instanceof CoreFurnaceBlockEntity be && be.containsPart(pos)) {
                        be.recount(level);
                    }
                }
            }
        }
    }
}
