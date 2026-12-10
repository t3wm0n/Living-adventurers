package dev.livingadventurers.alchemy;

import dev.livingadventurers.ModRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

public final class GrannyEffects {
    public static class Marker extends MobEffect {
        public Marker(int color) {
            super(MobEffectCategory.BENEFICIAL, color);
        }
    }

    public static void onApplicable(MobEffectEvent.Applicable event) {
        if (event.getEntity().hasEffect(ModRegistry.GRANNY_IMMUNITY)
                && event.getEffectInstance().getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    public static void onDamage(LivingIncomingDamageEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level) || !entity.hasEffect(ModRegistry.GRANNY_WARD) || event.getSource().getEntity() == null) return;
        int hits = entity.getPersistentData().getInt("granny_hits") + 1;
        if (hits >= 2) {
            hits = 0;
            event.setCanceled(true);
            level.playSound(null, entity.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.4F);
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, entity.getX(), entity.getY() + 1.0, entity.getZ(), 15, 0.4, 0.6, 0.4, 0.1);
        }
        entity.getPersistentData().putInt("granny_hits", hits);
    }

    private GrannyEffects() {}
}
