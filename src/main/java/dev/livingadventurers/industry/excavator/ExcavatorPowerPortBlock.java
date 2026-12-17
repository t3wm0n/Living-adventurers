package dev.livingadventurers.industry.excavator;

import com.mojang.serialization.MapCodec;
import dev.livingadventurers.industry.energy.EnergyCableBlock;
import dev.livingadventurers.industry.energy.EnergySideMode;
import dev.livingadventurers.industry.energy.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/** High-power RF input port (up to 100,000 RF/t) on the rear-left of the Docking Station. Hides into unified hull when formed. */
public class ExcavatorPowerPortBlock extends BaseEntityBlock implements IWrenchable {
    public static final MapCodec<ExcavatorPowerPortBlock> CODEC = simpleCodec(ExcavatorPowerPortBlock::new);
    public static final BooleanProperty FORMED = ExcavatorCasingBlock.FORMED;

    public ExcavatorPowerPortBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Nullable @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ExcavatorPowerPortBlockEntity(pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !state.is(oldState.getBlock())) ExcavatorCasingBlock.notifyNearby(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!level.isClientSide() && !state.is(newState.getBlock())) ExcavatorCasingBlock.notifyNearby(level, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(FORMED)) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            RotaryExcavatorBlockEntity owner = ExcavatorCasingBlock.findOwner(level, pos);
            if (owner != null && owner.formed()) player.openMenu(owner);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public InteractionResult onWrenchRotate(BlockState state, Level level, BlockPos pos, Player player, Direction clickedFace) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ExcavatorPowerPortBlockEntity be) {
            EnergySideMode next = be.cycleSideMode(clickedFace);
            level.updateNeighborsAt(pos, this);
            EnergyCableBlock.refreshAdjacentCables(level, pos);
            player.displayClientMessage(Component.translatable("msg.livingadventurers.cell.side_mode",
                    Component.translatable("dir.livingadventurers." + clickedFace.getName()),
                    Component.translatable("mode.livingadventurers." + next.langKey())).withStyle(next.color()), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
