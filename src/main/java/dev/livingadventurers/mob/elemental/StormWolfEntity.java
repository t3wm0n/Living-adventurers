package dev.livingadventurers.mob.elemental;

import dev.livingadventurers.compat.spellengine.SpellEngineCompat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Lightning dash, thunder howl with delayed strikes, and sparks from range. */
public class StormWolfEntity extends ElementalBeast {
    private final Set<UUID> hit = new HashSet<>();
    private final List<Vec3> marks = new ArrayList<>();
    private Vec3 dir = Vec3.ZERO;

    public StormWolfEntity(EntityType<? extends StormWolfEntity> type, Level level) {
        super(type, level, 14.0D);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 100.0D).add(Attributes.ATTACK_DAMAGE, 14.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.32D).add(Attributes.FOLLOW_RANGE, 32.0D).add(Attributes.ARMOR, 4.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5D);
    }

    @Override
    protected Element element() {
        return Element.STORM;
    }

    @Override
    protected String prefix() {
        return "storm_wolf";
    }

    @Override
    protected int abilityCount() {
        return 3;
    }

    @Override
    protected String abilityName(int id) {
        return switch (id) {
            case 0 -> "dash";
            case 1 -> "howl";
            default -> "spark";
        };
    }

    @Override
    protected int abilityLength(int id) {
        return id == 0 ? 32 : id == 1 ? 36 : 20;
    }

    @Override
    protected boolean abilityUsable(int id, LivingEntity target, double distance) {
        return switch (id) {
            case 0 -> distance >= 5 && distance <= 16;
            case 1 -> distance <= 24;
            default -> distance >= 7 && distance <= 22 && hasLineOfSight(target);
        };
    }

    @Override
    protected void abilityTick(ServerLevel level, LivingEntity target, int id, int t) {
        if (id == 0) {
            if (t == 1) {
                dir = flatToward(target);
                hit.clear();
            }
            if (t <= 20) {
                if (t % 4 == 0) line(level, position(), dir, 12);
            } else if (t <= 30) {
                setDeltaMovement(dir.x * 1.2, getDeltaMovement().y, dir.z * 1.2);
                hurtMarked = true;
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.8, getZ(), 6, 0.4, 0.4, 0.4, 0.1);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.2), e -> e != this && !(e instanceof ElementalBeast))) {
                    if (e instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator())) continue;
                    if (hit.add(e.getUUID())) strike(e, 15.0F);
                }
            }
        } else if (id == 1) {
            if (t == 1) {
                marks.clear();
                for (net.minecraft.server.level.ServerPlayer p : players(level, position(), 32)) marks.add(p.position());
                for (int i = 0; i < 3; i++) marks.add(position().add(random.nextInt(15) - 7, 0, random.nextInt(15) - 7));
            }
            if (t < 28 && t % 4 == 0) for (Vec3 m : marks) ring(level, m, 2.2);
            if (t == 28) {
                for (Vec3 m : marks) {
                    LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                    if (bolt != null) {
                        bolt.moveTo(m.x, m.y, m.z);
                        bolt.setVisualOnly(true);
                        level.addFreshEntity(bolt);
                    }
                    for (net.minecraft.server.level.ServerPlayer p : players(level, m, 2.5)) strike(p, 16.0F);
                }
            }
        } else if (t == 8 || t == 14) {
            SpellEngineCompat.bolt(this, target, "lightning", dmg(8.0F));
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !source.is(DamageTypeTags.IS_LIGHTNING) && super.hurt(source, amount);
    }
}
