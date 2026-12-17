package dev.livingadventurers.industry.reactor;

import com.mojang.serialization.MapCodec;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.industry.energy.IWrenchable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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

/** Holds a single Singularity Core inside the 5x5x5 chamber of the Singularity Reactor. */
public class SingularityStabilizerBlock extends BaseEntityBlock implements IWrenchable {
    public static final MapCodec<SingularityStabilizerBlock> CODEC = simpleCodec(SingularityStabilizerBlock::new);
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public SingularityStabilizerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SingularityStabilizerBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.is(ModRegistry.SINGULARITY_CORE.get())
                && level.getBlockEntity(pos) instanceof SingularityStabilizerBlockEntity be && !be.hasCore()) {
            if (!level.isClientSide()) {
                be.insertCore();
                if (!player.isCreative()) stack.shrink(1);
                level.playSound(null, pos, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, 0.8F, 1.25F);
                player.displayClientMessage(Component.translatable("msg.livingadventurers.reactor.core_loaded")
                        .withStyle(ChatFormatting.LIGHT_PURPLE), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof SingularityStabilizerBlockEntity be && be.hasCore()) {
            if (!level.isClientSide()) {
                if (player.isShiftKeyDown()) {
                    be.removeCore();
                    ItemStack core = new ItemStack(ModRegistry.SINGULARITY_CORE.get());
                    if (!player.getInventory().add(core)) player.drop(core, false);
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 1.0F);
                } else {
                    int pct = Math.round(be.lifeFraction() * 100.0F);
                    player.displayClientMessage(Component.translatable("msg.livingadventurers.reactor.core_integrity", pct)
                            .withStyle(ChatFormatting.AQUA), true);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SingularityStabilizerBlockEntity be && be.hasCore()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    new ItemStack(ModRegistry.SINGULARITY_CORE.get()));
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
