package dev.livingadventurers.industry.reactor;

import com.mojang.serialization.MapCodec;
import dev.livingadventurers.industry.IndustryRegistry;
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
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** High-capacity RF extraction port (50,000 RF/t) on the 7x7x7 Singularity Reactor shell. Configurable with Wrench. */
public class ReactorPowerPortBlock extends BaseEntityBlock implements IWrenchable {
    public static final MapCodec<ReactorPowerPortBlock> CODEC = simpleCodec(ReactorPowerPortBlock::new);

    public ReactorPowerPortBlock(Properties properties) {
        super(properties);
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ReactorPowerPortBlockEntity(pos, state);
    }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, IndustryRegistry.REACTOR_POWER_PORT_BE.get(), ReactorPowerPortBlockEntity::serverTick);
    }

    @Override
    public InteractionResult onWrenchRotate(BlockState state, Level level, BlockPos pos, Player player, Direction clickedFace) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ReactorPowerPortBlockEntity be) {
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
