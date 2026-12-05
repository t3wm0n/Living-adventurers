package dev.livingadventurers.guild;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A stash buried in the ground: a journey clue or a rumored cache. Opened by right click. */
public class HiddenCacheBlock extends Block {
    public static final MapCodec<HiddenCacheBlock> CODEC = simpleCodec(HiddenCacheBlock::new);

    public HiddenCacheBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) JourneyManager.useCache(serverPlayer, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
