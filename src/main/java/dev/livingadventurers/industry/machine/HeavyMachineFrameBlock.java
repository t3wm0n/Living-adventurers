package dev.livingadventurers.industry.machine;

import dev.livingadventurers.industry.energy.HelioCollectorBlock;
import dev.livingadventurers.industry.energy.HelioCoreBlockEntity;
import dev.livingadventurers.industry.excavator.ExcavatorCasingBlock;
import dev.livingadventurers.industry.excavator.RotaryExcavatorBlockEntity;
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

/** Structural heavy frame shared by Atomic Assembler (4x4x4), Monocrystalline Solar v3 (3x2x3 base), and Rotary Excavator (tracks). */
public class HeavyMachineFrameBlock extends Block {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public HeavyMachineFrameBlock(Properties properties) {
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!state.getValue(FORMED)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        AddonType addon = AddonType.fromStack(stack);
        if (addon != null) {
            AtomicAssemblerBlockEntity owner = findOwner(level, pos);
            if (owner != null && owner.formed() && pos.equals(owner.addonPanelBlockPos())
                    && hit.getDirection() == owner.addonMountFace()) {
                if (!level.isClientSide()) {
                    int quad = IMiniAddonHost.quadrantFromHit(pos, hit.getDirection(), hit.getLocation());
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
            AtomicAssemblerBlockEntity asm = findOwner(level, pos);
            if (asm != null) {
                asm.recount(level);
                if (asm.formed()) { player.openMenu(asm); return InteractionResult.CONSUME; }
            }
            HelioCoreBlockEntity helio = HelioCollectorBlock.findOwner(level, pos);
            if (helio != null) {
                helio.recount(level);
                if (helio.formed()) { player.openMenu(helio); return InteractionResult.CONSUME; }
            }
            RotaryExcavatorBlockEntity exc = ExcavatorCasingBlock.findOwner(level, pos);
            if (exc != null) {
                exc.recount(level);
                if (exc.formed()) { player.openMenu(exc); return InteractionResult.CONSUME; }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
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

    @Nullable
    public static AtomicAssemblerBlockEntity findOwner(Level level, BlockPos pos) {
        for (int dy = -3; dy <= 3; dy++) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (level.getBlockEntity(pos.offset(dx, dy, dz)) instanceof AtomicAssemblerBlockEntity be
                            && be.containsPart(pos)) {
                        return be;
                    }
                }
            }
        }
        return null;
    }

    public static void notifyNearby(Level level, BlockPos pos) {
        for (int dy = -3; dy <= 3; dy++) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (level.getBlockEntity(pos.offset(dx, dy, dz)) instanceof AtomicAssemblerBlockEntity be) {
                        be.recount(level);
                    }
                }
            }
        }
        HelioCollectorBlock.notifyNearbyCores(level, pos);
        ExcavatorCasingBlock.notifyNearby(level, pos);
    }
}
