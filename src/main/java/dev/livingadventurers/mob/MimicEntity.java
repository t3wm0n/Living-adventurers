package dev.livingadventurers.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;

/** Passes for a block or chest until a player comes close or touches it. */
public class MimicEntity extends Monster implements GeoEntity {
    public enum Disguise {
        CHEST, GRASS, COBBLESTONE, PUMPKIN, SNOW, SANDSTONE;

        public String id() {
            return name().toLowerCase();
        }

        static Disguise byIndex(int index) {
            Disguise[] all = values();
            return all[Math.floorMod(index, all.length)];
        }
    }

    private static final EntityDataAccessor<Integer> DISGUISE = SynchedEntityData.defineId(MimicEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> REVEALED = SynchedEntityData.defineId(MimicEntity.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation DISGUISED = RawAnimation.begin().thenLoop("animation.mimic.disguised");
    private static final RawAnimation OPEN = RawAnimation.begin().thenLoop("animation.mimic.open");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.mimic.walk");
    private static final RawAnimation REVEAL = RawAnimation.begin().thenPlay("animation.mimic.reveal");
    private static final RawAnimation BITE = RawAnimation.begin().thenPlay("animation.mimic.bite");
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public MimicEntity(EntityType<? extends MimicEntity> type, Level level) {
        super(type, level);
        xpReward = 12;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.ATTACK_DAMAGE, 7.0D)
                .add(Attributes.ARMOR, 4.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.FOLLOW_RANGE, 16.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3D);
    }

    public static boolean canSpawn(EntityType<MimicEntity> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getBlockState(pos.below()).isValidSpawn(level, pos.below(), type) && random.nextInt(3) == 0;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0D, true));
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.5D));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DISGUISE, 0);
        builder.define(REVEALED, false);
    }

    public Disguise disguise() {
        return Disguise.byIndex(entityData.get(DISGUISE));
    }

    public void setDisguise(Disguise disguise) {
        entityData.set(DISGUISE, disguise.ordinal());
    }

    public boolean isRevealed() {
        return entityData.get(REVEALED);
    }

    private void reveal() {
        if (isRevealed()) return;
        entityData.set(REVEALED, true);
        triggerAnim("act", "reveal");
        playSound(SoundEvents.CHEST_OPEN, 1.0F, 0.6F);
    }

    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data) {
        BlockState below = level.getBlockState(blockPosition().below());
        Disguise pick;
        if (reason == MobSpawnType.STRUCTURE) pick = Disguise.CHEST;
        else if (below.is(Blocks.GRASS_BLOCK) || below.is(BlockTags.DIRT)) pick = Disguise.GRASS;
        else if (below.is(BlockTags.SAND)) pick = Disguise.SANDSTONE;
        else if (below.is(BlockTags.SNOW) || below.is(Blocks.SNOW_BLOCK) || below.is(Blocks.POWDER_SNOW)) pick = Disguise.SNOW;
        else pick = random.nextBoolean() ? Disguise.COBBLESTONE : Disguise.PUMPKIN;
        setDisguise(pick);
        if (reason == MobSpawnType.STRUCTURE) setPersistenceRequired();
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && !isRevealed() && tickCount % 5 == 0
                && level().getNearestPlayer(getX(), getY(), getZ(), 3.0D, true) != null) reveal();
    }

    @Override
    protected boolean isImmobile() {
        return !isRevealed() || super.isImmobile();
    }

    @Override
    public boolean isPushable() {
        return isRevealed() && super.isPushable();
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isRevealed()) {
            if (!level().isClientSide) reveal();
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && !isRevealed()) reveal();
        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        triggerAnim("act", "bite");
        return super.doHurtTarget(target);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WOOD_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.CHEST_CLOSE;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !isPersistenceRequired() && !isRevealed();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 3,
                state -> state.setAndContinue(!isRevealed() ? DISGUISED : state.isMoving() ? WALK : OPEN)));
        controllers.add(new AnimationController<>(this, "act", 2, state -> software.bernie.geckolib.animation.PlayState.STOP)
                .triggerableAnim("reveal", REVEAL).triggerableAnim("bite", BITE));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Disguise", entityData.get(DISGUISE));
        tag.putBoolean("Revealed", isRevealed());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DISGUISE, tag.getInt("Disguise"));
        entityData.set(REVEALED, tag.getBoolean("Revealed"));
    }
}
