package dev.livingadventurers.item;

import dev.livingadventurers.ModRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** A full eternal set acts as a totem of undying once per 30 minutes of real time. */
public final class EternalEvents {
    private static final long COOLDOWN_MS = 30L * 60L * 1000L;

    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!(player.getItemBySlot(slot).getItem() instanceof EternalArmor)) return;
        }
        long now = System.currentTimeMillis();
        if (now < player.getData(ModRegistry.TOTEM_READY)) return;
        player.setData(ModRegistry.TOTEM_READY, now + COOLDOWN_MS);
        event.setCanceled(true);
        dev.livingadventurers.guild.QuestManager.totemUsed(player);
        player.setHealth(1.0F);
        player.removeAllEffects();
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
        player.level().broadcastEntityEvent(player, (byte) 35);
        player.displayClientMessage(Component.translatable("item.livingadventurers.eternal.totem"), true);
    }

    private EternalEvents() {}
}
