package dev.livingadventurers.industry.machine;

import com.mojang.serialization.MapCodec;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.energy.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 2x2x1 Induction Charging Platform: place 4 pads in a 2x2 square and feed RF underneath or from the sides.
 * Standing on the formed 2x2 pad rapidly charges all RF equipment in armor, Curios, and inventory (50,000 RF/t).
 */
public class InductionPadBlock extends BaseEntityBlock implements IWrenchable {
    public static final MapCodec<InductionPadBlock> CODEC = simpleCodec(InductionPadBlock::new);
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    public static final BooleanProperty MASTER = BooleanProperty.create("master");
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 8.0, 16.0);

    public InductionPadBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FORMED, false).setValue(MASTER, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED, MASTER);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new InductionPadBlockEntity(pos, state);
    }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, IndustryRegistry.INDUCTION_PAD_BE.get(), InductionPadBlockEntity::serverTick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof InductionPadBlockEntity be) {
            be.energy().setEnergy(EnergyUtil.readEnergy(stack));
            InductionPadBlockEntity.recheckAround(level, pos);
        }
    }

    @Override
    public ItemStack createWrenchDrop(BlockState state, Level level, BlockPos pos) {
        ItemStack stack = new ItemStack(this);
        if (level.getBlockEntity(pos) instanceof InductionPadBlockEntity be) {
            EnergyUtil.saveEnergy(stack, be.energy().getEnergyStored());
        }
        return stack;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        ItemStack stack = new ItemStack(this);
        if (builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof InductionPadBlockEntity be) {
            EnergyUtil.saveEnergy(stack, be.energy().getEnergyStored());
        }
        return List.of(stack);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        if (!level.isClientSide() && !state.is(newState.getBlock())) {
            InductionPadBlockEntity.recheckAround(level, pos);
        }
    }
}
