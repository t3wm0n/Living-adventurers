package dev.livingadventurers.industry;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Heavy blacksmith's hammer used strictly for manual offhand crushing (no crafting-table shortcuts).
 * Hold the hammer in the main hand and raw ore / ingot / coal / quartz in the offhand, then hold RMB for 3 seconds.
 */
public class SmithingHammerItem extends Item {
    public static final int DEFAULT_DURATION = 60;

    public SmithingHammerItem(Properties properties) {
        super(properties.durability(250));
    }

    private static Optional<HammerCrushingRecipe> findRecipe(Level level, ItemStack offhand) {
        if (offhand.isEmpty()) return Optional.empty();
        return level.getRecipeManager()
                .getRecipeFor(IndustryRegistry.HAMMER_CRUSHING.get(), new SingleRecipeInput(offhand), level)
                .map(RecipeHolder::value);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        if (entity instanceof Player player) {
            return findRecipe(entity.level(), player.getOffhandItem())
                    .map(HammerCrushingRecipe::ticks)
                    .orElse(DEFAULT_DURATION);
        }
        return DEFAULT_DURATION;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        ItemStack offhand = player.getOffhandItem();
        if (findRecipe(level, offhand).isEmpty()) {
            if (!level.isClientSide()) {
                player.displayClientMessage(Component.translatable("msg.livingadventurers.hammer.need_offhand")
                        .withStyle(ChatFormatting.YELLOW), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (!(entity instanceof Player player)) return;
        ItemStack offhand = player.getOffhandItem();
        Optional<HammerCrushingRecipe> opt = findRecipe(level, offhand);
        if (opt.isEmpty()) {
            player.stopUsingItem();
            return;
        }
        int total = Math.max(20, opt.get().ticks());
        int elapsed = total - remainingUseDuration;
        if (elapsed <= 0) return;

        int step = Math.max(10, total / 4);
        if (elapsed % step == 0) {
            if (level instanceof ServerLevel sl) {
                int hitIndex = Math.min(4, elapsed / step);
                float pitch = 0.90F + hitIndex * 0.08F;
                sl.playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35F, pitch);
                Vec3 look = player.getLookAngle();
                Vec3 fx = player.getEyePosition().add(look.scale(0.95)).add(0.0, -0.25, 0.0);
                sl.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, offhand), fx.x, fx.y, fx.z, 7, 0.14, 0.12, 0.14, 0.07);
                sl.sendParticles(ParticleTypes.CRIT, fx.x, fx.y, fx.z, 4, 0.12, 0.10, 0.12, 0.06);
            }
            player.swing(InteractionHand.MAIN_HAND, true);
        }

        if (!level.isClientSide() && elapsed % 4 == 0) {
            int pct = Math.min(100, elapsed * 100 / total);
            int filled = pct / 10;
            String bar = "|".repeat(filled) + ".".repeat(10 - filled);
            player.displayClientMessage(Component.translatable("msg.livingadventurers.hammer.progress", bar, pct)
                    .withStyle(ChatFormatting.GOLD), true);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof Player player) || level.isClientSide()) return stack;
        ItemStack offhand = player.getOffhandItem();
        Optional<HammerCrushingRecipe> opt = findRecipe(level, offhand);
        if (opt.isEmpty()) return stack;

        HammerCrushingRecipe recipe = opt.get();
        ItemStack out = recipe.result().copy();
        boolean bonus = recipe.bonusChance() > 0.0F && level.random.nextFloat() < recipe.bonusChance();
        if (bonus) {
            out.grow(1);
        }

        offhand.shrink(1);
        if (!player.getInventory().add(out)) {
            player.drop(out, false);
        }
        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);

        if (level instanceof ServerLevel sl) {
            sl.playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.65F, 1.15F);
            Vec3 fx = player.getEyePosition().add(player.getLookAngle().scale(0.95)).add(0.0, -0.2, 0.0);
            sl.sendParticles(ParticleTypes.FLAME, fx.x, fx.y, fx.z, 6, 0.15, 0.1, 0.15, 0.03);
            if (bonus) {
                sl.sendParticles(ParticleTypes.ENCHANT, fx.x, fx.y + 0.2, fx.z, 14, 0.3, 0.2, 0.3, 0.4);
                player.displayClientMessage(Component.translatable("msg.livingadventurers.hammer.bonus", out.getHoverName())
                        .withStyle(ChatFormatting.AQUA), true);
            } else {
                player.displayClientMessage(Component.translatable("msg.livingadventurers.hammer.done", out.getHoverName())
                        .withStyle(ChatFormatting.GREEN), true);
            }
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.livingadventurers.smithing_hammer.1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.livingadventurers.smithing_hammer.2").withStyle(ChatFormatting.AQUA));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
