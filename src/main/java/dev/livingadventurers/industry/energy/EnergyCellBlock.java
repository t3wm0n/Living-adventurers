package dev.livingadventurers.industry.energy;

import com.mojang.serialization.MapCodec;
import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.List;

/**
 * RF Energy Storage Cell with 5-stage glowing charge bar, live visual per-side I/O overlays
 * configured with the Industrial Wrench (Input / Output / Disabled), and an internal RF item-charging slot.
 */
public class EnergyCellBlock extends BaseEntityBlock implements IWrenchable {
    public enum Tier {
        STEEL("steel_energy_cell", 500_000, 5_000),
        SUPERCONDUCTOR("superconductor_energy_cell", 5_000_000, 50_000),
        SINGULARITY("singularity_energy_cell", 50_000_000, 250_000);

        private final String id;
        private final int capacity;
        private final int transfer;

        Tier(String id, int capacity, int transfer) {
            this.id = id;
            this.capacity = capacity;
            this.transfer = transfer;
        }

        public String id() { return id; }
        public int capacity() { return capacity; }
        public int transfer() { return transfer; }
    }

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty CHARGE_LEVEL = IntegerProperty.create("charge_level", 0, 4);

    private final Tier tier;
    private final MapCodec<EnergyCellBlock> codec;

    public EnergyCellBlock(Tier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        this.codec = simpleCodec(p -> new EnergyCellBlock(tier, p));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(CHARGE_LEVEL, 0));
    }

    public Tier tier() {
        return tier;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return codec;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CHARGE_LEVEL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(CHARGE_LEVEL, 0);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnergyCellBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, IndustryRegistry.ENERGY_CELL_BE.get(), EnergyCellBlockEntity::serverTick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof EnergyCellBlockEntity be) {
            if (EnergyUtil.hasSavedSides(stack)) {
                be.unpackSides(EnergyUtil.readSides(stack));
            } else {
                be.initDefaultSides(state.getValue(FACING));
            }
            be.energy().setEnergy(EnergyUtil.readEnergy(stack));
            be.syncChargeLevel();
            be.syncToClient();
            EnergyCableBlock.refreshAdjacentCables(level, pos);
        }
    }

    @Override
    public InteractionResult onWrenchRotate(BlockState state, Level level, BlockPos pos, Player player, Direction clickedFace) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof EnergyCellBlockEntity be) {
            EnergySideMode next = be.cycleSideMode(clickedFace);
            level.updateNeighborsAt(pos, this);
            EnergyCableBlock.refreshAdjacentCables(level, pos);
            player.displayClientMessage(Component.translatable("msg.livingadventurers.cell.side_mode",
                    Component.translatable("dir.livingadventurers." + clickedFace.getName()),
                    Component.translatable("mode.livingadventurers." + next.langKey())).withStyle(next.color()), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public ItemStack createWrenchDrop(BlockState state, Level level, BlockPos pos) {
        ItemStack stack = new ItemStack(this);
        if (level.getBlockEntity(pos) instanceof EnergyCellBlockEntity be) {
            EnergyUtil.saveEnergy(stack, be.energy().getEnergyStored());
            EnergyUtil.saveSides(stack, be.packSides());
        }
        return stack;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        ItemStack stack = new ItemStack(this);
        if (builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof EnergyCellBlockEntity be) {
            EnergyUtil.saveEnergy(stack, be.energy().getEnergyStored());
            EnergyUtil.saveSides(stack, be.packSides());
        }
        return List.of(stack);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof EnergyCellBlockEntity be) {
            Containers.dropContents(level, pos, be.chargeContainer());
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof EnergyCellBlockEntity be && player instanceof ServerPlayer sp) {
            sp.openMenu(be, buf -> buf.writeBoolean(true));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
