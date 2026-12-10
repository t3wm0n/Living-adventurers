package dev.livingadventurers.dungeon;

import dev.livingadventurers.Config;
import dev.livingadventurers.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import javax.annotation.Nullable;

/**
 * Bone Demon. Ground phase: needle thrusts, bone throws, grabs and a bone shield.
 * Below half health it takes off and attacks from the air: dives, bone volleys and bones erupting
 * from marked ground areas (3 seconds of warning).
 */
public class BoneDemonEntity extends Monster implements GeoEntity {
    private enum Act { NONE, NEEDLE, THROW, GRAB, SHIELD, TAKEOFF, DIVE, SCREAM, SUMMON }

    private static final int GROUND = 0, SHIELD = 1, GRAB = 2, TAKEOFF = 3, FLY = 4, DIVE = 5;
    private static final String MINION_TAG = "bone_demon_minion";
    private static final int MAX_MINIONS = 10;
    private static final int ERUPT_DELAY = 60;
    private static final double ERUPT_RADIUS = 2.5;
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(BoneDemonEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.bone_demon.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.bone_demon.walk");
    private static final RawAnimation FLY_ANIM = RawAnimation.begin().thenLoop("animation.bone_demon.fly");
    private static final RawAnimation SHIELD_ANIM = RawAnimation.begin().thenPlayAndHold("animation.bone_demon.defense_shield");
    private static final RawAnimation GRAB_ANIM = RawAnimation.begin().thenPlayAndHold("animation.bone_demon.attack_grab_hold");
    private static final RawAnimation TAKEOFF_ANIM = RawAnimation.begin().thenPlayAndHold("animation.bone_demon.defense_wings_takeoff");
    private static final RawAnimation DIVE_ANIM = RawAnimation.begin().thenPlayAndHold("animation.bone_demon.fly_dive");
    private static final RawAnimation NEEDLE_ANIM = RawAnimation.begin().thenPlay("animation.bone_demon.attack_needle_thrust");
    private static final RawAnimation THROW_ANIM = RawAnimation.begin().thenPlay("animation.bone_demon.attack_bone_throw");
    private static final RawAnimation DEFLECT_ANIM = RawAnimation.begin().thenPlay("animation.bone_demon.deflect");
    private static final RawAnimation SCREAM_ANIM = RawAnimation.begin().thenPlay("animation.bone_demon.scream");

    private static final class Shot {
        Vec3 pos;
        final Vec3 vel;
        int age;

        Shot(Vec3 pos, Vec3 vel) {
            this.pos = pos;
            this.vel = vel;
        }
    }

    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.livingadventurers.bone_demon"),
            BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_6);
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final List<Shot> shots = new ArrayList<>();
    private final List<Vec3> marks = new ArrayList<>();
    private boolean phase2;
    private int quarter = 3;
    private boolean pendingSummon;
    private int deflectCd;
    private Act act = Act.NONE;
    private Act last = Act.NONE;
    private int actTick;
    private int cooldown = 60;
    private int shieldCd;
    private double orbit;
    private Vec3 diveDir = Vec3.ZERO;
    private boolean diveHit;
    @Nullable
    private LivingEntity grabbed;

    public BoneDemonEntity(EntityType<? extends BoneDemonEntity> type, Level level) {
        super(type, level);
        xpReward = 250;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Config.DUNGEON_BOSS_HEALTH.get() * 3.0D);
        setHealth(getMaxHealth());
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1350.0D)
                .add(Attributes.ATTACK_DAMAGE, 28.0D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.FOLLOW_RANGE, 48.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, GROUND);
    }

    public int poseState() {
        return entityData.get(STATE);
    }

    private void setPose(int value) {
        entityData.set(STATE, value);
    }

    public boolean isFlyingPhase() {
        return phase2;
    }

    // ---- animation ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5, state -> switch (poseState()) {
            case SHIELD -> state.setAndContinue(SHIELD_ANIM);
            case GRAB -> state.setAndContinue(GRAB_ANIM);
            case TAKEOFF -> state.setAndContinue(TAKEOFF_ANIM);
            case FLY -> state.setAndContinue(FLY_ANIM);
            case DIVE -> state.setAndContinue(DIVE_ANIM);
            default -> state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }));
        controllers.add(new AnimationController<>(this, "attack", 3, state -> PlayState.STOP)
                .triggerableAnim("needle", NEEDLE_ANIM).triggerableAnim("throw", THROW_ANIM)
                .triggerableAnim("scream", SCREAM_ANIM).triggerableAnim("deflect", DEFLECT_ANIM));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---- goals ----

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new Approach(this));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 16.0F) {
            @Override
            public boolean canUse() {
                return !phase2 && act == Act.NONE && super.canUse();
            }
        });
        goalSelector.addGoal(4, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !phase2 && act == Act.NONE && super.canUse();
            }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private static final class Approach extends Goal {
        private final BoneDemonEntity demon;

        Approach(BoneDemonEntity demon) {
            this.demon = demon;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = demon.getTarget();
            return t != null && t.isAlive() && !demon.phase2 && demon.act == Act.NONE;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            LivingEntity t = demon.getTarget();
            if (t == null) return;
            demon.getLookControl().setLookAt(t, 30.0F, 30.0F);
            if (demon.distanceToSqr(t) > 9.0D) demon.getNavigation().moveTo(t, 1.0D);
            else demon.getNavigation().stop();
        }
    }

    // ---- damage ----

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean bypass = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (!bypass && (source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile)) {
            if (source.getDirectEntity() instanceof Projectile p) deflect(p);
            else showDeflect();
            return false;
        }
        if (act == Act.TAKEOFF && !bypass) {
            playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.6F);
            return false;
        }
        if (poseState() == SHIELD && !bypass) {
            amount *= 0.15F;
            playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.7F);
            if (source.getEntity() instanceof LivingEntity attacker) {
                attacker.knockback(0.6, getX() - attacker.getX(), getZ() - attacker.getZ());
            }
        } else if (!phase2 && act == Act.NONE && shieldCd <= 0 && !level().isClientSide()
                && source.getEntity() instanceof LivingEntity && random.nextFloat() < 0.3F) {
            begin(Act.SHIELD);
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---- projectile deflection ----

    /** Sends a projectile back at whoever fired it. Returns false for projectiles that already belong to the demon. */
    public boolean deflect(Projectile proj) {
        if (proj.getOwner() == this) return false;
        LivingEntity back = proj.getOwner() instanceof LivingEntity o && o.isAlive() ? o : getTarget();
        Vec3 dir = back != null ? back.getEyePosition().subtract(proj.position()).normalize()
                : proj.getDeltaMovement().scale(-1.0).normalize();
        double speed = Math.max(1.4, proj.getDeltaMovement().length() * 1.2);
        proj.setOwner(this);
        proj.shoot(dir.x, dir.y, dir.z, (float) speed, 0.0F);
        proj.hurtMarked = true;
        showDeflect();
        return true;
    }

    private void showDeflect() {
        if (level().isClientSide() || deflectCd > 0) return;
        deflectCd = 8;
        playSound(SoundEvents.ANVIL_LAND, 0.6F, 1.6F);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.CRIT, getX(), getY() + 2.0, getZ(), 12, 0.6, 0.5, 0.6, 0.3);
        }
        if (act == Act.NONE) triggerAnim("attack", "deflect");
    }

    public static void onProjectileImpact(ProjectileImpactEvent e) {
        if (e.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof BoneDemonEntity demon
                && !demon.level().isClientSide()) {
            demon.deflect(e.getProjectile());
            e.setCanceled(true);
        }
    }

    // ---- behaviour ----

    private float dmg(float factor) {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * factor;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        bar.setProgress(Math.max(0.0F, getHealth() / getMaxHealth()));
        bar.setColor(phase2 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.WHITE);
        tickShots(level);
        if (shieldCd > 0) shieldCd--;
        if (deflectCd > 0) deflectCd--;
        LivingEntity target = getTarget();
        if (!phase2 && act != Act.TAKEOFF && getHealth() <= getMaxHealth() * 0.5F) {
            if (act != Act.NONE) finish(0);
            begin(Act.TAKEOFF);
        }
        if (quarter > 0 && getHealth() <= getMaxHealth() * quarter * 0.25F) {
            quarter--;
            pendingSummon = true;
        }
        if (act != Act.NONE) {
            runAct(level, target);
            return;
        }
        if (pendingSummon) {
            pendingSummon = false;
            begin(Act.SUMMON);
            return;
        }
        if (phase2) hover(level, target);
        if (target == null || !target.isAlive() || --cooldown > 0) return;
        double dist = distanceTo(target);
        List<Act> options = new ArrayList<>();
        if (!phase2) {
            if (dist < 4.5) {
                options.add(Act.NEEDLE);
                options.add(Act.NEEDLE);
                options.add(Act.GRAB);
            } else if (dist < 18) {
                options.add(Act.THROW);
            }
        } else {
            options.add(Act.DIVE);
            options.add(Act.DIVE);
            options.add(Act.THROW);
            options.add(Act.THROW);
            if (last != Act.SCREAM) options.add(Act.SCREAM);
        }
        if (!options.isEmpty()) begin(options.get(random.nextInt(options.size())));
    }

    private void begin(Act next) {
        act = next;
        actTick = 0;
        switch (next) {
            case NEEDLE -> triggerAnim("attack", "needle");
            case THROW -> triggerAnim("attack", "throw");
            case SCREAM, SUMMON -> triggerAnim("attack", "scream");
            case GRAB -> setPose(GRAB);
            case SHIELD -> setPose(SHIELD);
            case DIVE -> setPose(DIVE);
            case TAKEOFF -> {
                setPose(TAKEOFF);
                setNoGravity(true);
                getNavigation().stop();
                playSound(SoundEvents.RAVAGER_ROAR, 2.0F, 0.5F);
                bar.getPlayers().forEach(p -> p.displayClientMessage(Component.translatable("boss.livingadventurers.bone_demon_flight"), true));
            }
            default -> {}
        }
        setAggressive(next != Act.NONE);
    }

    private void finish(int cd) {
        if (act != Act.NONE) last = act;
        act = Act.NONE;
        actTick = 0;
        cooldown = cd;
        grabbed = null;
        marks.clear();
        diveHit = false;
        setPose(phase2 ? FLY : GROUND);
        setAggressive(false);
    }

    private void runAct(ServerLevel level, @Nullable LivingEntity target) {
        actTick++;
        if (!phase2 && act != Act.TAKEOFF) getNavigation().stop();
        switch (act) {
            case NEEDLE -> {
                face(target);
                if (actTick == 12) {
                    Vec3 look = Vec3.directionFromRotation(0, getYRot()).normalize();
                    for (ServerPlayer p : players(level, 6.0)) {
                        Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
                        if (to.length() > 5.5 || to.normalize().dot(look) < 0.3) continue;
                        p.hurt(damageSources().mobAttack(this), dmg(1.0F));
                        p.push(look.x * 0.8, 0.3, look.z * 0.8);
                        p.hurtMarked = true;
                    }
                    for (int i = 1; i <= 5; i++) {
                        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModRegistry.DEMON_BONE.get())),
                                getX() + look.x * i, getY() + 2.0, getZ() + look.z * i, 3, 0.1, 0.1, 0.1, 0.02);
                    }
                    playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.5F);
                    for (int i = 1; i <= 5; i++) {
                        BoneSpikeEntity.spawn(level, getX() + look.x * i * 1.1, getY(), getZ() + look.z * i * 1.1, 0.9F, i);
                    }
                }
                if (actTick >= 25) finish(35);
            }
            case THROW -> {
                if (phase2) hover(level, target); else face(target);
                if (actTick == 14 && target != null) {
                    int count = phase2 ? 3 : 1;
                    Vec3 from = position().add(0, 2.6, 0);
                    Vec3 aim = target.getEyePosition().subtract(from).normalize();
                    for (int i = 0; i < count; i++) {
                        double spread = (i - (count - 1) / 2.0) * 0.22;
                        Vec3 dir = aim.yRot((float) spread);
                        shots.add(new Shot(from, dir.scale(0.9)));
                    }
                    playSound(SoundEvents.SKELETON_SHOOT, 1.5F, 0.5F);
                }
                if (actTick >= 26) finish(phase2 ? 30 : 45);
            }
            case GRAB -> {
                face(target);
                if (actTick == 10) {
                    if (target != null && target.isAlive() && distanceTo(target) <= 5.0) grabbed = target;
                    else finish(40);
                }
                if (act == Act.GRAB && grabbed != null) {
                    if (!grabbed.isAlive() || distanceTo(grabbed) > 8.0) {
                        finish(40);
                        return;
                    }
                    Vec3 look = Vec3.directionFromRotation(0, getYRot()).normalize();
                    Vec3 goal = position().add(look.x * 1.8, 1.2, look.z * 1.8);
                    grabbed.setDeltaMovement(goal.subtract(grabbed.position()).scale(0.6));
                    grabbed.hurtMarked = true;
                    grabbed.fallDistance = 0.0F;
                    if (actTick % 10 == 0) grabbed.hurt(damageSources().mobAttack(this), dmg(0.25F));
                    if (actTick >= 32) {
                        grabbed.hurt(damageSources().mobAttack(this), dmg(1.3F));
                        grabbed.push(look.x * 1.3, 0.8, look.z * 1.3);
                        grabbed.hurtMarked = true;
                        playSound(SoundEvents.IRON_GOLEM_ATTACK, 2.0F, 0.5F);
                        Vec3 gp = grabbed.position();
                        BoneSpikeEntity.spawn(level, gp.x, gp.y, gp.z, 1.3F, 0);
                        BoneSpikeEntity.ring(level, gp, 1.3, 5, 1.0F, 2);
                        finish(50);
                    }
                }
            }
            case SHIELD -> {
                if (actTick >= 50) {
                    shieldCd = 240;
                    finish(10);
                }
            }
            case TAKEOFF -> {
                DungeonData.Plot arena = DungeonManager.plotOf(this);
                if (arena != null) {
                    if (actTick == 1) {
                        ArenaFx.crackBridges(level, arena, 2);
                        ArenaFx.scorch(level, arena, 40);
                        bar.getPlayers().forEach(p -> p.displayClientMessage(Component.translatable("boss.livingadventurers.arena_demon"), true));
                    } else if (actTick == 40) {
                        ArenaFx.dropBridges(level, arena);
                    }
                }
                setDeltaMovement(0.0, actTick > 10 ? 0.09 : 0.0, 0.0);
                if (actTick % 4 == 0) {
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.2, getZ(), 8, 1.2, 0.1, 1.2, 0.04);
                }
                if (actTick >= 42) {
                    phase2 = true;
                    finish(30);
                }
            }
            case DIVE -> runDive(level, target);
            case SCREAM -> runScream(level, target);
            case SUMMON -> {
                if (phase2) hover(level, target); else face(target);
                if (actTick == 14) shout(level);
                if (actTick >= 37) finish(40);
            }
            default -> finish(20);
        }
    }

    private void runDive(ServerLevel level, @Nullable LivingEntity target) {
        if (target == null || !target.isAlive()) {
            finish(30);
            return;
        }
        if (actTick < 19) {
            face(target);
            setDeltaMovement(getDeltaMovement().scale(0.8).add(0, 0.02, 0));
            if (actTick % 3 == 0) {
                Vec3 to = target.position().add(0, 0.8, 0).subtract(position().add(0, 1.8, 0)).normalize();
                for (int i = 2; i <= 12; i += 2) {
                    level.sendParticles(new DustParticleOptions(new Vector3f(0.9F, 0.15F, 0.1F), 1.2F),
                            getX() + to.x * i, getY() + 1.8 + to.y * i, getZ() + to.z * i, 1, 0, 0, 0, 0);
                }
            }
            return;
        }
        if (actTick == 19) {
            diveDir = target.position().add(0, 0.8, 0).subtract(position().add(0, 1.8, 0)).normalize();
            playSound(SoundEvents.PHANTOM_SWOOP, 2.0F, 0.5F);
        }
        setDeltaMovement(diveDir.scale(1.15));
        hurtMarked = true;
        if (!diveHit) {
            for (ServerPlayer p : players(level, 3.0)) {
                if (p.getBoundingBox().intersects(getBoundingBox().inflate(0.8))) {
                    p.hurt(damageSources().mobAttack(this), dmg(1.2F));
                    p.push(diveDir.x * 1.3, 0.6, diveDir.z * 1.3);
                    p.hurtMarked = true;
                    diveHit = true;
                }
            }
        }
        if (actTick >= 36 || onGround() || horizontalCollision) {
            BoneSpikeEntity.burst(level, new Vec3(getX(), groundY(level, position()), getZ()), 2.5, 7, 1.0F, 5);
            DungeonData.Plot arena = DungeonManager.plotOf(this);
            if (arena != null) ArenaFx.shatterPillars(level, arena, position(), 4.5);
            finish(45);
        }
    }

    private void runScream(ServerLevel level, @Nullable LivingEntity target) {
        hover(level, target);
        if (actTick == 1) {
            for (ServerPlayer p : players(level, 40.0)) marks.add(new Vec3(p.getX(), groundY(level, p.position()), p.getZ()));
            Vec3 c = arenaCenter();
            for (int i = 0; i < 4; i++) {
                double x = c.x + random.nextInt(21) - 10;
                double z = c.z + random.nextInt(21) - 10;
                marks.add(new Vec3(x, groundY(level, new Vec3(x, c.y + 1, z)), z));
            }
            playSound(SoundEvents.WARDEN_ROAR, 2.0F, 0.6F);
        }
        if (actTick % 4 == 0) {
            double inner = ERUPT_RADIUS * Math.min(1.0, actTick / (double) ERUPT_DELAY);
            for (Vec3 m : marks) {
                ring(level, m, ERUPT_RADIUS, 1.5F);
                ring(level, m, inner, 1.0F);
            }
        }
        if (actTick >= ERUPT_DELAY) {
            for (Vec3 m : marks) {
                BoneSpikeEntity.burst(level, m, ERUPT_RADIUS - 0.4, 9, 1.2F, 4);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()),
                        m.x, m.y + 0.5, m.z, 40, 1.2, 0.6, 1.2, 0.3);
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModRegistry.DEMON_BONE.get())),
                        m.x, m.y + 1.0, m.z, 14, 0.9, 0.8, 0.9, 0.25);
                level.playSound(null, BlockPos.containing(m), SoundEvents.BONE_BLOCK_BREAK, getSoundSource(), 2.0F, 0.6F);
            }
            for (ServerPlayer p : players(level, 60.0)) {
                for (Vec3 m : marks) {
                    if (Math.hypot(p.getX() - m.x, p.getZ() - m.z) <= ERUPT_RADIUS && Math.abs(p.getY() - m.y) < 3.0) {
                        p.hurt(damageSources().mobAttack(this), dmg(0.9F));
                        p.push(0.0, 0.9, 0.0);
                        p.hurtMarked = true;
                        break;
                    }
                }
            }
            finish(50);
        }
    }

    private void shout(ServerLevel level) {
        playSound(SoundEvents.WARDEN_SONIC_BOOM, 3.0F, 0.6F);
        for (int i = 1; i <= 4; i++) {
            level.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 2.2, getZ(), 1, i * 1.5, 0.2, i * 1.5, 0.0);
        }
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.0, getZ(), 50, 3.0, 0.5, 3.0, 0.3);
        bar.getPlayers().forEach(p -> p.displayClientMessage(Component.translatable("boss.livingadventurers.bone_demon_scream"), true));
        for (ServerPlayer p : players(level, 18.0)) {
            Vec3 away = p.position().subtract(position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
            p.hurt(damageSources().mobAttack(this), dmg(0.2F));
            p.push(away.x * 2.0, 0.6, away.z * 2.0);
            p.hurtMarked = true;
        }
        int alive = level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(48.0), m -> m.isAlive() && m.getTags().contains(MINION_TAG)).size();
        int count = Math.min(4, MAX_MINIONS - alive);
        DungeonData.Plot plot = DungeonManager.plotOf(this);
        for (int i = 0; i < count; i++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double r = 4.0 + random.nextDouble() * 3.0;
            double x = getX() + Math.cos(a) * r, z = getZ() + Math.sin(a) * r;
            double y = BoneSpikeEntity.groundY(level, new Vec3(x, getY() + 1.0, z));
            Vec3 coffin = plot != null ? ArenaFx.openCoffin(level, plot, random) : null;
            if (coffin != null) {
                x = coffin.x;
                y = coffin.y;
                z = coffin.z;
            }
            Mob minion = switch (random.nextInt(3)) {
                case 0 -> ModRegistry.SKELETON_WARRIOR.get().create(level);
                case 1 -> ModRegistry.SKELETON_MAGE.get().create(level);
                default -> EntityType.SKELETON.create(level);
            };
            if (minion == null) continue;
            minion.moveTo(x, y, z, random.nextFloat() * 360.0F, 0.0F);
            minion.finalizeSpawn(level, level.getCurrentDifficultyAt(minion.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
            minion.addTag(MINION_TAG);
            minion.setPersistenceRequired();
            if (plot != null) DungeonManager.stamp(minion, plot);
            LivingEntity t = getTarget();
            if (t != null) minion.setTarget(t);
            level.addFreshEntity(minion);
            BoneSpikeEntity.burst(level, new Vec3(x, y, z), 1.2, 4, 1.0F, 3);
        }
    }

    // ---- flight ----

    private Vec3 arenaCenter() {
        DungeonData.Plot plot = DungeonManager.plotOf(this);
        if (plot == null) return position();
        BlockPos c = DungeonLayout.arenaCenter(plot);
        return new Vec3(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
    }

    private void hover(ServerLevel level, @Nullable LivingEntity target) {
        if (target == null || !target.isAlive()) {
            setDeltaMovement(getDeltaMovement().scale(0.85));
            return;
        }
        orbit += 0.035;
        DungeonData.Plot plot = DungeonManager.plotOf(this);
        double gx = target.getX() + Math.cos(orbit) * 7.0;
        double gz = target.getZ() + Math.sin(orbit) * 7.0;
        double gy;
        if (plot != null) {
            Vec3 c = arenaCenter();
            gx = Mth.clamp(gx, c.x - 11, c.x + 11);
            gz = Mth.clamp(gz, c.z - 11, c.z + 11);
            gy = DungeonLayout.arenaFloor(plot) + 3.5;
        } else {
            gy = target.getY() + 3.5;
        }
        Vec3 d = new Vec3(gx, gy, gz).subtract(position());
        double len = d.length();
        Vec3 want = len < 0.05 ? Vec3.ZERO : d.scale(Math.min(0.45, len * 0.08) / len);
        setDeltaMovement(getDeltaMovement().scale(0.7).add(want.scale(0.3)));
        face(target);
    }

    private void face(@Nullable LivingEntity target) {
        if (target == null) return;
        float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * (180.0 / Math.PI)) - 90.0F;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    // ---- helpers ----

    private List<ServerPlayer> players(ServerLevel level, double radius) {
        return level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(radius, radius, radius),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
    }

    private static double groundY(ServerLevel level, Vec3 from) {
        return BoneSpikeEntity.groundY(level, from);
    }

    private static void ring(ServerLevel level, Vec3 c, double radius, float size) {
        if (radius < 0.3) return;
        int n = Math.max(10, (int) (radius * 8));
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2.0 / n;
            level.sendParticles(new DustParticleOptions(new Vector3f(0.95F, 0.12F, 0.08F), size),
                    c.x + Math.cos(a) * radius, c.y + 0.12, c.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    private void tickShots(ServerLevel level) {
        Iterator<Shot> it = shots.iterator();
        while (it.hasNext()) {
            Shot s = it.next();
            s.pos = s.pos.add(s.vel);
            s.age++;
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModRegistry.DEMON_BONE.get())),
                    s.pos.x, s.pos.y, s.pos.z, 2, 0.05, 0.05, 0.05, 0.0);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, s.pos.x, s.pos.y, s.pos.z, 1, 0.05, 0.05, 0.05, 0.0);
            List<ServerPlayer> hit = level.getEntitiesOfClass(ServerPlayer.class, new AABB(s.pos, s.pos).inflate(0.8),
                    p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
            BlockPos bp = BlockPos.containing(s.pos);
            boolean wall = !level.getBlockState(bp).getCollisionShape(level, bp).isEmpty();
            if (!hit.isEmpty()) {
                for (ServerPlayer p : hit) {
                    p.hurt(damageSources().mobAttack(this), dmg(0.7F));
                    p.push(s.vel.x * 0.6, 0.3, s.vel.z * 0.6);
                    p.hurtMarked = true;
                }
            }
            if (!hit.isEmpty() || wall || s.age > 80) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()),
                        s.pos.x, s.pos.y, s.pos.z, 12, 0.3, 0.3, 0.3, 0.1);
                level.playSound(null, bp, SoundEvents.BONE_BLOCK_BREAK, getSoundSource(), 1.0F, 0.8F);
                if (wall || !hit.isEmpty()) BoneSpikeEntity.spawn(level, s.pos.x, s.pos.y, s.pos.z, 0.7F, 0);
                it.remove();
            }
        }
    }

    // ---- lifecycle ----

    @Override
    public void die(DamageSource source) {
        setNoGravity(false);
        shots.clear();
        marks.clear();
        super.die(source);
        if (level() instanceof ServerLevel level) {
            level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(64.0), m -> m.getTags().contains(MINION_TAG)).forEach(Mob::kill);
            bar.removeAllPlayers();
            DungeonManager.onBossDeath(this, level);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (DungeonManager.plotOf(this) == null) {
            spawnAtLocation(new ItemStack(ModRegistry.DEMON_BONE.get(), 1));
            spawnAtLocation(new ItemStack(ModRegistry.BONE_DEMON_HEART.get()));
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITHER_SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITHER_SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_SKELETON_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Flying", phase2);
        tag.putInt("Quarter", quarter);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        phase2 = tag.getBoolean("Flying");
        if (tag.contains("Quarter")) quarter = tag.getInt("Quarter");
        setNoGravity(phase2);
        setPose(phase2 ? FLY : GROUND);
    }
}
