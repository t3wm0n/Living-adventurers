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

/** Slow, heavy bear: glacier slam and a line of ice spikes; every bite chills. */
public class FrostBearEntity extends ElementalBeast {
    private final Set<UUID> hit = new HashSet<>();
    private Vec3 dir = Vec3.ZERO;
    private Vec3 origin = Vec3.ZERO;

    public FrostBearEntity(EntityType<? extends FrostBearEntity> type, Level level) {
        super(type, level, 18.0D);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 100.0D).add(Attributes.ATTACK_DAMAGE, 18.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.24D).add(Attributes.FOLLOW_RANGE, 28.0D).add(Attributes.ARMOR, 10.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9D);
    }

    @Override
    protected Element element() {
        return Element.FROST;
    }

    @Override
    protected String prefix() {
        return "frost_bear";
    }

    @Override
    protected int abilityCount() {
        return 2;
    }

    @Override
    protected String abilityName(int id) {
        return id == 0 ? "slam" : "shards";
    }

    @Override
    protected int abilityLength(int id) {
        return id == 0 ? 30 : 36;
    }

    @Override
    protected String[] spells() {
        return new String[]{"wizards:frostbolt", "wizards:frost_lance", "wizards:frost_nova", "wizards:frost_blizzard", "wizards:frost_spikes", "mrpg_lib:glacial_splitter"};
    }

    @Override
    protected boolean replacedBySpells(int id) {
        return id == 1;
    }

    @Override
    protected boolean abilityUsable(int id, LivingEntity target, double distance) {
        return id == 0 ? distance <= 6.5 : distance >= 4 && distance <= 18;
    }

    private void chill(LivingEntity e, int seconds) {
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, seconds * 20, 1), this);
        e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze() + 60, e.getTicksFrozen() + seconds * 40));
    }

    @Override
    protected void abilityTick(ServerLevel level, LivingEntity target, int id, int t) {
        if (id == 0) {
            if (t < 23 && t % 3 == 0) ring(level, position(), 5.5);
            if (t == 23) {
                level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 0.5, getZ(), 60, 2.5, 0.3, 2.5, 0.1);
                level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 6, 2.0, 0.2, 2.0, 0);
                playSound(SoundEvents.IRON_GOLEM_ATTACK, 2.0F, 0.5F);
                for (ServerPlayer p : players(level, position(), 5.5)) {
                    strike(p, 18.0F);
                    chill(p, 4);
                    p.push(0.0, 0.6, 0.0);
                    p.hurtMarked = true;
                }
            }
            return;
        }
        if (t == 1) {
            dir = flatToward(target);
            origin = position();
            hit.clear();
        }
        getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (t < 20) {
            if (t % 4 == 0) line(level, origin, dir, 14);
        } else if (t <= 34) {
            int i = t - 19;
            Vec3 p = origin.add(dir.scale(i));
            level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y + 0.8, p.z, 14, 0.3, 0.7, 0.3, 0.02);
            level.sendParticles(ParticleTypes.CLOUD, p.x, p.y + 0.3, p.z, 3, 0.2, 0.2, 0.2, 0.02);
            for (ServerPlayer pl : players(level, p, 1.5)) {
                if (!hit.add(pl.getUUID())) continue;
                strike(pl, 14.0F);
                chill(pl, 3);
            }
        }
    }

    @Override
    protected void onBite(LivingEntity target) {
        chill(target, 3);
    }
}
