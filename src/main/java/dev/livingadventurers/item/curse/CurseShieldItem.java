package dev.livingadventurers.item.curse;

import dev.livingadventurers.LivingAdventurers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

import java.util.List;

/** Blocking heals nearby players and knocks mobs back. Cursed: -8 max health while held. */
public class CurseShieldItem extends ShieldItem {
    private final boolean cleansed;

    public CurseShieldItem(Properties properties, boolean cleansed) {
        super(cleansed ? properties : properties.attributes(ItemAttributeModifiers.builder()
                .add(Attributes.MAX_HEALTH, new AttributeModifier(LivingAdventurers.id("cursed_shield_hp"), -8.0,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HAND).build()));
        this.cleansed = cleansed;
    }

    public static void onBlock(Player player, float blocked) {
        if (player.level().isClientSide() || blocked <= 0) return;
        double radius = 6.0;
        for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                e -> e != player && e.isAlive() && !(e instanceof Player) && !e.isAlliedTo(player))) {
            e.knockback(1.0, player.getX() - e.getX(), player.getZ() - e.getZ());
        }
        for (Player ally : player.level().getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(radius), LivingEntity::isAlive)) {
            ally.heal(blocked * 0.5F);
        }
        if (player.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.0, player.getZ(), 8, 0.5, 0.5, 0.5, 0.1);
        }
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BLOCK;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CurseTooltips.add(tooltip, cleansed ? "cleansed_shield_of_atonement" : "shield_of_atonement", 2, !cleansed);
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
