package dev.livingadventurers.dungeon;

import dev.livingadventurers.ModRegistry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Baba Yaga's hut. While it stands only its legs can be hurt; once they break it collapses, the door opens
 * and the hearth inside takes damage. Then it rises again with new legs.
 */
public class BabaYagaHutEntity extends Monster implements GeoEntity {
    private static final int NORMAL = 0, JUMP = 1, SIT = 2, DASH = 3, KICK = 4;
    private static final int JUMP_TICKS = 36, SIT_TICKS = 300;
    private static final double LEG_HEIGHT = 3.3D;
    private static final float LEG_RATIO = 0.24F;
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(BabaYagaHutEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.baba_yaga_hut.idle");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animation.baba_yaga_hut.run");
    private static final RawAnimation JUMP_ANIM = RawAnimation.begin().thenPlay("animation.baba_yaga_hut.jump");
    private static final RawAnimation KICK_ANIM = RawAnimation.begin().thenPlay("animation.baba_yaga_hut.kick");
    private static final RawAnimation SIT_ANIM = RawAnimation.begin()
            .thenPlay("animation.baba_yaga_hut.sit_down").thenLoop("animation.baba_yaga_hut.sitting_idle");

    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.livingadventurers.baba_yaga_hut"),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_6);
    private final ServerBossEvent legBar = new ServerBossEvent(Component.translatable("boss.livingadventurers.hut_legs_bar"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
    private final Set<UUID> waveHit = new HashSet<>();
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final List<Vec3> marks = new ArrayList<>();
    private ArenaFx.Forest forest;
    private int phase = 1;
    private int stateTick;
    private int cooldown = 80;
    private boolean leaped;
    private float legHp = -1.0F;
    private int recover;
    private int combo;
    private int windup = 16;
    private boolean finisher;
    private boolean dashHit;
    private Vec3 dashDir = Vec3.ZERO;
    private int kickCd = 60;
    private int fireTick;
    private float fireOffset;
    private int waveTick;
    private Vec3 waveCenter = Vec3.ZERO;

    public BabaYagaHutEntity(EntityType<? extends BabaYagaHutEntity> type, Level level) {
        super(type, level);
        xpReward = 200;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 2100.0D)
                .add(Attributes.ATTACK_DAMAGE, 14.0D)
                .add(Attributes.ATTACK_KNOCKBACK, 1.5D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.FOLLOW_RANGE, 40.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, NORMAL);
    }

    private int state() {
        return entityData.get(STATE);
    }

    private void setState(int value) {
        entityData.set(STATE, value);
        stateTick = 0;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 5, event -> switch (state()) {
            case JUMP, KICK -> PlayState.STOP;
            case SIT -> event.setAndContinue(SIT_ANIM);
            case DASH -> event.setAndContinue(RUN);
            default -> event.setAndContinue(event.isMoving() ? RUN : IDLE);
        }));
        controllers.add(new AnimationController<>(this, "jump", 0, event -> PlayState.STOP).triggerableAnim("jump", JUMP_ANIM)
                .triggerableAnim("kick", KICK_ANIM));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new Chase(this));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 16.0F));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private static final class Chase extends MeleeAttackGoal {
        private final BabaYagaHutEntity hut;

        Chase(BabaYagaHutEntity hut) {
            super(hut, 1.0D, true);
            this.hut = hut;
        }

        @Override
        public boolean canUse() {
            return hut.state() == NORMAL && hut.recover == 0 && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return hut.state() == NORMAL && hut.recover == 0 && super.canContinueToUse();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (state() == SIT || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.getEntity() == null) {
            return super.hurt(source, amount);
        }
        if (!(level() instanceof ServerLevel level)) return false;
        if (legHp < 0) legHp = legPool();
        if (hitY(source) < getY() + LEG_HEIGHT) {
            legHp -= amount;
            playSound(SoundEvents.WOOD_BREAK, 1.2F, 0.7F);
            playSound(SoundEvents.IRON_GOLEM_DAMAGE, 1.0F, 0.6F);
            var planks = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_PLANKS.defaultBlockState());
            level.sendParticles(planks, getX(), getY() + 1.2, getZ(), 30, 1.2, 1.0, 1.2, 0.15);
            level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.5, getZ(), 12, 1.2, 1.0, 1.2, 0.3);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, getX(), getY() + 2.0, getZ(), 4, 0.8, 0.5, 0.8, 0.1);
            if (source.getEntity() instanceof ServerPlayer player) {
                player.displayClientMessage(Component.translatable("boss.livingadventurers.hut_legs", Math.max(0, Math.round(legHp * 100.0F / legPool())), Math.round(amount)), true);
            }
            if (legHp <= 0) collapse(level);
        } else {
            playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.8F);
            if (source.getEntity() instanceof ServerPlayer player) {
                player.displayClientMessage(Component.translatable("boss.livingadventurers.hut_aim_legs"), true);
            }
        }
        return false;
    }

    private float legPool() {
        return getMaxHealth() * LEG_RATIO;
    }

    private double hitY(DamageSource source) {
        if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile) return projectile.getY();
        var attacker = source.getEntity();
        Vec3 eye = attacker.getEyePosition();
        return getBoundingBox().clip(eye, eye.add(attacker.getViewVector(1.0F).scale(10.0D))).map(v -> v.y).orElse(eye.y);
    }

    private void collapse(ServerLevel level) {
        legHp = 0;
        combo = 0;
        recover = 0;
        waveTick = 0;
        setState(SIT);
        getNavigation().stop();
        setAggressive(false);
        marks.clear();
        playSound(SoundEvents.RAVAGER_ROAR, 1.5F, 0.6F);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.5F);
        shockwave(level, 6.0D, 6.0F);
        bar.getPlayers().forEach(p -> p.displayClientMessage(Component.translatable("boss.livingadventurers.hut_rest"), true));
        summonMinions(level, phase == 1 ? 1 : phase == 2 ? 2 : 4);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        bar.setProgress(Math.max(0.0F, getHealth() / getMaxHealth()));
        bar.setColor(state() == SIT ? BossEvent.BossBarColor.GREEN : phase == 3 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW);
        float ratio = getHealth() / getMaxHealth();
        int now = ratio > 0.66F ? 1 : ratio > 0.33F ? 2 : 3;
        if (now > phase) {
            phase = now;
            playSound(SoundEvents.RAVAGER_ROAR, 1.5F, 0.7F);
            DungeonData.Plot plot = DungeonManager.plotOf(this);
            if (plot != null) {
                ArenaFx.wakeTrees(level, plot, phase);
                bar.getPlayers().forEach(p -> p.displayClientMessage(Component.translatable("boss.livingadventurers.arena_hut"), true));
            }
        }
        if (forest == null) {
            DungeonData.Plot plot = DungeonManager.plotOf(this);
            if (plot != null) forest = new ArenaFx.Forest(plot);
        }
        if (forest != null) forest.tick(level, this, phase);
        if (legHp < 0) legHp = legPool();
        legBar.setProgress(Math.max(0.0F, Math.min(1.0F, legHp / legPool())));
        legBar.setVisible(state() != SIT);
        switch (state()) {
            case SIT -> tickSit(level);
            case JUMP -> tickJump(level);
            case DASH -> tickDash(level);
            case KICK -> tickKick(level);
            default -> tickNormal(level);
        }
        tickWave(level);
        if (kickCd > 0) kickCd--;
        if (phase == 3 && state() != SIT) tickFire(level);
    }

    private void tickNormal(ServerLevel level) {
        if (recover > 0) {
            recover--;
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (recover % 4 == 0) level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 6.0, getZ(), 2, 0.4, 0.2, 0.4, 0.02);
            return;
        }
        LivingEntity target = getTarget();
        if (target != null && kickCd <= 0 && Math.hypot(target.getX() - getX(), target.getZ() - getZ()) < 6.0D) {
            startKick(target);
            return;
        }
        if (target == null || --cooldown > 0) return;
        double distance = distanceTo(target);
        if (phase == 3 && distance >= 3.0D && random.nextInt(3) == 0) {
            combo = 3;
            startJump(target);
        } else if (distance >= 7.0D && distance <= 26.0D && random.nextBoolean()) {
            startDash(target);
        } else if (distance >= 3.0D) {
            startJump(target);
        }
    }

    private void startJump(LivingEntity target) {
        setState(JUMP);
        triggerAnim("jump", "jump");
        leaped = false;
        finisher = combo == 1;
        windup = combo == 1 || combo == 2 ? 8 : 16;
        marks.clear();
        marks.add(target.position());
        setAggressive(true);
    }

    private void tickJump(ServerLevel level) {
        stateTick++;
        getNavigation().stop();
        Vec3 mark = marks.isEmpty() ? position() : marks.get(0);
        if (stateTick < windup) {
            if (stateTick % 4 == 0) ring(level, mark.x, mark.y + 0.1, mark.z, finisher ? 8.0 : 4.5);
            getLookControl().setLookAt(mark.x, mark.y, mark.z);
            return;
        }
        if (!leaped) {
            leaped = true;
            Vec3 d = new Vec3(mark.x - getX(), 0, mark.z - getZ());
            double len = Math.max(1.0, d.length());
            double speed = Math.min(1.1, len / 14.0);
            setDeltaMovement(d.x / len * speed, finisher ? 1.0 : 0.75, d.z / len * speed);
            hasImpulse = true;
            playSound(SoundEvents.RAVAGER_ROAR, 1.2F, 0.7F);
            return;
        }
        if ((onGround() && stateTick > windup + 4) || stateTick >= windup + 40) {
            if (finisher) {
                shockwave(level, 9.0D, 24.0F + phase * 4.0F);
                waveCenter = position();
                waveTick = 1;
                waveHit.clear();
                playSound(SoundEvents.DRAGON_FIREBALL_EXPLODE, 2.0F, 0.6F);
            } else {
                shockwave(level, 5.0D, 12.0F + phase * 3.0F);
            }
            finisher = false;
            if (combo > 0) combo--;
            LivingEntity target = getTarget();
            if (combo > 0 && target != null) {
                startJump(target);
                return;
            }
            combo = 0;
            setState(NORMAL);
            setAggressive(false);
            cooldown = Math.max(40, 110 - phase * 20);
            marks.clear();
        }
    }

    private void startKick(LivingEntity target) {
        setState(KICK);
        triggerAnim("jump", "kick");
        dashDir = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        faceDir();
        getNavigation().stop();
        setAggressive(true);
    }

    private void tickKick(ServerLevel level) {
        stateTick++;
        getNavigation().stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        LivingEntity target = getTarget();
        if (target != null && stateTick < 12) {
            dashDir = target.position().subtract(position()).multiply(1, 0, 1).normalize();
            faceDir();
        }
        if (stateTick < 12 && stateTick % 3 == 0) {
            ring(level, getX() + dashDir.x * 4.0, getY() + 0.1, getZ() + dashDir.z * 4.0, 2.5);
        }
        if (stateTick == 12) {
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 0.8F);
            level.sendParticles(ParticleTypes.EXPLOSION, getX() + dashDir.x * 4.0, getY() + 0.5, getZ() + dashDir.z * 4.0, 4, 1.0, 0.2, 1.0, 0.0);
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(6.0, 2.0, 6.0), pl -> !pl.isSpectator() && !pl.isCreative())) {
                Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
                if (to.lengthSqr() > 1.0E-4 && to.normalize().dot(dashDir) < 0.2) continue;
                Vec3 push = to.lengthSqr() > 1.0E-4 ? to.normalize().scale(2.2) : dashDir.scale(2.2);
                p.hurt(damageSources().mobAttack(this), 16.0F + phase * 4.0F);
                p.push(push.x, 0.9, push.z);
                p.hurtMarked = true;
            }
        }
        if (stateTick >= 24) {
            setState(NORMAL);
            setAggressive(false);
            kickCd = 80;
            cooldown = Math.min(cooldown, 30);
        }
    }

    private void tickFire(ServerLevel level) {
        if (++fireTick % 12 != 0) return;
        fireOffset += 0.29F;
        final int rays = 12;
        double step = Math.PI * 2.0 / rays;
        if (forest != null) forest.burn(level, position(), fireOffset, step, 14.0);
        playSound(SoundEvents.BLAZE_SHOOT, 1.0F, 0.6F);
        for (int r = 0; r < rays; r++) {
            double a = fireOffset + r * step;
            for (int i = 2; i <= 14; i += 2) {
                level.sendParticles(ParticleTypes.FLAME, getX() + Math.cos(a) * i, getY() + 0.6, getZ() + Math.sin(a) * i, 1, 0.15, 0.15, 0.15, 0.01);
            }
            level.sendParticles(ParticleTypes.LAVA, getX() + Math.cos(a) * 3, getY() + 0.8, getZ() + Math.sin(a) * 3, 1, 0, 0, 0, 0);
        }
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(14.0, 3.0, 14.0), pl -> !pl.isSpectator() && !pl.isCreative())) {
            double dx = p.getX() - getX();
            double dz = p.getZ() - getZ();
            double dist = Math.hypot(dx, dz);
            if (dist < 1.0 || dist > 14.0) continue;
            double rel = ((Math.atan2(dz, dx) - fireOffset) % step + step) % step;
            double off = Math.min(rel, step - rel);
            if (Math.sin(off) * dist > 1.3) continue;
            p.hurt(damageSources().mobAttack(this), 7.0F);
            p.igniteForSeconds(3.0F);
        }
    }

    private void startDash(LivingEntity target) {
        setState(DASH);
        dashHit = false;
        dashDir = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        setAggressive(true);
        playSound(SoundEvents.RAVAGER_ROAR, 1.2F, 1.0F);
    }

    private void tickDash(ServerLevel level) {
        stateTick++;
        getNavigation().stop();
        LivingEntity target = getTarget();
        if (stateTick <= 20) {
            if (target != null && stateTick <= 14) dashDir = target.position().subtract(position()).multiply(1, 0, 1).normalize();
            faceDir();
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (stateTick % 2 == 0) {
                for (int i = 1; i <= 12; i++) {
                    level.sendParticles(ParticleTypes.FLAME, getX() + dashDir.x * i * 1.5, getY() + 0.2, getZ() + dashDir.z * i * 1.5, 1, 0.5, 0, 0.5, 0.0);
                }
            }
            return;
        }
        faceDir();
        setDeltaMovement(dashDir.x * 1.0, getDeltaMovement().y, dashDir.z * 1.0);
        hasImpulse = true;
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), 6, 1.5, 0.1, 1.5, 0.02);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(0.8, 0.2, 0.8), pl -> !pl.isSpectator())) {
            p.hurt(damageSources().mobAttack(this), 18.0F + phase * 4.0F);
            p.push(dashDir.x * 2.0, 0.7, dashDir.z * 2.0);
            p.hurtMarked = true;
            dashHit = true;
        }
        if (dashHit || horizontalCollision || stateTick >= 20 + 32) {
            if (horizontalCollision && !dashHit) playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.7F);
            setState(NORMAL);
            setAggressive(false);
            recover = dashHit ? 10 : 40;
            cooldown = 50;
            setDeltaMovement(0, getDeltaMovement().y, 0);
        }
    }

    private void faceDir() {
        float yaw = (float) (Mth.atan2(-dashDir.x, dashDir.z) * (180.0F / Math.PI));
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    private void tickWave(ServerLevel level) {
        if (waveTick <= 0) return;
        double radius = waveTick * 0.9;
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24.0;
            level.sendParticles(ParticleTypes.FLAME, waveCenter.x + Math.cos(a) * radius, waveCenter.y + 0.3, waveCenter.z + Math.sin(a) * radius, 1, 0.1, 0.3, 0.1, 0.01);
            if (i % 6 == 0) level.sendParticles(ParticleTypes.LAVA, waveCenter.x + Math.cos(a) * radius, waveCenter.y + 0.5, waveCenter.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(waveCenter.x - radius - 2, waveCenter.y - 1, waveCenter.z - radius - 2,
                waveCenter.x + radius + 2, waveCenter.y + 2.5, waveCenter.z + radius + 2), pl -> !pl.isSpectator())) {
            if (waveHit.contains(p.getUUID())) continue;
            double dist = Math.hypot(p.getX() - waveCenter.x, p.getZ() - waveCenter.z);
            if (Math.abs(dist - radius) > 1.6 || p.getY() > waveCenter.y + 1.0) continue;
            waveHit.add(p.getUUID());
            p.hurt(damageSources().mobAttack(this), 20.0F + phase * 4.0F);
            p.igniteForSeconds(6.0F);
            Vec3 push = new Vec3(p.getX() - waveCenter.x, 0, p.getZ() - waveCenter.z).normalize().scale(1.2);
            p.push(push.x, 0.6, push.z);
            p.hurtMarked = true;
        }
        if (++waveTick > 16) waveTick = 0;
    }

    private void tickSit(ServerLevel level) {
        stateTick++;
        getNavigation().stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 6.0, getZ(), 1, 0.3, 0.2, 0.3, 0.02);
        if (stateTick >= 60 && stateTick % 30 == 0) {
            LivingEntity target = getTarget();
            double bx = target != null ? target.getX() : getX();
            double bz = target != null ? target.getZ() : getZ();
            for (int i = 0; i < 3; i++) marks.add(new Vec3(bx + random.nextInt(9) - 4, getY(), bz + random.nextInt(9) - 4));
        }
        if (stateTick % 5 == 0) for (Vec3 m : marks) ring(level, m.x, m.y + 0.1, m.z, 2.0);
        if (stateTick % 30 == 20 && !marks.isEmpty()) {
            for (Vec3 m : marks) {
                level.sendParticles(ParticleTypes.FLAME, m.x, m.y + 0.5, m.z, 40, 1.0, 0.8, 1.0, 0.05);
                for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(m.x - 2, m.y - 2, m.z - 2, m.x + 2, m.y + 4, m.z + 2), pl -> !pl.isSpectator())) {
                    p.hurt(damageSources().mobAttack(this), 8.0F + phase * 2.0F);
                    p.igniteForSeconds(4.0F);
                }
            }
            marks.clear();
        }
        if (stateTick >= SIT_TICKS) {
            legHp = legPool();
            setState(NORMAL);
            cooldown = 40;
            marks.clear();
        }
    }

    private void shockwave(ServerLevel level, double radius, float damage) {
        if (forest != null) forest.stun(level, position(), radius, 120);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 0.6F);
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.3, getZ(), 6, radius / 2.5, 0.1, radius / 2.5, 0.0);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(radius, 3.0, radius), pl -> !pl.isSpectator())) {
            Vec3 push = p.position().subtract(position()).multiply(1, 0, 1).normalize().scale(1.1).add(0, 0.5, 0);
            p.hurt(damageSources().mobAttack(this), damage);
            p.push(push.x, push.y, push.z);
            p.hurtMarked = true;
        }
    }

    private void ring(ServerLevel level, double x, double y, double z, double radius) {
        for (int i = 0; i < 20; i++) {
            double a = i * Math.PI / 10.0;
            level.sendParticles(ParticleTypes.FLAME, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    private void summonMinions(ServerLevel level, int count) {
        int alive = level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(30.0, 8.0, 30.0), m -> m.getTags().contains("keeper_minion")).size();
        for (int i = alive; i < count; i++) {
            Mob mob = ModRegistry.SKELETON_WARRIOR.get().create(level);
            if (mob == null) continue;
            double angle = random.nextDouble() * Math.PI * 2.0;
            mob.moveTo(getX() + Math.cos(angle) * 6.0, getY(), getZ() + Math.sin(angle) * 6.0, random.nextFloat() * 360.0F, 0.0F);
            mob.addTag("keeper_minion");
            getTags().stream().filter(t -> t.startsWith(DungeonManager.GEN_TAG)).forEach(mob::addTag);
            mob.setPersistenceRequired();
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
            LivingEntity target = getTarget();
            if (target != null) mob.setTarget(target);
            level.addFreshEntity(mob);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) {
            bar.removeAllPlayers();
            legBar.removeAllPlayers();
            DungeonManager.onBossDeath(this, level);
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
        legBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
        legBar.removePlayer(player);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", phase);
        tag.putFloat("LegHp", legHp);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        phase = Math.max(1, tag.getInt("Phase"));
        legHp = tag.contains("LegHp") ? tag.getFloat("LegHp") : -1.0F;
    }
}
