package dev.livingadventurers.entity;

import dev.livingadventurers.core.AdventurerRank;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Passive abilities of the support styles: priests heal, paladins ward, bards sing. */
public final class StyleAbilities {
    private static final double RANGE = 14.0D;

    /** Called once a second. Returns the cooldown (in seconds) until the next use. */
    public static int tick(AdventurerEntity self, int cooldown) {
        if (cooldown > 0) return cooldown - 1;
        if (!(self.level() instanceof ServerLevel level) || self.isDrinking()) return 0;
        AdventurerRank rank = self.rank();
        List<AdventurerEntity> allies = level.getEntitiesOfClass(AdventurerEntity.class, self.getBoundingBox().inflate(RANGE),
                a -> a.isAlive() && (a == self || self.isTeammate(a)));
        boolean fighting = self.getTarget() != null || allies.stream().anyMatch(a -> a.getTarget() != null);
        switch (self.style()) {
            case PRIEST -> {
                AdventurerEntity hurt = null;
                for (AdventurerEntity a : allies) {
                    if (a.getHealth() < a.getMaxHealth() * 0.75F && (hurt == null || a.getHealth() / a.getMaxHealth() < hurt.getHealth() / hurt.getMaxHealth())) hurt = a;
                }
                if (hurt == null) return 0;
                hurt.heal(hurt.getMaxHealth() * (0.12F + rank.ordinal() * 0.015F));
                beam(level, self, hurt, ParticleTypes.HEART);
                self.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                return 4;
            }
            case PALADIN -> {
                if (!fighting) return 0;
                for (AdventurerEntity a : allies) a.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 160, rank.atLeast(AdventurerRank.A) ? 1 : 0));
                level.sendParticles(ParticleTypes.GLOW, self.getX(), self.getY() + 1, self.getZ(), 16, 1.5, 0.6, 1.5, 0.02);
                self.playSound(SoundEvents.ANVIL_PLACE, 0.6F, 1.4F);
                return 12;
            }
            case BARD -> {
                if (!fighting) return 0;
                // Songs alternate: a battle hymn, then a quick march, then a soothing tune.
                int song = self.getRandom().nextInt(3);
                for (AdventurerEntity a : allies) {
                    a.addEffect(switch (song) {
                        case 0 -> new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 0);
                        case 1 -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0);
                        default -> new MobEffectInstance(MobEffects.REGENERATION, 120, 0);
                    });
                }
                level.sendParticles(ParticleTypes.NOTE, self.getX(), self.getY() + 2.2, self.getZ(), 8, 1.0, 0.4, 1.0, 1.0);
                self.playSound(SoundEvents.NOTE_BLOCK_HARP.value(), 1.2F, 0.8F + song * 0.3F);
                return 10;
            }
            case BERSERKER -> {
                if (self.getTarget() == null || self.getHealth() > self.getMaxHealth() * 0.6F) return 0;
                self.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 140, rank.atLeast(AdventurerRank.A) ? 1 : 0));
                self.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 140, 0));
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, self.getX(), self.getY() + 2.0, self.getZ(), 6, 0.5, 0.3, 0.5, 0.0);
                self.playSound(SoundEvents.RAVAGER_ROAR, 0.6F, 1.4F);
                return 15;
            }
            case WITCHER -> {
                LivingEntity target = self.getTarget();
                if (target == null || self.distanceTo(target) > 7.0D) return 0;
                switch (self.getRandom().nextInt(3)) {
                    case 0 -> {
                        target.knockback(1.2D, self.getX() - target.getX(), self.getZ() - target.getZ());
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                        level.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY() + 1.0, target.getZ(), 14, 0.5, 0.5, 0.5, 0.1);
                    }
                    case 1 -> {
                        target.igniteForSeconds(5.0F);
                        level.sendParticles(ParticleTypes.FLAME, target.getX(), target.getY() + 1.0, target.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
                    }
                    default -> {
                        self.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1));
                        level.sendParticles(ParticleTypes.ENCHANT, self.getX(), self.getY() + 1.0, self.getZ(), 20, 0.5, 0.8, 0.5, 0.5);
                    }
                }
                self.playSound(SoundEvents.EVOKER_CAST_SPELL, 1.0F, 1.0F);
                return 8;
            }
            default -> {
                return 0;
            }
        }
    }

    private static void beam(ServerLevel level, LivingEntity from, LivingEntity to, ParticleOptions particle) {
        Vec3 start = from.getEyePosition();
        Vec3 delta = to.getEyePosition().subtract(start);
        for (int i = 1; i <= 10; i++) {
            Vec3 p = start.add(delta.scale(i / 10.0));
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
        }
        from.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.5F);
    }

    private StyleAbilities() {}
}
