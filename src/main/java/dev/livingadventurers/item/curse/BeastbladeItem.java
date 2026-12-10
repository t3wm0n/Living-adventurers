package dev.livingadventurers.item.curse;

import dev.livingadventurers.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** Hold use to charge. Cursed: each charge costs health and the hit causes hunger. Cleansed: charging is free. */
public class BeastbladeItem extends SwordItem {
    private final boolean cleansed;

    public BeastbladeItem(Tier tier, Properties properties, boolean cleansed) {
        super(tier, properties);
        this.cleansed = cleansed;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (level.isClientSide() || !(entity instanceof Player player) || remaining % 20 != 0) return;
        int charge = stack.getOrDefault(ModRegistry.CHARGE_LEVEL.get(), 0);
        if (charge >= 10) return;
        if (cleansed) {
            stack.set(ModRegistry.CHARGE_LEVEL.get(), charge + 1);
        } else if (player.getHealth() > 2.0F) {
            player.hurt(level.damageSources().magic(), 2.0F);
            stack.set(ModRegistry.CHARGE_LEVEL.get(), charge + 1);
        } else {
            player.stopUsingItem();
        }
    }

    private float perCharge() {
        return cleansed ? 3.0F : 3.5F;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.level().isClientSide() && attacker instanceof Player player) {
            int charge = stack.getOrDefault(ModRegistry.CHARGE_LEVEL.get(), 0);
            if (charge > 0) {
                target.invulnerableTime = 0;
                target.hurt(attacker.level().damageSources().playerAttack(player), charge * perCharge());
                if (!cleansed) player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 2));
                stack.set(ModRegistry.CHARGE_LEVEL.get(), 0);
            }
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CurseTooltips.add(tooltip, cleansed ? "cleansed_beastblade" : "beastblade", 1, !cleansed);
        tooltip.add(Component.empty());
        int charge = stack.getOrDefault(ModRegistry.CHARGE_LEVEL.get(), 0);
        if (charge > 0) {
            tooltip.add(Component.translatable("tooltip.livingadventurers.beastblade.charge", charge)
                    .withStyle(cleansed ? ChatFormatting.AQUA : ChatFormatting.RED, ChatFormatting.BOLD));
            tooltip.add(Component.translatable("tooltip.livingadventurers.beastblade.extra_damage", charge * perCharge())
                    .withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatable(cleansed ? "tooltip.livingadventurers.beastblade.hold_clean"
                    : "tooltip.livingadventurers.beastblade.hold_right_click").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
