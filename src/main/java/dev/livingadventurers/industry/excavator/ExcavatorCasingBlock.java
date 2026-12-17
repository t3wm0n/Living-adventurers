package dev.livingadventurers.industry.excavator;

import dev.livingadventurers.industry.machine.AddonType;
import dev.livingadventurers.industry.machine.IMiniAddonHost;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/**
 * Structural hull block of the grounded 5x3x3 Excavator Docking Station on the edge of the circular quarry.
 * Stays physically visible when formed; routes Speed / Efficiency Mini-Addon clicks on rear-center (2, 1, 2).
 */
public class ExcavatorCasingBlock extends Block {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public ExcavatorCasingBlock(Properties properties) {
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
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !state.is(oldState.getBlock())) notifyNearby(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!level.isClientSide() && !state.is(newState.getBlock())) notifyNearby(level, pos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!state.getValue(FORMED)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        AddonType addon = AddonType.fromStack(stack);
        if (addon != null) {
            RotaryExcavatorBlockEntity owner = findOwner(level, pos);
            if (owner != null && owner.formed() && pos.equals(owner.addonPanelBlockPos())
                    && hit.getDirection() == owner.addonMountFace()) {
                if (!level.isClientSide()) {
                    int quad = IMiniAddonHost.quadrantFromHit(pos, hit.getDirection(), hit.getLocation()) & 1;
                    owner.tryInstallAddon(quad, addon, player, stack);
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide());
            }
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(FORMED)) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            RotaryExcavatorBlockEntity owner = findOwner(level, pos);
            if (owner != null) {
                owner.recount(level);
                if (owner.formed()) player.openMenu(owner);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Nullable
    public static RotaryExcavatorBlockEntity findOwner(Level level, BlockPos pos) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if (level.getBlockEntity(pos.offset(dx, dy, dz)) instanceof RotaryExcavatorBlockEntity be
                            && be.containsPart(pos)) {
                        return be;
                    }
                }
            }
        }
        return null;
    }

    @Nullable
    public static RotaryExcavatorBlockEntity findOwnerOrAdjacent(Level level, BlockPos pos) {
        for (int dy = -3; dy <= 3; dy++) {
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    if (level.getBlockEntity(pos.offset(dx, dy, dz)) instanceof RotaryExcavatorBlockEntity be
                            && (be.containsPart(pos) || be.isAdjacentToChassis(pos))) {
                        return be;
                    }
                }
            }
        }
        return null;
    }

    public static void notifyNearby(Level level, BlockPos pos) {
        for (int dy = -3; dy <= 3; dy++) {
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    if (level.getBlockEntity(pos.offset(dx, dy, dz)) instanceof RotaryExcavatorBlockEntity be) {
                        be.recount(level);
                    }
                }
            }
        }
    }
}
