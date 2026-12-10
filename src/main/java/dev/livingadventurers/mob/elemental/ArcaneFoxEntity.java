package dev.livingadventurers.mob.elemental;

import dev.livingadventurers.compat.spellengine.SpellEngineCompat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Blinks behind its prey, calls rune bursts, and fires arcane missiles. */
public class ArcaneFoxEntity extends ElementalBeast {
    private final List<Vec3> marks = new ArrayList<>();
    private int reveal;
    private int blinkCooldown;

    public ArcaneFoxEntity(EntityType<? extends ArcaneFoxEntity> type, Level level) {
        super(type, level, 12.0D);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 100.0D).add(Attributes.ATTACK_DAMAGE, 12.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.34D).add(Attributes.FOLLOW_RANGE, 32.0D).add(Attributes.ARMOR, 3.0D);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && blinkCooldown <= 0 && isAlive() && source.getEntity() instanceof LivingEntity attacker
                && attacker.isAlive() && !(attacker instanceof ElementalBeast)) {
            blinkBehind(attacker);
        }
        return hurt;
    }

    private void blinkBehind(LivingEntity attacker) {
        Vec3 back = attacker.getLookAngle().multiply(1, 0, 1);
        back = back.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : back.normalize().scale(-2.5);
        for (int i = 0; i < 4; i++) {
            Vec3 spot = attacker.position().add(i == 0 ? back : back.yRot((float) (i * Math.PI / 2.0)));
            if (!level().noCollision(this, getBoundingBox().move(spot.subtract(position())))) continue;
            ((ServerLevel) level()).sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 0.8, getZ(), 25, 0.4, 0.6, 0.4, 0.2);
            moveTo(spot.x, spot.y, spot.z, attacker.getYRot() + 180.0F, 0.0F);
            getNavigation().stop();
            setTarget(attacker);
            blinkCooldown = 30;
            playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.4F);
            ((ServerLevel) level()).sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 0.8, getZ(), 25, 0.4, 0.6, 0.4, 0.2);
            return;
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (blinkCooldown > 0) blinkCooldown--;
        if (reveal > 0) reveal--;
        if (getHealth() < getMaxHealth() * 0.5F && reveal <= 0) {
            if (tickCount % 10 == 0 || !hasEffect(MobEffects.INVISIBILITY)) {
                addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 30, 0, false, false));
            }
        } else if (reveal > 0 && hasEffect(MobEffects.INVISIBILITY)) {
            removeEffect(MobEffects.INVISIBILITY);
        }
    }

    @Override
    protected void onBite(LivingEntity target) {
        reveal = 30;
    }

    @Override
    protected Element element() {
        return Element.ARCANE;
    }

    @Override
    protected String prefix() {
        return "arcane_fox";
    }

    @Override
    protected int abilityCount() {
        return 3;
    }

    @Override
    protected String abilityName(int id) {
        return switch (id) {
            case 0 -> "blink";
            case 1 -> "runes";
            default -> "missile";
        };
    }

    @Override
    protected int abilityLength(int id) {
        return id == 0 ? 32 : id == 1 ? 36 : 30;
    }

    @Override
    protected String[] spells() {
        return new String[]{"wizards:arcane_missile", "wizards:arcane_blast", "wizards:arcane_beam", "wizards:arcane_barrage", "wizards:arcane_explosion"};
    }

    @Override
    protected boolean replacedBySpells(int id) {
        return id == 2;
    }

    @Override
    protected boolean abilityUsable(int id, LivingEntity target, double distance) {
        return switch (id) {
            case 0 -> distance >= 4;
            case 1 -> distance <= 26;
            default -> distance >= 5 && distance <= 20 && hasLineOfSight(target);
        };
    }

    @Override
    protected void abilityTick(ServerLevel level, LivingEntity target, int id, int t) {
        getLookControl().setLookAt(target, 40.0F, 40.0F);
        reveal = 30;
        if (id == 0) {
            if (t == 1) level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 0.8, getZ(), 40, 0.4, 0.6, 0.4, 0.2);
            if (t == 10) {
                Vec3 look = target.getLookAngle().multiply(1, 0, 1).normalize();
                Vec3 to = target.position().subtract(look.scale(3.0));
                if (level.noCollision(this, getBoundingBox().move(to.subtract(position())))) {
                    moveTo(to.x, to.y, to.z, getYRot(), 0.0F);
                    getNavigation().stop();
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 0.8, getZ(), 40, 0.4, 0.6, 0.4, 0.2);
                }
            }
            if (t >= 12 && t < 20 && t % 3 == 0) ring(level, position(), 3.5);
            if (t == 20) {
                level.sendParticles(ParticleTypes.WITCH, getX(), getY() + 0.5, getZ(), 40, 1.5, 0.3, 1.5, 0.1);
                playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.4F);
                for (ServerPlayer p : players(level, position(), 3.5)) {
                    strike(p, 13.0F);
                    p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), this);
                }
            }
        } else if (id == 1) {
            if (t == 1) {
                marks.clear();
                for (ServerPlayer p : players(level, position(), 32)) marks.add(p.position());
                for (int i = 0; i < 3; i++) marks.add(position().add(random.nextInt(15) - 7, 0, random.nextInt(15) - 7));
            }
            if (t < 28 && t % 4 == 0) for (Vec3 m : marks) ring(level, m, 2.2);
            if (t == 28) {
                for (Vec3 m : marks) {
                    level.sendParticles(ParticleTypes.WITCH, m.x, m.y + 0.5, m.z, 30, 1.0, 0.3, 1.0, 0.1);
                    level.sendParticles(ParticleTypes.EXPLOSION, m.x, m.y + 0.5, m.z, 1, 0, 0, 0, 0);
                    for (ServerPlayer p : players(level, m, 2.2)) strike(p, 12.0F);
                }
                playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0F, 0.6F);
            }
        } else if (t == 9 || t == 14 || t == 19) {
            SpellEngineCompat.bolt(this, target, "arcane", dmg(7.0F));
        }
    }
}
