package dev.livingadventurers.dungeon;

import dev.livingadventurers.Config;
import dev.livingadventurers.ModRegistry;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Labyrinth Keeper. Its shield is fed by ward crystals on the arena pillars: break them all and it
 * drops for a few seconds, then returns with a fresh wave. Every attack is telegraphed with particles.
 */
public class KeeperEntity extends Monster implements GeoEntity {
    private enum Attack { NONE, SLAM, CHARGE, RUNES, WALLS, SHOCKWAVE, PULL, BARRAGE }

    private record Wall(BlockPos pos, int expires) {}

    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.livingadventurers.keeper"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_6);
    private final List<Wall> walls = new ArrayList<>();
    private final List<Vec3> marks = new ArrayList<>();
    private final Set<UUID> hit = new HashSet<>();
    private final List<UUID> wards = new ArrayList<>();
    private boolean wardsSpawned;
    private static final EntityDataAccessor<Boolean> SHIELD = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.keeper.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.keeper.walk");
    private static final RawAnimation STUN = RawAnimation.begin().thenPlay("animation.keeper.stun");
    private static final RawAnimation SWING = RawAnimation.begin().thenPlay("animation.keeper.melee");
    private static final RawAnimation SLAM_ANIM = RawAnimation.begin().thenPlay("animation.keeper.slam");
    private static final RawAnimation CHARGE_ANIM = RawAnimation.begin().thenPlay("animation.keeper.charge");
    private static final RawAnimation RUNES_ANIM = RawAnimation.begin().thenPlay("animation.keeper.runes");
    private static final RawAnimation WALLS_ANIM = RawAnimation.begin().thenPlay("animation.keeper.walls");
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlay("animation.keeper.roar");
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private record Crumble(net.minecraft.core.BlockPos pos, int due) {}

    private final java.util.ArrayDeque<Crumble> crumbles = new java.util.ArrayDeque<>();
    private DungeonData.Plot arena;
    private int phase = 1;
    private Attack attack = Attack.NONE;
    private int attackTick;
    private int cooldown = 80;
    private int stunned;
    private Vec3 chargeDir = Vec3.ZERO;
    private boolean again;

    public KeeperEntity(EntityType<? extends KeeperEntity> type, Level level) {
        super(type, level);
        xpReward = 200;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Config.DUNGEON_BOSS_HEALTH.get());
        setHealth(getMaxHealth());
        setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHIELD, true);
    }

    public boolean isShielded() {
        return entityData.get(SHIELD);
    }

    private void setShield(boolean value) {
        entityData.set(SHIELD, value);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5,
                state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
        controllers.add(new AnimationController<>(this, "attack", 3, state -> PlayState.STOP)
                .triggerableAnim("melee", SWING).triggerableAnim("slam", SLAM_ANIM)
                .triggerableAnim("charge", CHARGE_ANIM).triggerableAnim("runes", RUNES_ANIM)
                .triggerableAnim("walls", WALLS_ANIM).triggerableAnim("stun", STUN).triggerableAnim("roar", ROAR));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (idle()) triggerAnim("attack", "melee");
        return super.doHurtTarget(target);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 450.0D)
                .add(Attributes.ATTACK_DAMAGE, 12.0D)
                .add(Attributes.ATTACK_KNOCKBACK, 1.0D)
                .add(Attributes.ARMOR, 10.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.27D)
                .add(Attributes.FOLLOW_RANGE, 40.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new Chase(this));
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.6D));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 16.0F));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private static final class Chase extends MeleeAttackGoal {
        private final KeeperEntity keeper;

        Chase(KeeperEntity keeper) {
            super(keeper, 1.0D, true);
            this.keeper = keeper;
        }

        @Override
        public boolean canUse() {
            return keeper.idle() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return keeper.idle() && super.canContinueToUse();
        }
    }

    private boolean idle() {
        return attack == Attack.NONE && stunned == 0;
    }

    // ---- shield and damage ----

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isShielded() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (source.getEntity() instanceof ServerPlayer player) {
                player.displayClientMessage(Component.translatable("boss.livingadventurers.keeper_shielded"), true);
            }
            playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.8F);
            return false;
        }
        return super.hurt(source, amount);
    }

    private void dropShield(ServerLevel level) {
        if (!isShielded()) return;
        setShield(false);
        wards.clear();
        wardsSpawned = false;
        stunned = 140;
        triggerAnim("attack", "stun");
        attack = Attack.NONE;
        setAggressive(false);
        playSound(SoundEvents.SHIELD_BREAK, 1.5F, 0.7F);
        bar.getPlayers().forEach(p -> p.displayClientMessage(Component.translatable("boss.livingadventurers.keeper_open"), true));
    }

    private void raiseShield(ServerLevel level) {
        setShield(true);
        wardsSpawned = false;
        wards.clear();
        if (phase >= 2) summonMinions(level, phase == 2 ? 2 : 4);
    }

    private void tickWards(ServerLevel level) {
        if (tickCount % 10 != 0) return;
        if (!wardsSpawned) {
            spawnWards(level);
            return;
        }
        wards.removeIf(id -> {
            Entity entity = level.getEntity(id);
            return entity == null || !entity.isAlive();
        });
        if (wards.isEmpty()) dropShield(level);
    }

    private void spawnWards(ServerLevel level) {
        DungeonData.Plot plot = DungeonManager.plotOf(this);
        if (plot == null) return;
        BlockPos[] pillars = DungeonLayout.pillars(plot);
        int[] order = {0, 2, 4, 1, 3};
        int count = Math.min(pillars.length, phase + 2);
        wards.clear();
        for (int i = 0; i < count; i++) {
            BlockPos top = pillars[order[i]];
            WardCrystal crystal = ModRegistry.WARD_CRYSTAL.get().create(level);
            if (crystal == null) continue;
            crystal.moveTo(top.getX() + 0.5, top.getY() + 1.0, top.getZ() + 0.5, 0.0F, 0.0F);
            crystal.setup(getUUID(), phase);
            crystal.setBeamTarget(blockPosition().above(2));
            DungeonManager.stamp(crystal, plot);
            level.addFreshEntity(crystal);
            wards.add(crystal.getUUID());
            level.sendParticles(ParticleTypes.END_ROD, crystal.getX(), crystal.getY() + 1.0, crystal.getZ(), 20, 0.5, 0.5, 0.5, 0.05);
        }
        wardsSpawned = true;
        for (ServerPlayer p : bar.getPlayers()) {
            p.displayClientMessage(Component.translatable("boss.livingadventurers.keeper_wards", wards.size()), true);
        }
    }

    private void summonMinions(ServerLevel level, int count) {
        int alive = level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(30.0, 8.0, 30.0), m -> m.getTags().contains("keeper_minion")).size();
        for (int i = alive; i < count; i++) {
            Mob mob = ModRegistry.SKELETON_WARRIOR.get().create(level);
            if (mob == null) continue;
            double angle = random.nextDouble() * Math.PI * 2.0;
            mob.moveTo(getX() + Math.cos(angle) * 7.0, getY(), getZ() + Math.sin(angle) * 7.0, random.nextFloat() * 360.0F, 0.0F);
            mob.addTag("keeper_minion");
            getTags().stream().filter(t -> t.startsWith(DungeonManager.GEN_TAG)).forEach(mob::addTag);
            mob.setPersistenceRequired();
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
            LivingEntity target = getTarget();
            if (target != null) mob.setTarget(target);
            level.addFreshEntity(mob);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mob.getX(), mob.getY() + 1.0, mob.getZ(), 15, 0.4, 0.8, 0.4, 0.03);
        }
    }

    // ---- behaviour ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        bar.setProgress(Math.max(0.0F, getHealth() / getMaxHealth()));
        bar.setColor(isShielded() ? BossEvent.BossBarColor.WHITE : phase == 3 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
        expireWalls(level, false);
        if (arena == null) arena = DungeonManager.plotOf(this);
        tickCrumbles(level);
        float ratio = getHealth() / getMaxHealth();
        int now = ratio > 0.66F ? 1 : ratio > 0.33F ? 2 : 3;
        if (now > phase) {
            phase = now;
            if (arena != null && phase >= 2) {
                ArenaFx.keeperPhase(level, arena, phase);
                bar.getPlayers().forEach(p -> p.displayClientMessage(Component.translatable("boss.livingadventurers.arena_keeper"), true));
            }
            raiseShield(level);
            triggerAnim("attack", "roar");
            stunned = 40;
            attack = Attack.NONE;
            playSound(SoundEvents.RAVAGER_ROAR, 1.5F, 0.7F);
            bar.getPlayers().forEach(p -> p.displayClientMessage(Component.translatable("boss.livingadventurers.keeper_phase", phase), true));
        }
        if (isShielded()) tickWards(level);
        if (stunned > 0) {
            stunned--;
            getNavigation().stop();
            if (stunned == 0 && !isShielded()) raiseShield(level);
            return;
        }
        if (attack != Attack.NONE) {
            runAttack(level);
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || --cooldown > 0) return;
        double distance = distanceTo(target);
        List<Attack> options = new ArrayList<>();
        if (distance < 6.0D) {
            options.add(Attack.SLAM);
            options.add(Attack.SHOCKWAVE);
        } else {
            options.add(Attack.CHARGE);
        }
        if (phase >= 2) options.add(Attack.SHOCKWAVE);
        if (phase >= 2 && distance >= 4.0D) options.add(Attack.RUNES);
        if (phase >= 2 && distance >= 5.0D) options.add(Attack.BARRAGE);
        if (phase >= 2 && distance >= 6.0D) options.add(Attack.PULL);
        if (phase >= 3) options.add(Attack.WALLS);
        attack = options.get(random.nextInt(options.size()));
        attackTick = 0;
        again = false;
        triggerAnim("attack", switch (attack) {
            case SHOCKWAVE -> "slam";
            case PULL -> "roar";
            case BARRAGE -> "runes";
            default -> attack.name().toLowerCase();
        });
        setAggressive(true);
    }

    private void tickCrumbles(ServerLevel level) {
        int n = crumbles.size();
        for (int i = 0; i < n; i++) {
            Crumble c = crumbles.poll();
            if (c == null) return;
            if (tickCount < c.due() || !ArenaFx.crumble(level, c.pos(), this)) {
                crumbles.add(tickCount < c.due() ? c : new Crumble(c.pos(), tickCount + 20));
            }
        }
    }

    private void finish() {
        attack = Attack.NONE;
        attackTick = 0;
        cooldown = Math.max(30, 100 - phase * 20);
        setAggressive(false);
        marks.clear();
        hit.clear();
    }

    private void ring(ServerLevel level, double x, double y, double z, double radius) {
        for (int i = 0; i < 20; i++) {
            double a = i * Math.PI / 10.0;
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    private List<ServerPlayer> players(ServerLevel level, double radius) {
        return level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(radius, 6.0, radius),
                p -> !p.isCreative() && !p.isSpectator());
    }

    private void runAttack(ServerLevel level) {
        attackTick++;
        getNavigation().stop();
        LivingEntity target = getTarget();
        switch (attack) {
            case SLAM -> {
                if (attackTick % 4 == 0) ring(level, getX(), getY() + 0.1, getZ(), 5.5);
                if (attackTick >= 30) {
                    for (ServerPlayer p : players(level, 5.5)) {
                        if (p.distanceToSqr(this) > 5.5 * 5.5) continue;
                        p.hurt(damageSources().mobAttack(this), 10.0F + 3 * phase);
                        p.push(0.0, 0.7, 0.0);
                        p.hurtMarked = true;
                    }
                    level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 8, 2.0, 0.2, 2.0, 0);
                    playSound(SoundEvents.IRON_GOLEM_ATTACK, 2.0F, 0.6F);
                    finish();
                }
            }
            case CHARGE -> {
                if (attackTick == 1) {
                    Vec3 to = target != null ? target.position().subtract(position()) : getLookAngle();
                    chargeDir = new Vec3(to.x, 0.0, to.z).normalize();
                }
                if (attackTick <= 40) {
                    if (attackTick % 4 == 0) {
                        for (int i = 1; i <= 12; i++) {
                            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + chargeDir.x * i, getY() + 0.2,
                                    getZ() + chargeDir.z * i, 1, 0.1, 0, 0.1, 0);
                        }
                    }
                } else if (attackTick <= 54) {
                    setDeltaMovement(chargeDir.x * 0.9, getDeltaMovement().y, chargeDir.z * 0.9);
                    hurtMarked = true;
                    for (ServerPlayer p : players(level, 2.0)) {
                        if (!hit.add(p.getUUID())) continue;
                        p.hurt(damageSources().mobAttack(this), 12.0F + 2 * phase);
                        p.push(chargeDir.x * 1.2, 0.5, chargeDir.z * 1.2);
                        p.hurtMarked = true;
                    }
                } else if (phase >= 2 && !again) {
                    again = true;
                    attackTick = 0;
                    hit.clear();
                } else {
                    finish();
                }
            }
            case SHOCKWAVE -> {
                if (attackTick < 20) {
                    if (attackTick % 4 == 0) ring(level, getX(), getY() + 0.1, getZ(), 3.0);
                } else if (attackTick <= 42) {
                    double radius = (attackTick - 19) * 0.65;
                    if (phase >= 2 && arena != null) {
                        for (net.minecraft.core.BlockPos pos : ArenaFx.crackRing(level, arena, position(), radius, phase == 2 ? 0.25F : 0.4F)) {
                            crumbles.add(new Crumble(pos, tickCount + 30 + random.nextInt(25)));
                        }
                    }
                    for (int i = 0; i < 40; i++) {
                        double a = i * Math.PI / 20.0;
                        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(a) * radius, getY() + 0.2, getZ() + Math.sin(a) * radius, 1, 0.05, 0.05, 0.05, 0);
                    }
                    for (ServerPlayer p : players(level, radius + 2.0)) {
                        double d = Math.hypot(p.getX() - getX(), p.getZ() - getZ());
                        if (Math.abs(d - radius) > 1.4 || p.getY() > getY() + 1.2 || !hit.add(p.getUUID())) continue;
                        p.hurt(damageSources().mobAttack(this), 11.0F + 3 * phase);
                        p.push((p.getX() - getX()) / Math.max(d, 0.1) * 0.8, 0.6, (p.getZ() - getZ()) / Math.max(d, 0.1) * 0.8);
                        p.hurtMarked = true;
                    }
                    if (attackTick == 20) playSound(SoundEvents.IRON_GOLEM_ATTACK, 2.0F, 0.5F);
                } else {
                    finish();
                }
            }
            case PULL -> {
                if (attackTick <= 36) {
                    if (attackTick % 4 == 0) ring(level, getX(), getY() + 0.1, getZ(), Math.max(1.5, 14.0 - attackTick * 0.33));
                    for (ServerPlayer p : players(level, 16.0)) {
                        Vec3 to = position().subtract(p.position()).multiply(1, 0, 1);
                        if (to.length() < 3.0) continue;
                        Vec3 pull = to.normalize().scale(0.22);
                        p.setDeltaMovement(p.getDeltaMovement().add(pull.x, 0.0, pull.z));
                        p.hurtMarked = true;
                    }
                } else {
                    for (ServerPlayer p : players(level, 4.5)) {
                        p.hurt(damageSources().mobAttack(this), 14.0F + 3 * phase);
                        p.push(0.0, 0.8, 0.0);
                        p.hurtMarked = true;
                    }
                    level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 8, 2.0, 0.2, 2.0, 0);
                    playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 0.6F);
                    finish();
                }
            }
            case BARRAGE -> {
                if (target != null) getLookControl().setLookAt(target, 40.0F, 40.0F);
                if (attackTick >= 20 && attackTick <= 44 && attackTick % 6 == 2) {
                    Vec3 from = position().add(0.0, 2.2, 0.0);
                    for (ServerPlayer p : players(level, 26.0)) {
                        Vec3 to = p.position().add(0.0, 1.0, 0.0);
                        if (level.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                                net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) continue;
                        for (int i = 0; i <= 14; i++) {
                            Vec3 q = from.lerp(to, i / 14.0);
                            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, q.x, q.y, q.z, 1, 0, 0, 0, 0);
                        }
                        p.hurt(damageSources().mobAttack(this), 6.0F + 2 * phase);
                    }
                    playSound(SoundEvents.EVOKER_CAST_SPELL, 1.5F, 1.2F);
                }
                if (attackTick >= 50) finish();
            }
            case RUNES -> {
                if (attackTick == 1) {
                    for (ServerPlayer p : players(level, 30.0)) if (marks.size() < 4) marks.add(p.position());
                    for (int i = 0; i < 3; i++) {
                        marks.add(position().add(random.nextInt(17) - 8, 0, random.nextInt(17) - 8));
                    }
                }
                if (attackTick % 4 == 0) for (Vec3 m : marks) ring(level, m.x, m.y + 0.1, m.z, 1.8);
                if (attackTick >= 30) {
                    for (Vec3 m : marks) {
                        level.sendParticles(ParticleTypes.LAVA, m.x, m.y + 0.5, m.z, 12, 0.8, 0.2, 0.8, 0);
                        level.sendParticles(ParticleTypes.EXPLOSION, m.x, m.y + 0.5, m.z, 1, 0, 0, 0, 0);
                    }
                    for (ServerPlayer p : players(level, 40.0)) {
                        for (Vec3 m : marks) {
                            if (Math.hypot(p.getX() - m.x, p.getZ() - m.z) < 2.0) {
                                p.hurt(damageSources().mobAttack(this), 11.0F);
                                p.igniteForSeconds(3.0F);
                                break;
                            }
                        }
                    }
                    playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.5F, 0.8F);
                    finish();
                }
            }
            case WALLS -> {
                if (attackTick == 1) {
                    for (int i = 0; i < 3; i++) marks.add(position().add(random.nextInt(17) - 8, 0, random.nextInt(17) - 8));
                }
                if (attackTick % 5 == 0) for (Vec3 m : marks) ring(level, m.x, m.y + 0.1, m.z, 2.0);
                if (attackTick >= 30) {
                    for (Vec3 m : marks) placeWall(level, BlockPos.containing(m), random.nextBoolean());
                    playSound(SoundEvents.RAVAGER_ROAR, 1.5F, 0.6F);
                    finish();
                }
            }
            default -> finish();
        }
    }

    private void placeWall(ServerLevel level, BlockPos center, boolean alongX) {
        for (int along = -3; along <= 3; along++) {
            for (int up = 0; up < 3; up++) {
                BlockPos pos = center.offset(alongX ? along : 0, up, alongX ? 0 : along);
                if (!level.getBlockState(pos).isAir()) continue;
                if (!level.getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(pos).inflate(1.2)).isEmpty()) continue;
                level.setBlock(pos, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                walls.add(new Wall(pos, tickCount + 160));
            }
        }
    }

    private void expireWalls(ServerLevel level, boolean force) {
        Iterator<Wall> it = walls.iterator();
        while (it.hasNext()) {
            Wall wall = it.next();
            if (!force && tickCount < wall.expires()) continue;
            if (level.getBlockState(wall.pos()).is(Blocks.DEEPSLATE_BRICKS)) level.setBlock(wall.pos(), Blocks.AIR.defaultBlockState(), 3);
            it.remove();
        }
    }

    // ---- lifecycle ----

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) {
            expireWalls(level, true);
            bar.removeAllPlayers();
            DungeonManager.onBossDeath(this, level);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel level) expireWalls(level, true);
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
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Shielded", isShielded());
        tag.putInt("Phase", phase);
        ListTag list = new ListTag();
        for (UUID id : wards) list.add(NbtUtils.createUUID(id));
        tag.put("Wards", list);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setShield(!tag.contains("Shielded") || tag.getBoolean("Shielded"));
        phase = Math.max(1, tag.getInt("Phase"));
        wards.clear();
        for (Tag t : tag.getList("Wards", Tag.TAG_INT_ARRAY)) wards.add(NbtUtils.loadUUID(t));
        wardsSpawned = !wards.isEmpty();
    }
}
