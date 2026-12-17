package dev.livingadventurers.industry.machine;

import com.mojang.serialization.MapCodec;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyCableBlock;
import dev.livingadventurers.industry.energy.EnergySideMode;
import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.energy.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.List;

public class InductionMillBlock extends BaseEntityBlock implements IWrenchable {
    public static final MapCodec<InductionMillBlock> CODEC = simpleCodec(InductionMillBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public InductionMillBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new InductionMillBlockEntity(pos, state);
    }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, IndustryRegistry.INDUCTION_MILL_BE.get(), InductionMillBlockEntity::serverTick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof InductionMillBlockEntity be) {
            be.initDefaultSides(state.getValue(FACING));
            be.energy().setEnergy(EnergyUtil.readEnergy(stack));
                        be.syncToClient();
            EnergyCableBlock.refreshAdjacentCables(level, pos);
        }
    }

    @Override
    public InteractionResult onWrenchRotate(BlockState state, Level level, BlockPos pos, Player player, Direction clickedFace) {
        Direction front = state.getValue(FACING);
        if (clickedFace == front || clickedFace == front.getOpposite()) {
            if (!level.isClientSide()) {
                Direction next = front.getClockWise();
                level.setBlock(pos, state.setValue(FACING, next), 3);
                if (level.getBlockEntity(pos) instanceof InductionMillBlockEntity be) {
                    be.initDefaultSides(next);
                                        be.syncToClient();
                    EnergyCableBlock.refreshAdjacentCables(level, pos);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof InductionMillBlockEntity be) {
            EnergySideMode next = be.cycleSideMode(clickedFace);
            player.displayClientMessage(Component.translatable("msg.livingadventurers.cell.side_mode",
                    Component.translatable("dir.livingadventurers." + clickedFace.getName()),
                    Component.translatable("mode.livingadventurers." + next.langKey())).withStyle(next.color()), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        ItemStack stack = new ItemStack(this);
        if (builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof AbstractPoweredMachineBlockEntity be) {
            EnergyUtil.saveEnergy(stack, be.energy().getEnergyStored());
        }
        return List.of(stack);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof InductionMillBlockEntity be) {
            be.dropInventory(level, pos);
            be.dropAddons(level, pos);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        AddonType addon = AddonType.fromStack(stack);
        if (addon != null && level.getBlockEntity(pos) instanceof InductionMillBlockEntity be && hit.getDirection() == be.addonMountFace()) {
            if (!level.isClientSide()) {
                int quad = IMiniAddonHost.quadrantFromHit(pos, hit.getDirection(), hit.getLocation());
                be.tryInstallAddon(quad, addon, player, stack);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof InductionMillBlockEntity be) {
                        player.openMenu(be);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
