package dev.livingadventurers.dungeon;

import dev.livingadventurers.Config;
import dev.livingadventurers.ModRegistry;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * Abyssal Core Slime. Invulnerable while any of its four cores is alive; every core is a separate hitbox.
 * Each broken core unlocks more attacks, the last one splits the slime apart (vulnerable stun) and enrages it.
 */
public class AbyssalCoreSlimeEntity extends Monster implements GeoEntity {
    private enum Act { NONE, SPAWN, LASH, SPIKE, BEAM, SLAM, ACID, SPLIT, REASSEMBLE, ENRAGE }

    private static final int NORMAL = 0, SPLIT_POSE = 1, DEAD = 2, OPEN = 3;
    private static final int OPEN_AT = 22, OPEN_TICKS = 150;
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(AbyssalCoreSlimeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CORES = SynchedEntityData.defineId(AbyssalCoreSlimeEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.abyssal_core_slime.idle");
    private static final RawAnimation MOVE = RawAnimation.begin().thenLoop("animation.abyssal_core_slime.move_surge");
    private static final RawAnimation SPLIT_ANIM = RawAnimation.begin().thenPlayAndHold("animation.abyssal_core_slime.split_apart");
    private static final RawAnimation DEATH_ANIM = RawAnimation.begin().thenPlayAndHold("animation.abyssal_core_slime.death");

    private static final class Glob {
        final Vec3 from, to;
        int age;
        final int total;

        Glob(Vec3 from, Vec3 to, int total) {
            this.from = from;
            this.to = to;
            this.total = total;
        }
    }

    private static final class Pool {
        final Vec3 center;
        int life;

        Pool(Vec3 center, int life) {
            this.center = center;
            this.life = life;
        }
    }

    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.livingadventurers.abyssal_core_slime"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final List<AbyssalCoreEntity> cores = new ArrayList<>();
    private boolean coresSpawned;
    private DungeonData.Plot arena;
    private int arenaStage;
    private boolean introDone;
    private boolean exposed;
    private boolean enraged;
    private boolean pendingBreak;
    private int splitEnd;
    private int openCd = 240;
    private final List<Glob> globs = new ArrayList<>();
    private final List<Pool> pools = new ArrayList<>();
    private Act act = Act.NONE;
    private int actTick;
    private int cooldown = 60;
    private int hurtCd;
    private Act last = Act.NONE;
    private Vec3 aim = Vec3.ZERO;
    private Vec3 slamFrom = Vec3.ZERO;
    private Vec3 slamTo = Vec3.ZERO;

    public AbyssalCoreSlimeEntity(EntityType<? extends AbyssalCoreSlimeEntity> type, Level level) {
        super(type, level);
        xpReward = 300;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Config.DUNGEON_BOSS_HEALTH.get() * 1.6D);
        setHealth(getMaxHealth());
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 720.0D)
                .add(Attributes.ATTACK_DAMAGE, 13.0D)
                .add(Attributes.ARMOR, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.24D)
                .add(Attributes.FOLLOW_RANGE, 48.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, NORMAL);
        builder.define(CORES, 15);
    }

    public int poseState() {
        return entityData.get(STATE);
    }

    private void setPose(int value) {
        entityData.set(STATE, value);
    }

    /** Bit i is set while core i is alive; read by the renderer to hide broken cores. */
    public int coresMask() {
        return entityData.get(CORES);
    }

    public boolean coresOpen() {
        return poseState() == OPEN;
    }

    /** 0 = closed, 1 = fully split apart; the core hitboxes follow it. */
    float splitBlend() {
        if (act == Act.SPLIT) return Mth.clamp((actTick - 4) / 18.0F, 0.0F, 1.0F);
        if (act == Act.REASSEMBLE) return 1.0F - Mth.clamp((actTick - 2) / 14.0F, 0.0F, 1.0F);
        return 0.0F;
    }

    // ---- animation ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5, state -> switch (poseState()) {
            case SPLIT_POSE, OPEN -> state.setAndContinue(SPLIT_ANIM);
            case DEAD -> state.setAndContinue(DEATH_ANIM);
            default -> state.setAndContinue(state.isMoving() ? MOVE : IDLE);
        }));
        controllers.add(new AnimationController<>(this, "attack", 3, state -> PlayState.STOP)
                .triggerableAnim("spawn", RawAnimation.begin().thenPlay("animation.abyssal_core_slime.spawn"))
                .triggerableAnim("lash", RawAnimation.begin().thenPlay("animation.abyssal_core_slime.attack_tendril_lash"))
                .triggerableAnim("spike", RawAnimation.begin().thenPlay("animation.abyssal_core_slime.morph_spike"))
                .triggerableAnim("beam", RawAnimation.begin().thenPlay("animation.abyssal_core_slime.attack_abyssal_beam"))
                .triggerableAnim("slam", RawAnimation.begin().thenPlay("animation.abyssal_core_slime.attack_meteor_slam"))
                .triggerableAnim("acid", RawAnimation.begin().thenPlay("animation.abyssal_core_slime.attack_acid_lob"))
                .triggerableAnim("reassemble", RawAnimation.begin().thenPlay("animation.abyssal_core_slime.reassemble"))
                .triggerableAnim("enrage", RawAnimation.begin().thenPlay("animation.abyssal_core_slime.enrage"))
                .triggerableAnim("hurt", RawAnimation.begin().thenPlay("animation.abyssal_core_slime.hurt")));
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
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private static final class Approach extends Goal {
        private final AbyssalCoreSlimeEntity boss;

        Approach(AbyssalCoreSlimeEntity boss) {
            this.boss = boss;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive() && boss.act == Act.NONE;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            LivingEntity t = boss.getTarget();
            if (t == null) return;
            boss.getLookControl().setLookAt(t, 30.0F, 30.0F);
            if (boss.distanceToSqr(t) > 16.0D) boss.getNavigation().moveTo(t, 1.0D);
            else boss.getNavigation().stop();
        }
    }

    // ---- damage ----

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean bypass = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (!bypass && (coresMask() != 0 || act == Act.SPAWN || poseState() == DEAD)) return false;
        if (!bypass && act == Act.SPLIT) amount *= 1.5F;
        boolean hit = super.hurt(source, amount);
        if (hit) flinch();
        return hit;
    }

    void flinch() {
        if (level().isClientSide() || hurtCd > 0 || act != Act.NONE) return;
        hurtCd = 14;
        triggerAnim("attack", "hurt");
    }

    @Override
    public boolean isPickable() {
        return coresMask() == 0 && super.isPickable();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) {
        return !effect.is(net.minecraft.world.effect.MobEffects.POISON) && super.canBeAffected(effect);
    }

    // ---- cores ----

    private void spawnCores() {
        coresSpawned = true;
        float hp = getMaxHealth() * 0.2F;
        int mask = coresMask();
        for (int i = 0; i < 4; i++) {
            if ((mask & (1 << i)) == 0) continue;
            AbyssalCoreEntity core = AbyssalCoreEntity.create(this, i, hp);
            if (core == null) continue;
            DungeonData.Plot plot = DungeonManager.plotOf(this);
            if (plot != null) DungeonManager.stamp(core, plot);
            level().addFreshEntity(core);
            cores.add(core);
        }
    }

    void coreBroken(AbyssalCoreEntity core) {
        entityData.set(CORES, coresMask() & ~(1 << core.index()));
        cores.remove(core);
        pendingBreak = true;
    }

    // ---- behaviour ----

    private float dmg(float factor) {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * factor * (enraged ? 1.25F : 1.0F);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || poseState() == DEAD) return;
        if (!coresSpawned) spawnCores();
        if (arena == null) arena = DungeonManager.plotOf(this);
        if (arena != null && coresSpawned) {
            int broken = 4 - Integer.bitCount(coresMask());
            if (broken != arenaStage) {
                arenaStage = broken;
                if (broken > 0) {
                    ArenaFx.slimeStage(level, arena, broken);
                    bar.getPlayers().forEach(p -> p.displayClientMessage(Component.translatable("boss.livingadventurers.arena_slime"), true));
                }
            }
            if (arenaStage > 0 && tickCount % 10 == 0) ArenaFx.acidFloor(level, this, dmg(0.3F));
        }
        if (hurtCd > 0) hurtCd--;
        updateBar();
        if (!introDone) {
            introDone = true;
            begin(Act.SPAWN);
        }
        LivingEntity target = getTarget();
        tickAcid(level);
        for (AbyssalCoreEntity c : cores) c.setOpenFlag(coresOpen());
        if (act != Act.NONE) {
            runAct(level, target);
            return;
        }
        if (target == null || !target.isAlive()) return;
        if (coresMask() != 0 && --openCd <= 0) {
            begin(Act.SPLIT);
            return;
        }
        if (--cooldown > 0) return;
        double dist = distanceTo(target);
        int alive = Integer.bitCount(coresMask());
        List<Act> options = new ArrayList<>();
        if (dist < 7) {
            options.add(Act.LASH);
            options.add(Act.LASH);
        }
        if (dist < 14) options.add(Act.SPIKE);
        if (dist > 6) {
            options.add(Act.ACID);
            options.add(Act.ACID);
        }
        if ((alive <= 3 || exposed) && dist > 5 && dist < 18) {
            options.add(Act.SLAM);
            options.add(Act.SLAM);
        }
        if ((alive <= 2 || exposed) && dist > 4) {
            options.add(Act.BEAM);
            options.add(Act.BEAM);
        }
        options.removeIf(a -> a == last && options.size() > 2 && random.nextBoolean());
        if (!options.isEmpty()) begin(options.get(random.nextInt(options.size())));
    }

    private void updateBar() {
        if (coresMask() != 0) {
            cores.removeIf(c -> !c.isAlive());
            float cur = 0.0F, max = 0.0F;
            for (AbyssalCoreEntity c : cores) {
                cur += c.getHealth();
                max += c.getMaxHealth();
            }
            bar.setProgress(max <= 0.0F ? 1.0F : Math.max(0.0F, cur / max));
            bar.setName(coresOpen() ? Component.translatable("boss.livingadventurers.abyssal_cores", Integer.bitCount(coresMask()))
                    : Component.translatable("boss.livingadventurers.abyssal_sealed"));
            bar.setColor(BossEvent.BossBarColor.PURPLE);
        } else {
            bar.setProgress(Math.max(0.0F, getHealth() / getMaxHealth()));
            bar.setName(Component.translatable("entity.livingadventurers.abyssal_core_slime"));
            bar.setColor(enraged ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.WHITE);
        }
    }

    private void begin(Act next) {
        act = next;
        actTick = 0;
        switch (next) {
            case SPAWN -> triggerAnim("attack", "spawn");
            case LASH -> triggerAnim("attack", "lash");
            case SPIKE -> triggerAnim("attack", "spike");
            case BEAM -> triggerAnim("attack", "beam");
            case SLAM -> triggerAnim("attack", "slam");
            case ACID -> triggerAnim("attack", "acid");
            case SPLIT -> {
                setPose(SPLIT_POSE);
                splitEnd = OPEN_AT + OPEN_TICKS;
                playSound(SoundEvents.SLIME_SQUISH, 2.0F, 0.4F);
            }
            case REASSEMBLE -> {
                setPose(NORMAL);
                triggerAnim("attack", "reassemble");
            }
            case ENRAGE -> {
                enraged = true;
                triggerAnim("attack", "enrage");
                playSound(SoundEvents.RAVAGER_ROAR, 2.0F, 0.6F);
            }
            default -> {}
        }
        setAggressive(next != Act.NONE);
    }

    private void finish(int cd) {
        if (act != Act.NONE) last = act;
        act = Act.NONE;
        actTick = 0;
        int alive = Integer.bitCount(coresMask());
        int base = enraged ? 28 : 50 - (4 - alive) * 5;
        cooldown = cd > 0 ? Math.max(12, cd * base / 50) : 0;
        setAggressive(false);
    }

    private void runAct(ServerLevel level, @Nullable LivingEntity target) {
        actTick++;
        getNavigation().stop();
        switch (act) {
            case SPAWN -> {
                if (actTick == 4) playSound(SoundEvents.SLIME_JUMP, 2.0F, 0.4F);
                if (actTick >= 32) finish(40);
            }
            case LASH -> {
                if (actTick < 14) face(target);
                if (actTick == 14) {
                    Vec3 look = Vec3.directionFromRotation(0, getYRot()).normalize();
                    for (ServerPlayer p : players(level, 8.0)) {
                        Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
                        if (to.length() > 7.0 || to.length() > 0.1 && to.normalize().dot(look) < 0.2) continue;
                        p.hurt(damageSources().mobAttack(this), dmg(1.0F));
                        p.push(look.x * 1.0, 0.35, look.z * 1.0);
                        p.hurtMarked = true;
                    }
                    for (int i = 1; i <= 7; i++) {
                        level.sendParticles(ParticleTypes.SQUID_INK, getX() + look.x * i, getY() + 1.2, getZ() + look.z * i, 3, 0.2, 0.2, 0.2, 0.02);
                        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + look.x * i, getY() + 1.2, getZ() + look.z * i, 2, 0.2, 0.2, 0.2, 0.02);
                    }
                    playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.5F);
                    playSound(SoundEvents.SLIME_ATTACK, 1.5F, 0.6F);
                }
                if (actTick >= 27) finish(40);
            }
            case SPIKE -> {
                double r = enraged ? 8.0 : 7.0;
                if (actTick < 16) {
                    ring(level, position(), r * actTick / 16.0, 1.2F);
                    ring(level, position(), r, 0.8F);
                }
                if (actTick == 16) {
                    for (ServerPlayer p : players(level, r + 1.0)) {
                        Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
                        if (to.length() > r) continue;
                        Vec3 dir = to.length() < 0.1 ? new Vec3(0, 0, 1) : to.normalize();
                        p.hurt(damageSources().mobAttack(this), dmg(1.1F));
                        p.push(dir.x * 0.9, 0.7, dir.z * 0.9);
                        p.hurtMarked = true;
                    }
                    burst(level, r);
                    playSound(SoundEvents.SLIME_SQUISH, 2.0F, 0.5F);
                    playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.0F, 0.8F);
                }
                if (actTick >= 36) finish(45);
            }
            case BEAM -> {
                Vec3 origin = position().add(0, 1.3, 0);
                if (actTick <= 14) {
                    face(target);
                    if (target != null) aim = target.getEyePosition().subtract(origin).normalize();
                    if (actTick == 14) playSound(SoundEvents.BEACON_POWER_SELECT, 2.0F, 0.6F);
                } else if (actTick == 15) {
                    Vec3 look = Vec3.directionFromRotation(0, getYRot());
                    if (aim.lengthSqr() < 0.01) aim = look;
                }
                if (actTick >= 4 && actTick < 18) line(level, origin, aim, ParticleTypes.SOUL_FIRE_FLAME, 0.0);
                if (actTick >= 18 && actTick <= 38) {
                    Vec3 end = beamEnd(level, origin, aim);
                    line(level, origin, aim, ParticleTypes.END_ROD, 0.02);
                    line(level, origin, aim, ParticleTypes.SOUL_FIRE_FLAME, 0.1);
                    if (actTick % 2 == 0) {
                        for (ServerPlayer p : players(level, 30.0)) {
                            if (p.getBoundingBox().inflate(0.7).clip(origin, end).isPresent()) {
                                p.hurt(damageSources().mobAttack(this), dmg(0.45F));
                                p.hurtMarked = true;
                            }
                        }
                    }
                    if (actTick % 6 == 0) playSound(SoundEvents.BEACON_AMBIENT, 2.0F, 1.4F);
                }
                if (actTick >= 48) finish(50);
            }
            case SLAM -> {
                if (actTick < 7) face(target);
                if (actTick == 7) {
                    slamFrom = position();
                    Vec3 to = target != null ? target.position() : position();
                    Vec3 d = to.subtract(slamFrom).multiply(1, 0, 1);
                    if (d.length() > 16.0) d = d.normalize().scale(16.0);
                    slamTo = new Vec3(slamFrom.x + d.x, slamFrom.y, slamFrom.z + d.z);
                    playSound(SoundEvents.SLIME_JUMP, 2.0F, 0.3F);
                }
                if (actTick > 7 && actTick <= 24) {
                    Vec3 next = slamFrom.lerp(slamTo, (actTick - 7) / 17.0);
                    Vec3 delta = next.subtract(position());
                    if (level.noCollision(this, getBoundingBox().move(delta))) setPos(next.x, next.y, next.z);
                }
                if (actTick == 24) {
                    for (ServerPlayer p : players(level, 7.5)) {
                        Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
                        if (to.length() > 6.5) continue;
                        Vec3 dir = to.length() < 0.1 ? new Vec3(0, 0, 1) : to.normalize();
                        p.hurt(damageSources().mobAttack(this), dmg(1.4F));
                        p.push(dir.x * 1.1, 0.8, dir.z * 1.1);
                        p.hurtMarked = true;
                    }
                    burst(level, 6.5);
                    ring(level, position(), 6.5, 1.5F);
                    playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 0.6F);
                    playSound(SoundEvents.SLIME_SQUISH, 2.0F, 0.4F);
                }
                if (actTick >= 40) finish(45);
            }
            case ACID -> {
                if (actTick < 24) face(target);
                if (actTick == 24) lob(level, target);
                if (actTick >= 40) finish(50);
            }
            case SPLIT -> {
                if (actTick == OPEN_AT) {
                    setPose(OPEN);
                    bar.getPlayers().forEach(p -> p.displayClientMessage(Component.translatable("boss.livingadventurers.abyssal_open"), true));
                }
                if (actTick >= OPEN_AT) {
                    int t = (actTick - OPEN_AT) % 50;
                    if (t >= 34 && t < 44) ring(level, position(), 5.5 * (t - 33) / 10.0, 1.0F);
                    if (t == 44) shockwave(level, 5.5, 0.5F);
                }
                if (pendingBreak) {
                    pendingBreak = false;
                    if (coresMask() == 0 && !exposed) {
                        exposed = true;
                        splitEnd = Math.max(splitEnd, actTick + 110);
                        shockwave(level, 9.0, 0.7F);
                        playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.5F, 0.8F);
                        bar.getPlayers().forEach(p -> p.displayClientMessage(Component.translatable("boss.livingadventurers.abyssal_split"), true));
                    } else {
                        shockwave(level, 6.0, 0.4F);
                    }
                }
                if (actTick >= splitEnd) begin(Act.REASSEMBLE);
            }
            case REASSEMBLE -> {
                if (actTick >= 28) {
                    if (coresMask() == 0 && !enraged) {
                        begin(Act.ENRAGE);
                    } else {
                        openCd = 340;
                        finish(30);
                    }
                }
            }
            case ENRAGE -> {
                if (actTick == 10) shockwave(level, 8.0, 0.5F);
                if (actTick >= 24) finish(20);
            }
            default -> finish(20);
        }
    }

    private void lob(ServerLevel level, @Nullable LivingEntity target) {
        List<ServerPlayer> targets = players(level, 40.0);
        if (targets.isEmpty() && target != null) targets = List.of();
        int alive = Integer.bitCount(coresMask());
        int count = enraged ? 5 : (alive <= 2 || exposed) ? 3 : 2;
        Vec3 from = position().add(0, 2.4, 0);
        for (int i = 0; i < count; i++) {
            Vec3 base = !targets.isEmpty() ? targets.get(i % targets.size()).position()
                    : target != null ? target.position() : position().add(Vec3.directionFromRotation(0, getYRot()).scale(8.0));
            double spread = i < Math.max(1, targets.size()) ? 0.0 : 3.5;
            Vec3 to = base.add((random.nextDouble() - 0.5) * 2.0 * spread, 0, (random.nextDouble() - 0.5) * 2.0 * spread);
            globs.add(new Glob(from, to, 55 + (int) (from.distanceTo(to) * 0.8)));
        }
        playSound(SoundEvents.SLIME_JUMP, 2.0F, 0.3F);
        playSound(SoundEvents.SLIME_SQUISH, 2.0F, 0.5F);
    }

    private static final double ACID_RADIUS = 4.5;

    private void tickAcid(ServerLevel level) {
        var it = globs.iterator();
        while (it.hasNext()) {
            Glob g = it.next();
            g.age++;
            double t = Math.min(1.0, g.age / (double) g.total);
            Vec3 pos = g.from.lerp(g.to, t).add(0, 4.0 * 9.0 * t * (1.0 - t), 0);
            level.sendParticles(new DustParticleOptions(new Vector3f(0.35F, 1.0F, 0.25F), 2.4F), pos.x, pos.y, pos.z, 3, 0.2, 0.2, 0.2, 0.0);
            level.sendParticles(ParticleTypes.ITEM_SLIME, pos.x, pos.y, pos.z, 3, 0.25, 0.25, 0.25, 0.02);
            if (g.age % 3 == 0) {
                ring(level, g.to, ACID_RADIUS * (0.55 + 0.45 * t), 1.0F, new Vector3f(0.35F, 1.0F, 0.25F));
                ring(level, g.to, ACID_RADIUS, 0.8F, new Vector3f(0.35F, 1.0F, 0.25F));
            }
            if (g.age < g.total) continue;
            it.remove();
            AABB box = new AABB(g.to, g.to).inflate(ACID_RADIUS, 3.0, ACID_RADIUS);
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box, p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
                if (p.position().subtract(g.to).multiply(1, 0, 1).length() > ACID_RADIUS) continue;
                p.hurt(damageSources().mobAttack(this), dmg(1.8F));
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 160, 1));
            }
            for (int i = 0; i < 60; i++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double r = random.nextDouble() * ACID_RADIUS;
                level.sendParticles(ParticleTypes.ITEM_SLIME, g.to.x + Math.cos(a) * r, g.to.y + 0.3, g.to.z + Math.sin(a) * r, 1, 0.1, 0.4, 0.1, 0.05);
            }
            level.sendParticles(ParticleTypes.EXPLOSION, g.to.x, g.to.y + 0.5, g.to.z, 3, 1.5, 0.3, 1.5, 0.0);
            level.playSound(null, BlockPosOf(g.to), SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 1.6F, 0.7F);
            level.playSound(null, BlockPosOf(g.to), SoundEvents.SLIME_SQUISH, getSoundSource(), 2.0F, 0.5F);
            pools.add(new Pool(g.to, 100));
        }
        var pit = pools.iterator();
        while (pit.hasNext()) {
            Pool pool = pit.next();
            pool.life--;
            if (pool.life % 4 == 0) {
                for (int i = 0; i < 6; i++) {
                    double a = random.nextDouble() * Math.PI * 2.0;
                    double r = random.nextDouble() * ACID_RADIUS * 0.9;
                    level.sendParticles(new DustParticleOptions(new Vector3f(0.35F, 1.0F, 0.25F), 1.6F), pool.center.x + Math.cos(a) * r, pool.center.y + 0.15, pool.center.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
                }
            }
            if (pool.life % 10 == 0) {
                AABB box = new AABB(pool.center, pool.center).inflate(ACID_RADIUS, 2.0, ACID_RADIUS);
                for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box, p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
                    if (p.position().subtract(pool.center).multiply(1, 0, 1).length() > ACID_RADIUS) continue;
                    p.hurt(damageSources().mobAttack(this), dmg(0.25F));
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 60, 1));
                }
            }
            if (pool.life <= 0) pit.remove();
        }
    }

    private static net.minecraft.core.BlockPos BlockPosOf(Vec3 v) {
        return net.minecraft.core.BlockPos.containing(v);
    }

    private void shockwave(ServerLevel level, double radius, float factor) {
        for (ServerPlayer p : players(level, radius + 1.0)) {
            Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
            if (to.length() > radius) continue;
            Vec3 dir = to.length() < 0.1 ? new Vec3(0, 0, 1) : to.normalize();
            p.hurt(damageSources().mobAttack(this), dmg(factor));
            p.push(dir.x * 1.0, 0.5, dir.z * 1.0);
            p.hurtMarked = true;
        }
        burst(level, radius);
        ring(level, position(), radius, 1.3F);
        playSound(SoundEvents.SLIME_SQUISH, 2.0F, 0.6F);
    }

    // ---- helpers ----

    private Vec3 beamEnd(ServerLevel level, Vec3 origin, Vec3 dir) {
        Vec3 end = origin.add(dir.scale(26.0));
        var hit = level.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    private void line(ServerLevel level, Vec3 origin, Vec3 dir, net.minecraft.core.particles.ParticleOptions particle, double speed) {
        Vec3 end = beamEnd(level, origin, dir);
        double len = end.subtract(origin).length();
        for (double d = 1.0; d < len; d += 1.2) {
            Vec3 p = origin.add(dir.scale(d));
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, speed);
        }
    }

    private void burst(ServerLevel level, double radius) {
        for (int i = 0; i < 40; i++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double r = random.nextDouble() * radius;
            level.sendParticles(ParticleTypes.ITEM_SLIME, getX() + Math.cos(a) * r, getY() + 0.3, getZ() + Math.sin(a) * r, 1, 0.1, 0.3, 0.1, 0.05);
        }
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.5, getZ(), 30, radius * 0.4, 0.3, radius * 0.4, 0.08);
    }

    private static void ring(ServerLevel level, Vec3 c, double radius, float size) {
        ring(level, c, radius, size, new Vector3f(0.55F, 0.2F, 0.95F));
    }

    private static void ring(ServerLevel level, Vec3 c, double radius, float size, Vector3f color) {
        if (radius < 0.3) return;
        int n = Math.max(10, (int) (radius * 8));
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2.0 / n;
            level.sendParticles(new DustParticleOptions(color, size),
                    c.x + Math.cos(a) * radius, c.y + 0.12, c.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    private List<ServerPlayer> players(ServerLevel level, double radius) {
        return level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(radius, radius, radius),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
    }

    private void face(@Nullable LivingEntity target) {
        if (target == null) return;
        float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * (180.0 / Math.PI)) - 90.0F;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    // ---- lifecycle ----

    @Override
    public void die(DamageSource source) {
        setPose(DEAD);
        globs.clear();
        pools.clear();
        super.die(source);
        if (level() instanceof ServerLevel level) {
            cores.forEach(AbyssalCoreEntity::discard);
            level.getEntitiesOfClass(AbyssalCoreEntity.class, getBoundingBox().inflate(8.0)).forEach(AbyssalCoreEntity::discard);
            bar.removeAllPlayers();
            dev.livingadventurers.abyss.AbyssalIchorCloudEntity.spawn(level, position());
            DungeonManager.onBossDeath(this, level);
        }
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= 55 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (DungeonManager.plotOf(this) == null) {
            spawnAtLocation(new ItemStack(ModRegistry.ABYSSAL_SHARD.get(), 2));
            spawnAtLocation(new ItemStack(ModRegistry.ABYSSAL_HEART.get()));
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide()) cores.forEach(AbyssalCoreEntity::discard);
        super.remove(reason);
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
        return SoundEvents.SLIME_SQUISH;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SLIME_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SLIME_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Cores", coresMask());
        tag.putBoolean("Exposed", exposed);
        tag.putBoolean("Enraged", enraged);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Cores")) entityData.set(CORES, tag.getInt("Cores"));
        exposed = tag.getBoolean("Exposed");
        enraged = tag.getBoolean("Enraged");
        introDone = true;
        if (coresMask() == 0) exposed = true;
    }
}
