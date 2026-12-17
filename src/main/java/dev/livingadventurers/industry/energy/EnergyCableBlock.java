package dev.livingadventurers.industry.energy;

import com.mojang.serialization.MapCodec;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.machine.HeavyMachineFrameBlock;
import dev.livingadventurers.industry.machine.SteelMachineFrameBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * 6-way auto-connecting RF energy conduit.
 * - Automatically detaches from DISABLED sides of configurable machines/cells.
 * - RMB with Industrial Wrench on any cable arm (or core face) cuts or reconnects that exact side!
 */
public class EnergyCableBlock extends BaseEntityBlock implements IWrenchable {
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

    public static final Map<Direction, BooleanProperty> DIR_PROPS = Map.of(
            Direction.NORTH, NORTH,
            Direction.SOUTH, SOUTH,
            Direction.EAST, EAST,
            Direction.WEST, WEST,
            Direction.UP, UP,
            Direction.DOWN, DOWN
    );

    private static final VoxelShape CORE = Block.box(5.0, 5.0, 5.0, 11.0, 11.0, 11.0);
    private static final VoxelShape ARM_N = Block.box(5.5, 5.5, 0.0, 10.5, 10.5, 5.5);
    private static final VoxelShape ARM_S = Block.box(5.5, 5.5, 10.5, 10.5, 10.5, 16.0);
    private static final VoxelShape ARM_W = Block.box(0.0, 5.5, 5.5, 5.5, 10.5, 10.5);
    private static final VoxelShape ARM_E = Block.box(10.5, 5.5, 5.5, 16.0, 10.5, 10.5);
    private static final VoxelShape ARM_D = Block.box(5.5, 0.0, 5.5, 10.5, 5.5, 10.5);
    private static final VoxelShape ARM_U = Block.box(5.5, 10.5, 5.5, 10.5, 16.0, 10.5);

    private final EnergyCableTier tier;
    private final MapCodec<EnergyCableBlock> codec;

    public EnergyCableBlock(EnergyCableTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        this.codec = simpleCodec(p -> new EnergyCableBlock(tier, p));
        registerDefaultState(stateDefinition.any()
                .setValue(NORTH, false).setValue(SOUTH, false)
                .setValue(EAST, false).setValue(WEST, false)
                .setValue(UP, false).setValue(DOWN, false));
    }

    public EnergyCableTier tier() {
        return tier;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return codec;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, EAST, WEST, UP, DOWN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = CORE;
        if (state.getValue(NORTH)) shape = Shapes.or(shape, ARM_N);
        if (state.getValue(SOUTH)) shape = Shapes.or(shape, ARM_S);
        if (state.getValue(WEST))  shape = Shapes.or(shape, ARM_W);
        if (state.getValue(EAST))  shape = Shapes.or(shape, ARM_E);
        if (state.getValue(DOWN))  shape = Shapes.or(shape, ARM_D);
        if (state.getValue(UP))    shape = Shapes.or(shape, ARM_U);
        return shape;
    }

    /** Resolves which of the 6 cable directions the player clicked: arm hit -> that arm's direction; core hit -> clicked face. */
    public static Direction resolveClickedSide(BlockPos pos, Direction clickedFace, Vec3 hitLoc) {
        double dx = (hitLoc.x - pos.getX()) - 0.5;
        double dy = (hitLoc.y - pos.getY()) - 0.5;
        double dz = (hitLoc.z - pos.getZ()) - 0.5;
        double ax = Math.abs(dx), ay = Math.abs(dy), az = Math.abs(dz);
        double max = Math.max(ax, Math.max(ay, az));
        // Core half-width is 3/16 = 0.1875; any hit further than 0.195 is definitely on an arm!
        if (max > 0.195) {
            if (ax >= ay && ax >= az) return dx < 0 ? Direction.WEST : Direction.EAST;
            if (ay >= ax && ay >= az) return dy < 0 ? Direction.DOWN : Direction.UP;
            return dz < 0 ? Direction.NORTH : Direction.SOUTH;
        }
        return clickedFace;
    }

    /** Called by IndustrialWrenchItem on plain RMB to sever or restore a specific cable connection. */
    public InteractionResult onWrenchCut(BlockState state, Level level, BlockPos pos, Player player,
                                         Direction clickedFace, Vec3 hitLoc) {
        Direction targetDir = resolveClickedSide(pos, clickedFace, hitLoc);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof EnergyCableBlockEntity be) {
            boolean nowCut = be.toggleDisconnected(targetDir);

            // Sync opposite side symmetrically if the neighbor is also an EnergyCableBlock!
            BlockPos adjPos = pos.relative(targetDir);
            BlockState adjState = level.getBlockState(adjPos);
            if (adjState.getBlock() instanceof EnergyCableBlock adjCable
                    && level.getBlockEntity(adjPos) instanceof EnergyCableBlockEntity adjBe) {
                adjBe.setDisconnected(targetDir.getOpposite(), nowCut);
                BlockState adjUpdated = adjCable.computeConnections(level, adjPos, adjState);
                if (!adjUpdated.equals(adjState)) {
                    level.setBlock(adjPos, adjUpdated, 3);
                }
            }

            BlockState updated = computeConnections(level, pos, state);
            if (!updated.equals(state)) {
                level.setBlock(pos, updated, 3);
            }
            level.updateNeighborsAt(pos, this);

            if (level instanceof ServerLevel sl) {
                sl.playSound(null, pos, nowCut ? SoundEvents.SHEEP_SHEAR : SoundEvents.LEVER_CLICK,
                        SoundSource.BLOCKS, 0.75F, nowCut ? 1.15F : 1.35F);
                double px = pos.getX() + 0.5 + targetDir.getStepX() * 0.35;
                double py = pos.getY() + 0.5 + targetDir.getStepY() * 0.35;
                double pz = pos.getZ() + 0.5 + targetDir.getStepZ() * 0.35;
                sl.sendParticles(nowCut ? ParticleTypes.SMOKE : ParticleTypes.ELECTRIC_SPARK,
                        px, py, pz, 5, 0.08, 0.08, 0.08, 0.02);
            }

            player.displayClientMessage(Component.translatable(
                    nowCut ? "msg.livingadventurers.cable.cut" : "msg.livingadventurers.cable.connected",
                    Component.translatable("dir.livingadventurers." + targetDir.getName()))
                    .withStyle(nowCut ? ChatFormatting.YELLOW : ChatFormatting.AQUA), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    public static boolean connectsTo(LevelAccessor level, BlockPos pos, Direction dir) {
        if (level.getBlockEntity(pos) instanceof EnergyCableBlockEntity selfBe && selfBe.isDisconnected(dir)) {
            return false;
        }
        BlockPos neighborPos = pos.relative(dir);
        BlockState ns = level.getBlockState(neighborPos);
        if (ns.getBlock() instanceof EnergyCableBlock) {
            if (level.getBlockEntity(neighborPos) instanceof EnergyCableBlockEntity otherBe
                    && otherBe.isDisconnected(dir.getOpposite())) {
                return false;
            }
            return true;
        }

        // Explicitly connect cable arms to all 3 Solar Panel tiers (including formed multiblock base frames!)
        if (ns.is(IndustryRegistry.SOLAR_PANEL.get())
                || ns.is(IndustryRegistry.INDUSTRIAL_SOLAR.get())
                || ns.is(IndustryRegistry.HELIO_COLLECTOR.get())
                || ns.is(IndustryRegistry.HELIO_CORE.get())) {
            return dir != Direction.DOWN;
        }
        if (ns.is(IndustryRegistry.STEEL_MACHINE_FRAME.get())
                && ns.hasProperty(SteelMachineFrameBlock.FORMED)
                && ns.getValue(SteelMachineFrameBlock.FORMED)) {
            return dir != Direction.DOWN;
        }
        if (ns.is(IndustryRegistry.HEAVY_MACHINE_FRAME.get())
                && ns.hasProperty(HeavyMachineFrameBlock.FORMED)
                && ns.getValue(HeavyMachineFrameBlock.FORMED)
                && level instanceof Level realLevel
                && HelioCollectorBlock.findOwner(realLevel, neighborPos) != null) {
            return dir != Direction.DOWN;
        }

        BlockEntity be = level.getBlockEntity(neighborPos);
        if (be instanceof ISideConfigurable cfg) {
            return cfg.getSideMode(dir.getOpposite()) != EnergySideMode.DISABLED;
        }
        if (level instanceof Level realLevel) {
            return realLevel.getCapability(Capabilities.EnergyStorage.BLOCK, neighborPos, dir.getOpposite()) != null;
        }
        return false;
    }

    /** Immediately refreshes all adjacent EnergyCableBlock connections after a face mode is changed with a Wrench. */
    public static void refreshAdjacentCables(Level level, BlockPos changedPos) {
        if (level.isClientSide()) return;
        level.invalidateCapabilities(changedPos);
        for (Direction dir : Direction.values()) {
            BlockPos adjPos = changedPos.relative(dir);
            BlockState adjState = level.getBlockState(adjPos);
            if (adjState.getBlock() instanceof EnergyCableBlock cable) {
                BlockState updated = cable.computeConnections(level, adjPos, adjState);
                if (!updated.equals(adjState)) {
                    level.setBlock(adjPos, updated, 3);
                }
            }
        }
    }

    private BlockState computeConnections(LevelAccessor level, BlockPos pos, BlockState state) {
        for (Direction dir : Direction.values()) {
            state = state.setValue(DIR_PROPS.get(dir), connectsTo(level, pos, dir));
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return computeConnections(context.getLevel(), context.getClickedPos(), defaultBlockState());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(DIR_PROPS.get(dir), connectsTo(level, pos, dir));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean moved) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, moved);
        if (!level.isClientSide()) {
            BlockState updated = computeConnections(level, pos, state);
            if (!updated.equals(state)) {
                level.setBlock(pos, updated, 3);
            }
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnergyCableBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, IndustryRegistry.ENERGY_CABLE_BE.get(), EnergyCableBlockEntity::serverTick);
    }
}
