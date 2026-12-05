package dev.livingadventurers.mob;

import dev.livingadventurers.compat.spellengine.SpellEngineCompat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;

/** Hooded skeleton caster; the robe colour tells the school of its bolts. */
public class SkeletonMageEntity extends Monster implements GeoEntity {
    public enum School {
        FIRE, FROST, ARCANE, LIGHTNING, SOUL;

        public String id() {
            return name().toLowerCase();
        }

        static School byIndex(int index) {
            School[] all = values();
            return all[Math.floorMod(index, all.length)];
        }
    }

    private static final EntityDataAccessor<Integer> SCHOOL = SynchedEntityData.defineId(SkeletonMageEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.skeleton_mage.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.skeleton_mage.walk");
    private static final RawAnimation CAST = RawAnimation.begin().thenPlay("animation.skeleton_mage.cast");
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private int castCooldown = 40;

    public SkeletonMageEntity(EntityType<? extends SkeletonMageEntity> type, Level level) {
        super(type, level);
        xpReward = 18;
        entityData.set(SCHOOL, random.nextInt(School.values().length));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0D)
                .add(Attributes.ATTACK_DAMAGE, 3.0D)
                .add(Attributes.ARMOR, 2.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.24D)
                .add(Attributes.FOLLOW_RANGE, 28.0D);
    }

    public School school() {
        return School.byIndex(entityData.get(SCHOOL));
    }

    public void setSchool(School school) {
        entityData.set(SCHOOL, school.ordinal());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SCHOOL, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new CastGoal(this));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 6.0F, 1.0D, 1.3D));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.6D));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 12.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (castCooldown > 0) castCooldown--;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SKELETON_DEATH;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4, state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
        controllers.add(new AnimationController<>(this, "act", 2, state -> PlayState.STOP).triggerableAnim("cast", CAST));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("School", entityData.get(SCHOOL));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("School")) entityData.set(SCHOOL, tag.getInt("School"));
    }

    private static final class CastGoal extends Goal {
        private final SkeletonMageEntity mage;
        private int windup;

        CastGoal(SkeletonMageEntity mage) {
            this.mage = mage;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mage.getTarget();
            if (target == null || !target.isAlive() || mage.castCooldown > 0) return false;
            double distance = mage.distanceTo(target);
            return distance >= 3.0D && distance <= 20.0D && mage.hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            return windup < 20 && mage.getTarget() != null && mage.getTarget().isAlive();
        }

        @Override
        public void start() {
            windup = 0;
            mage.getNavigation().stop();
            mage.triggerAnim("act", "cast");
        }

        @Override
        public void tick() {
            LivingEntity target = mage.getTarget();
            if (target == null) return;
            mage.getLookControl().setLookAt(target, 40.0F, 40.0F);
            if (++windup == 14) {
                float damage = 6.0F + mage.level().getDifficulty().getId();
                SpellEngineCompat.bolt(mage, target, mage.school().id(), damage);
            }
        }

        @Override
        public void stop() {
            mage.castCooldown = 50 + mage.random.nextInt(40);
        }
    }
}
