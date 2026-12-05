package dev.livingadventurers.guild;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The stone at a journey site: inspected for lore, or offered an item to solve its riddle. */
public class InscribedStoneBlock extends Block {
    public static final MapCodec<InscribedStoneBlock> CODEC = simpleCodec(InscribedStoneBlock::new);

    public InscribedStoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) JourneyManager.useStone(serverPlayer, pos, stack);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) JourneyManager.useStone(serverPlayer, pos, ItemStack.EMPTY);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
