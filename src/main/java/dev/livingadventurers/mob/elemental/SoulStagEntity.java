package dev.livingadventurers.mob.elemental;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Drains life through a soul beam, charges with antlers that wither, and wails to blind. */
public class SoulStagEntity extends ElementalBeast {
    private final Set<UUID> hit = new HashSet<>();
    private Vec3 dir = Vec3.ZERO;

    public SoulStagEntity(EntityType<? extends SoulStagEntity> type, Level level) {
        super(type, level, 15.0D);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 100.0D).add(Attributes.ATTACK_DAMAGE, 15.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D).add(Attributes.FOLLOW_RANGE, 32.0D).add(Attributes.ARMOR, 4.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4D);
    }

    @Override
    protected Element element() {
        return Element.SOUL;
    }

    @Override
    protected String prefix() {
        return "soul_stag";
    }

    @Override
    protected int abilityCount() {
        return 3;
    }

    @Override
    protected String abilityName(int id) {
        return switch (id) {
            case 0 -> "drain";
            case 1 -> "charge";
            default -> "wail";
        };
    }

    @Override
    protected int abilityLength(int id) {
        return id == 0 ? 48 : id == 1 ? 34 : 32;
    }

    @Override
    protected String[] spells() {
        return new String[]{"mrpg_lib:cursed_wither_bolt", "archers:spirit_wolf", "mrpg_lib:wither_pulse_melee", "mrpg_lib:wither_shield"};
    }

    @Override
    protected boolean replacedBySpells(int id) {
        return id == 0;
    }

    @Override
    protected boolean abilityUsable(int id, LivingEntity target, double distance) {
        return switch (id) {
            case 0 -> distance >= 4 && distance <= 14 && hasLineOfSight(target);
            case 1 -> distance >= 6 && distance <= 16;
            default -> distance <= 10;
        };
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.WITHER) && super.canBeAffected(effect);
    }

    @Override
    protected void abilityTick(ServerLevel level, LivingEntity target, int id, int t) {
        getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (id == 0) {
            if (t < 8) {
                level.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY() + 1.0, target.getZ(), 4, 0.4, 0.6, 0.4, 0.02);
            } else if (t <= 40 && t % 8 == 0) {
                if (distanceTo(target) > 16 || !hasLineOfSight(target)) return;
                Vec3 from = target.getEyePosition();
                Vec3 delta = getEyePosition().subtract(from);
                for (int i = 0; i <= 14; i++) {
                    Vec3 p = from.add(delta.scale(i / 14.0));
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
                }
                if (target.hurt(damageSources().indirectMagic(this, this), dmg(6.0F))) heal(5.0F);
                playSound(SoundEvents.WITHER_SHOOT, 1.0F, 0.8F);
            }
        } else if (id == 1) {
            if (t == 1) {
                dir = flatToward(target);
                hit.clear();
            }
            if (t <= 18) {
                if (t % 4 == 0) line(level, position(), dir, 12);
            } else if (t <= 29) {
                setDeltaMovement(dir.x * 1.2, getDeltaMovement().y, dir.z * 1.2);
                hurtMarked = true;
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.0, getZ(), 6, 0.4, 0.6, 0.4, 0.02);
                for (ServerPlayer p : players(level, position(), 2.2)) {
                    if (!hit.add(p.getUUID())) continue;
                    strike(p, 16.0F);
                    p.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1), this);
                }
            }
        } else {
            if (t <= 22 && t % 2 == 0) ring(level, position(), t * 0.45);
            if (t == 22) {
                playSound(SoundEvents.WARDEN_ROAR, 1.5F, 1.2F);
                for (ServerPlayer p : players(level, position(), 10.0)) {
                    strike(p, 8.0F);
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0), this);
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
                }
            }
        }
    }
}
