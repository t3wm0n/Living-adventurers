package dev.livingadventurers.mob;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;

/** An adventurer driven mad by black magestones: slow on foot, deadly in a leap. */
public class MadAdventurerEntity extends Monster implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.mad_adventurer.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.mad_adventurer.walk");
    private static final RawAnimation SWIPE = RawAnimation.begin().thenPlay("animation.mad_adventurer.swipe");
    private static final RawAnimation LEAP = RawAnimation.begin().thenPlay("animation.mad_adventurer.leap");
    private static final RawAnimation HEADBUTT = RawAnimation.begin().thenPlay("animation.mad_adventurer.headbutt");
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private int leapCooldown = 40;
    private boolean leaping;
    private int headCooldown = 30;

    public MadAdventurerEntity(EntityType<? extends MadAdventurerEntity> type, Level level) {
        super(type, level);
        xpReward = 25;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60.0D)
                .add(Attributes.ATTACK_DAMAGE, 9.0D)
                .add(Attributes.ARMOR, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.18D)
                .add(Attributes.FOLLOW_RANGE, 28.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.2D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LeapGoal(this));
        goalSelector.addGoal(1, new HeadbuttGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0D, false));
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.5D));
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 10.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (leapCooldown > 0) leapCooldown--;
        if (headCooldown > 0) headCooldown--;
        if (!level().isClientSide && tickCount % 10 == 0) {
            for (ServerPlayer p : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(8.0D, 3.0D, 8.0D),
                    pl -> !pl.isCreative() && !pl.isSpectator())) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, true, true), this);
            }
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!leaping) triggerAnim("act", "swipe");
        return super.doHurtTarget(target);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.PILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PILLAGER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5, state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
        controllers.add(new AnimationController<>(this, "act", 2, state -> PlayState.STOP)
                .triggerableAnim("swipe", SWIPE).triggerableAnim("leap", LEAP).triggerableAnim("headbutt", HEADBUTT));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    private static final class LeapGoal extends Goal {
        private final MadAdventurerEntity mob;
        private int windup;
        private int air;
        private boolean airborne;
        private boolean hit;
        private boolean done;

        LeapGoal(MadAdventurerEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            if (target == null || !target.isAlive() || !mob.onGround() || mob.leapCooldown > 0) return false;
            double distance = mob.distanceTo(target);
            return distance >= 4.0D && distance <= 14.0D && mob.hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            return !done && mob.getTarget() != null && mob.getTarget().isAlive();
        }

        @Override
        public void start() {
            windup = 0;
            air = 0;
            airborne = false;
            hit = false;
            done = false;
            mob.leaping = true;
            mob.getNavigation().stop();
            mob.triggerAnim("act", "leap");
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target == null) {
                done = true;
                return;
            }
            mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (!airborne) {
                mob.getNavigation().stop();
                if (++windup >= 11) {
                    Vec3 flat = new Vec3(target.getX() - mob.getX(), 0.0D, target.getZ() - mob.getZ());
                    double distance = flat.length();
                    Vec3 dir = flat.normalize();
                    double speed = Math.min(1.3D, 0.35D + distance * 0.09D);
                    mob.setDeltaMovement(dir.x * speed, 0.55D, dir.z * speed);
                    mob.hurtMarked = true;
                    airborne = true;
                }
                return;
            }
            air++;
            if (!hit && mob.distanceToSqr(target) < 2.6D) {
                mob.doHurtTarget(target);
                hit = true;
            }
            if ((air > 5 && mob.onGround()) || air > 50) done = true;
        }

        @Override
        public void stop() {
            mob.leaping = false;
            mob.leapCooldown = 60 + mob.random.nextInt(40);
        }
    }

    private static final class HeadbuttGoal extends Goal {
        private final MadAdventurerEntity mob;
        private int tick;

        HeadbuttGoal(MadAdventurerEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            return target != null && target.isAlive() && !mob.leaping && mob.headCooldown <= 0
                    && mob.distanceToSqr(target) <= 6.25D && mob.hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            return tick < 14 && mob.getTarget() != null && mob.getTarget().isAlive();
        }

        @Override
        public void start() {
            tick = 0;
            mob.getNavigation().stop();
            mob.triggerAnim("act", "headbutt");
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target == null) return;
            mob.getLookControl().setLookAt(target, 40.0F, 40.0F);
            if (++tick == 6 && mob.distanceToSqr(target) <= 9.0D) {
                target.hurt(mob.damageSources().mobAttack(mob), (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.4F);
                target.knockback(0.9D, mob.getX() - target.getX(), mob.getZ() - target.getZ());
                mob.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.7F);
            }
        }

        @Override
        public void stop() {
            mob.headCooldown = 50 + mob.random.nextInt(40);
        }
    }
}
