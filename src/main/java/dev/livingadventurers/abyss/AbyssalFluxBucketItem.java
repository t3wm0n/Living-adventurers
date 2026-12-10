package dev.livingadventurers.abyss;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class AbyssalFluxBucketItem extends Item {
    public AbyssalFluxBucketItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        if (hit.getType() == HitResult.Type.MISS) return InteractionResultHolder.pass(stack);
        BlockPos target = level.getBlockState(hit.getBlockPos()).canBeReplaced() ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection());
        if (!level.getBlockState(target).canBeReplaced() || !level.isInWorldBounds(target) || !player.mayInteract(level, hit.getBlockPos())) {
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide) {
            level.setBlock(target, AbyssRegistry.ABYSSAL_FLUX.get().defaultBlockState().setValue(AbyssalFluxBlock.CHARGES, AbyssalFluxBlock.MAX_CHARGES), 3);
            level.playSound(null, target, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        ItemStack result = player.getAbilities().instabuild ? stack : new ItemStack(Items.BUCKET);
        return InteractionResultHolder.sidedSuccess(result, level.isClientSide);
    }
}
