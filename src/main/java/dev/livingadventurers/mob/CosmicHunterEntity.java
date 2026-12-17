package dev.livingadventurers.mob;

import dev.livingadventurers.Config;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.teleport.RiftPortalEntity;
import dev.livingadventurers.dungeon.ArenaFx;
import dev.livingadventurers.dungeon.DungeonData;
import dev.livingadventurers.dungeon.DungeonLayout;
import dev.livingadventurers.dungeon.DungeonManager;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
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
 * Cosmic Hunter. Blaster (single shot, rapid burst, overcharge beam), portal gun (portals over the player that drop blocks,
 * fire or lightning), gravity vortex, teleports, dash, jump slam, energy shield. At half health it enrages and hovers.
 */
public class CosmicHunterEntity extends Monster implements GeoEntity {
    private enum Act { NONE, SHOOT, BURST, BEAM, PORTAL, BARRAGE, VORTEX, TELEPORT, MELEE, SLAM, SHIELD, DASH, ENRAGE }

    private static final int NORMAL = 0, WARP = 1, SHIELD_POSE = 2, HOVER = 3;
    private static final int P_FALL = 0, P_FIRE = 1, P_BOLT = 2;
    private static final int DEATH_TICKS = 46;
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(CosmicHunterEntity.class, EntityDataSerializers.INT);

    private static final String A = "animation.cosmic_hunter.";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop(A + "idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop(A + "walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop(A + "run");
    private static final RawAnimation HOVER_IDLE = RawAnimation.begin().thenLoop(A + "hover_idle");
    private static final RawAnimation SHIELD_ANIM = RawAnimation.begin().thenLoop(A + "energy_shield_block");
    private static final RawAnimation WARP_ANIM = RawAnimation.begin().thenPlayAndHold(A + "teleport_warp");
    private static final RawAnimation DEATH_ANIM = RawAnimation.begin().thenPlayAndHold(A + "death");

    private static final Block[] FALLING = {Blocks.ANVIL, Blocks.CHIPPED_ANVIL, Blocks.CRYING_OBSIDIAN, Blocks.MAGMA_BLOCK,
            Blocks.AMETHYST_BLOCK, Blocks.END_STONE};

    private static final class Shot {
        Vec3 pos;
        final Vec3 vel;
        final float damage;
        int age;

        Shot(Vec3 pos, Vec3 vel, float damage) {
            this.pos = pos;
            this.vel = vel;
            this.damage = damage;
        }
    }

    private static final class Portal {
        final Vec3 ground;
        final int type;
        final int delay;
        int age;

        Portal(Vec3 ground, int type, int delay) {
            this.ground = ground;
            this.type = type;
            this.delay = delay;
        }

        Vec3 top() {
            return ground.add(0, 7.5, 0);
        }

        int duration() {
            return type == P_FIRE ? delay + 90 : type == P_BOLT ? delay + 26 : delay + 4;
        }
    }

    private static final class Cleanup {
        final BlockPos pos;
        final Block block;
        final long at;

        Cleanup(BlockPos pos, Block block, long at) {
            this.pos = pos;
            this.block = block;
            this.at = at;
        }
    }

    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.livingadventurers.cosmic_hunter"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_6);
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final List<Shot> shots = new ArrayList<>();
    private final List<Portal> portals = new ArrayList<>();
    private final List<Cleanup> cleanups = new ArrayList<>();
    @Nullable
    private DungeonData.Plot arena;
    @Nullable
    private ArenaFx.ShipGravity shipGravity;
    private boolean enraged;
    private Act act = Act.NONE;
    private Act last = Act.NONE;
    private Act forced = Act.NONE;
    private int actTick;
    private int cooldown = 60;
    private int shieldCd;
    private int tpCd;
    private int hurtAnimCd;
    private double orbit;
    private Vec3 aim = Vec3.ZERO;
    private Vec3 warpFrom = Vec3.ZERO;

    public CosmicHunterEntity(EntityType<? extends CosmicHunterEntity> type, net.minecraft.world.level.Level level) {
        super(type, level);
        xpReward = 300;
        var hp = getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(Config.DUNGEON_BOSS_HEALTH.get() * 2.6D);
        setHealth(getMaxHealth());
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1200.0D)
                .add(Attributes.ATTACK_DAMAGE, 22.0D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.FOLLOW_RANGE, 56.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, NORMAL);
    }

    public int poseState() {
        return entityData.get(STATE);
    }

    private void setPose(int value) {
        entityData.set(STATE, value);
    }

    // ---- animation ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5, state -> {
            if (isDeadOrDying()) return state.setAndContinue(DEATH_ANIM);
            return switch (poseState()) {
                case WARP -> state.setAndContinue(WARP_ANIM);
                case SHIELD_POSE -> state.setAndContinue(SHIELD_ANIM);
                case HOVER -> state.setAndContinue(HOVER_IDLE);
                default -> state.setAndContinue(!state.isMoving() ? IDLE
                        : getDeltaMovement().horizontalDistanceSqr() > 0.02 ? RUN : WALK);
            };
        }));
        controllers.add(new AnimationController<>(this, "action", 3, state -> PlayState.STOP)
                .triggerableAnim("shoot", once("blaster_shoot")).triggerableAnim("burst", once("blaster_rapid_burst"))
                .triggerableAnim("beam", once("blaster_overcharge_beam")).triggerableAnim("portal", once("portal_gun_fire"))
                .triggerableAnim("barrage", once("portal_barrage")).triggerableAnim("vortex", once("gravity_vortex_pull"))
                .triggerableAnim("emerge", once("teleport_emerge")).triggerableAnim("melee", once("melee_blaster_strike"))
                .triggerableAnim("slam", once("aerial_jump_slam")).triggerableAnim("dash", once("jetpack_dash"))
                .triggerableAnim("enrage", once("phase_enrage")).triggerableAnim("hurt", once("hurt")));
    }

    private static RawAnimation once(String name) {
        return RawAnimation.begin().thenPlay(A + name);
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
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 20.0F) {
            @Override
            public boolean canUse() {
                return act == Act.NONE && !enraged && super.canUse();
            }
        });
        goalSelector.addGoal(4, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return act == Act.NONE && !enraged && super.canUse();
            }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private static final class Approach extends Goal {
        private final CosmicHunterEntity boss;

        Approach(CosmicHunterEntity boss) {
            this.boss = boss;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = boss.getTarget();
            return t != null && t.isAlive() && !boss.enraged && boss.act == Act.NONE;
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
            if (boss.distanceToSqr(t) > 100.0D) boss.getNavigation().moveTo(t, 1.1D);
            else boss.getNavigation().stop();
        }
    }

    // ---- damage ----

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean bypass = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (!bypass && (poseState() == WARP || act == Act.ENRAGE)) return false;
        boolean projectile = source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile;
        if (!bypass && poseState() == SHIELD_POSE) {
            playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.7F);
            if (projectile) return false;
            amount *= 0.1F;
        } else if (!bypass && !level().isClientSide() && act == Act.NONE && source.getEntity() instanceof LivingEntity) {
            if (projectile && tpCd <= 0 && random.nextFloat() < 0.25F) begin(Act.TELEPORT);
            else if (shieldCd <= 0 && random.nextFloat() < 0.2F) begin(Act.SHIELD);
        }
        boolean result = super.hurt(source, amount);
        if (result && act == Act.NONE && hurtAnimCd <= 0 && !isDeadOrDying() && !level().isClientSide()) {
            hurtAnimCd = 20;
            triggerAnim("action", "hurt");
        }
        return result;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---- behaviour ----

    private float dmg(float factor) {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * factor;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || isDeadOrDying()) return;
        bar.setProgress(Math.max(0.0F, getHealth() / getMaxHealth()));
        bar.setColor(enraged ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
        if (arena == null) arena = DungeonManager.plotOf(this);
        if (arena != null && shipGravity == null) shipGravity = new ArenaFx.ShipGravity(arena);
        if (shipGravity != null) shipGravity.tick(level, this, enraged);
        tickShots(level);
        tickPortals(level);
        tickCleanups(level);
        if (shieldCd > 0) shieldCd--;
        if (tpCd > 0) tpCd--;
        if (hurtAnimCd > 0) hurtAnimCd--;
        LivingEntity target = getTarget();
        if (!enraged && act != Act.ENRAGE && getHealth() <= getMaxHealth() * 0.5F) {
            if (act != Act.NONE) finish(0);
            begin(Act.ENRAGE);
        }
        if (act != Act.NONE) {
            runAct(level, target);
            return;
        }
        if (enraged) hover(target);
        if (target == null || !target.isAlive() || --cooldown > 0) return;
        if (forced != Act.NONE) {
            Act next = forced;
            forced = Act.NONE;
            begin(next);
            return;
        }
        begin(choose(distanceTo(target)));
    }

    private Act choose(double dist) {
        List<Act> o = new ArrayList<>();
        if (dist < 4.5) {
            o.add(Act.MELEE);
            o.add(Act.MELEE);
            o.add(Act.VORTEX);
            o.add(Act.SLAM);
            o.add(Act.TELEPORT);
            o.add(Act.DASH);
        } else if (dist < 15) {
            o.add(Act.SHOOT);
            o.add(Act.BURST);
            o.add(Act.PORTAL);
            o.add(Act.PORTAL);
            o.add(Act.BEAM);
            o.add(Act.BARRAGE);
            o.add(Act.SLAM);
            o.add(Act.TELEPORT);
            if (dist < 11) o.add(Act.VORTEX);
        } else {
            o.add(Act.TELEPORT);
            o.add(Act.TELEPORT);
            o.add(Act.DASH);
            o.add(Act.BEAM);
            o.add(Act.BARRAGE);
            o.add(Act.PORTAL);
        }
        if (enraged) {
            o.add(Act.BARRAGE);
            o.add(Act.BARRAGE);
            o.add(Act.BURST);
        }
        o.removeIf(a -> a == last && o.size() > 1);
        if (tpCd > 0) o.removeIf(a -> a == Act.TELEPORT);
        return o.get(random.nextInt(o.size()));
    }

    private void begin(Act next) {
        act = next;
        actTick = 0;
        switch (next) {
            case SHOOT -> triggerAnim("action", "shoot");
            case BURST -> triggerAnim("action", "burst");
            case BEAM -> triggerAnim("action", "beam");
            case PORTAL -> triggerAnim("action", "portal");
            case BARRAGE -> triggerAnim("action", "barrage");
            case VORTEX -> triggerAnim("action", "vortex");
            case MELEE -> triggerAnim("action", "melee");
            case SLAM -> triggerAnim("action", "slam");
            case DASH -> triggerAnim("action", "dash");
            case SHIELD -> {
                setPose(SHIELD_POSE);
                shieldCd = 160;
            }
            case TELEPORT -> {
                warpFrom = position();
                tpCd = 90;
            }
            case ENRAGE -> {
                enraged = true;
                triggerAnim("action", "enrage");
                playSound(SoundEvents.WITHER_SPAWN, 1.5F, 1.4F);
                bar.getPlayers().forEach(p -> p.displayClientMessage(Component.translatable("boss.livingadventurers.cosmic_hunter_enrage"), true));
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
        setPose(enraged ? HOVER : NORMAL);
        setNoGravity(enraged);
        setAggressive(false);
    }

    private int pause() {
        return (enraged ? 14 : 30) + random.nextInt(enraged ? 14 : 24);
    }

    private void runAct(ServerLevel level, @Nullable LivingEntity target) {
        actTick++;
        if (!enraged) getNavigation().stop();
        if (enraged && act != Act.SLAM && act != Act.DASH && act != Act.ENRAGE && act != Act.TELEPORT) hover(target);
        switch (act) {
            case SHOOT -> {
                face(target);
                if (actTick == 5) fire(target, 0.0, 0.6F);
                if (actTick >= 12) finish(pause());
            }
            case BURST -> {
                face(target);
                if (actTick >= 5 && actTick <= 17 && (actTick - 5) % 3 == 0) fire(target, 0.12, 0.45F);
                if (actTick >= 24) finish(pause());
            }
            case BEAM -> beam(level, target);
            case PORTAL -> {
                face(target);
                if (actTick == 10 && target != null) {
                    Vec3 lead = target.position().add(target.getDeltaMovement().multiply(1, 0, 1).scale(10));
                    openPortal(level, lead, random.nextInt(enraged ? 3 : 2));
                }
                if (actTick >= 28) finish(pause());
            }
            case BARRAGE -> {
                face(target);
                if (actTick >= 8 && actTick <= 26 && (actTick - 8) % 6 == 0) barrage(level, target);
                if (actTick >= 42) finish(pause() + 10);
            }
            case VORTEX -> vortex(level, target);
            case TELEPORT -> doTeleport(level, target);
            case MELEE -> {
                face(target);
                if (actTick == 8) {
                    Vec3 look = Vec3.directionFromRotation(0, getYRot()).normalize();
                    for (ServerPlayer p : players(level, 5.0)) {
                        Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
                        if (to.length() > 4.5 || to.normalize().dot(look) < 0.2) continue;
                        p.hurt(damageSources().mobAttack(this), dmg(1.0F));
                        p.push(look.x * 1.0, 0.35, look.z * 1.0);
                        p.hurtMarked = true;
                    }
                    level.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + look.x * 2, getY() + 1.2, getZ() + look.z * 2, 3, 0.5, 0.2, 0.5, 0.0);
                    playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.5F, 0.7F);
                }
                if (actTick >= 17) {
                    if (random.nextInt(3) == 0) forced = Act.DASH;
                    finish(pause());
                }
            }
            case SLAM -> slam(level, target);
            case DASH -> {
                if (actTick == 2) dash(level, target);
                if (actTick > 2 && actTick < 12) {
                    level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.3, getZ(), 3, 0.2, 0.3, 0.2, 0.02);
                    level.sendParticles(new DustParticleOptions(new Vector3f(0.7F, 0.3F, 1.0F), 1.2F), getX(), getY() + 1.0, getZ(), 2, 0.3, 0.4, 0.3, 0);
                }
                if (actTick >= 15) finish(Math.max(6, pause() / 2));
            }
            case SHIELD -> {
                face(target);
                if (actTick % 6 == 0) {
                    level.sendParticles(new DustParticleOptions(new Vector3f(0.4F, 0.8F, 1.0F), 1.6F), getX(), getY() + 1.2, getZ(), 14, 0.9, 1.0, 0.9, 0);
                }
                if (actTick >= 32) {
                    forced = target != null && distanceTo(target) < 8.0 ? Act.VORTEX : Act.BURST;
                    finish(6);
                }
            }
            case ENRAGE -> {
                setDeltaMovement(getDeltaMovement().scale(0.5));
                if (actTick == 1 && arena != null) {
                    ArenaFx.shipAlert(level, arena);
                    bar.getPlayers().forEach(p -> p.displayClientMessage(Component.translatable("boss.livingadventurers.arena_hunter"), true));
                }
                if (actTick == 20) {
                    ring(level, position().add(0, 0.2, 0), 7.0, 2.0F, 0.8F, 0.2F, 1.0F);
                    level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1.2, getZ(), 1, 0, 0, 0, 0);
                    playSound(SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 0.8F);
                    for (ServerPlayer p : players(level, 9.0)) {
                        Vec3 away = p.position().subtract(position()).multiply(1, 0, 1).normalize();
                        p.hurt(damageSources().mobAttack(this), dmg(0.6F));
                        p.push(away.x * 1.4, 0.6, away.z * 1.4);
                        p.hurtMarked = true;
                    }
                }
                if (actTick >= 40) finish(20);
            }
            default -> finish(20);
        }
    }

    // ---- blaster ----

    private Vec3 muzzle() {
        Vec3 f = Vec3.directionFromRotation(0, yBodyRot).normalize();
        return position().add(0, 1.15, 0).add(f.scale(0.9));
    }

    private void fire(@Nullable LivingEntity target, double spread, float damage) {
        if (target == null) return;
        Vec3 from = muzzle();
        Vec3 aimAt = target.getEyePosition().subtract(0, 0.3, 0).add(target.getDeltaMovement().multiply(1, 0, 1).scale(4));
        Vec3 dir = aimAt.subtract(from).normalize();
        dir = dir.add((random.nextDouble() - 0.5) * spread, (random.nextDouble() - 0.5) * spread, (random.nextDouble() - 0.5) * spread).normalize();
        shots.add(new Shot(from, dir.scale(1.1), dmg(damage)));
        playSound(SoundEvents.BLAZE_SHOOT, 1.2F, 1.6F);
    }

    private void beam(ServerLevel level, @Nullable LivingEntity target) {
        Vec3 from = muzzle();
        if (actTick <= 10 && target != null) {
            face(target);
            Vec3 delta = target.getEyePosition().subtract(0, 0.4, 0).subtract(from);
            if (delta.lengthSqr() > 1.0E-4) aim = delta.normalize();
        }
        if (aim.lengthSqr() < 1.0E-4) aim = Vec3.directionFromRotation(0, yBodyRot).normalize();
        if (actTick <= 10) {
            if (actTick % 2 == 0) {
                double len = 4.0 + actTick * 2.2;
                for (double d = 0.5; d < len; d += 1.2) {
                    Vec3 p = from.add(aim.scale(d));
                    level.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.2F, 0.8F), 0.9F), p.x, p.y, p.z, 1, 0, 0, 0, 0);
                }
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, from.x, from.y, from.z, 4, 0.2, 0.2, 0.2, 0.1);
            }
            if (actTick == 2) playSound(SoundEvents.BEACON_ACTIVATE, 1.5F, 1.8F);
        } else if (actTick <= 29) {
            Vec3 end = from.add(aim.scale(30.0));
            Vec3 hit = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
            double len = from.distanceTo(hit);
            double step = actTick == 11 ? 0.45 : 0.85;
            for (double d = 0.0; d < len; d += step) {
                Vec3 p = from.add(aim.scale(d));
                level.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.3F, 0.9F), 1.6F), p.x, p.y, p.z, 1, 0.08, 0.08, 0.08, 0);
                if (actTick % 2 == 1) level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0.01);
            }
            if (actTick == 11 || actTick == 16 || actTick == 21 || actTick == 26) {
                float factor = actTick == 11 ? 1.1F : 0.45F;
                for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(from, hit).inflate(1.5),
                        q -> q.isAlive() && !q.isCreative() && !q.isSpectator())) {
                    Vec3 c = p.position().add(0, p.getBbHeight() / 2, 0);
                    double t = Mth.clamp(c.subtract(from).dot(aim), 0.0, len);
                    if (c.distanceTo(from.add(aim.scale(t))) <= 1.35) {
                        p.hurt(damageSources().mobAttack(this), dmg(factor));
                        p.push(aim.x * 0.6, 0.25, aim.z * 0.6);
                        p.hurtMarked = true;
                    }
                }
                level.sendParticles(ParticleTypes.EXPLOSION, hit.x, hit.y, hit.z, actTick == 11 ? 3 : 1, 0.3, 0.3, 0.3, 0.0);
                if (actTick == 11) playSound(SoundEvents.WARDEN_SONIC_BOOM, 2.0F, 1.2F);
                else playSound(SoundEvents.BEACON_AMBIENT, 1.4F, 1.6F);
            }
        } else if (actTick >= 36) {
            finish(pause() + 8);
        }
    }

    private void tickShots(ServerLevel level) {
        Iterator<Shot> it = shots.iterator();
        while (it.hasNext()) {
            Shot s = it.next();
            s.pos = s.pos.add(s.vel);
            s.age++;
            level.sendParticles(new DustParticleOptions(new Vector3f(0.25F, 0.9F, 1.0F), 1.2F), s.pos.x, s.pos.y, s.pos.z, 2, 0.04, 0.04, 0.04, 0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, s.pos.x, s.pos.y, s.pos.z, 1, 0.05, 0.05, 0.05, 0.0);
            List<ServerPlayer> hit = level.getEntitiesOfClass(ServerPlayer.class, new AABB(s.pos, s.pos).inflate(0.7),
                    p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
            BlockPos bp = BlockPos.containing(s.pos);
            boolean wall = !level.getBlockState(bp).getCollisionShape(level, bp).isEmpty();
            for (ServerPlayer p : hit) {
                p.hurt(damageSources().mobAttack(this), s.damage);
                p.push(s.vel.x * 0.3, 0.15, s.vel.z * 0.3);
                p.hurtMarked = true;
            }
            if (!hit.isEmpty() || wall || s.age > 70) {
                level.sendParticles(ParticleTypes.FLASH, s.pos.x, s.pos.y, s.pos.z, 1, 0, 0, 0, 0);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, s.pos.x, s.pos.y, s.pos.z, 8, 0.2, 0.2, 0.2, 0.2);
                it.remove();
            }
        }
    }

    // ---- portals ----

    private void barrage(ServerLevel level, @Nullable LivingEntity target) {
        List<ServerPlayer> near = players(level, 40.0);
        Vec3 center = !near.isEmpty() ? near.get(random.nextInt(near.size())).position()
                : target != null ? target.position() : position();
        double a = random.nextDouble() * Math.PI * 2;
        double r = random.nextDouble() * 3.5;
        openPortal(level, center.add(Math.cos(a) * r, 0, Math.sin(a) * r), random.nextInt(3));
    }

    private void openPortal(ServerLevel level, Vec3 near, int type) {
        if (portals.size() >= 24) return;
        BlockPos p = BlockPos.containing(near);
        for (int i = 0; i < 6 && level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.isLoaded(p); i++) p = p.below();
        for (int i = 0; i < 4 && !level.getBlockState(p).getCollisionShape(level, p).isEmpty(); i++) p = p.above();
        Portal np = new Portal(new Vec3(near.x, p.getY(), near.z), type, type == P_BOLT ? 28 : 34);
        portals.add(np);
        spawnBossRedPortal(level, np.top(), 0.0F, RiftPortalEntity.ORIENT_HORIZONTAL_CEILING, np.duration());
        playSound(SoundEvents.ENDERMAN_TELEPORT, 1.2F, 0.5F);
    }

    /** Spawns a visible shimmering Crimson Red Rift Portal for Cosmic Hunter's attacks & warps. */
    private void spawnBossRedPortal(ServerLevel level, Vec3 at, float yaw, int orientation, int durationTicks) {
        RiftPortalEntity rp = new RiftPortalEntity(IndustryRegistry.RIFT_PORTAL.get(), level);
        rp.setPos(at.x, at.y, at.z);
        rp.configureBossVisual(yaw, orientation, Math.max(20, durationTicks));
        level.addFreshEntity(rp);
    }

    private static Vector3f color(int type) {
        return type == P_FIRE ? new Vector3f(1.0F, 0.45F, 0.1F) : type == P_BOLT ? new Vector3f(0.3F, 0.9F, 1.0F) : new Vector3f(0.7F, 0.3F, 1.0F);
    }

    private void tickPortals(ServerLevel level) {
        Iterator<Portal> it = portals.iterator();
        while (it.hasNext()) {
            Portal p = it.next();
            p.age++;
            Vec3 top = p.top();
            if (p.age < p.delay) {
                if (p.age % 2 == 0) {
                    level.sendParticles(ParticleTypes.PORTAL, top.x, top.y, top.z, 10, 0.8, 0.8, 0.8, 0.6);
                    ring(level, top, 1.5 + Math.sin(p.age * 0.3) * 0.2, 1.2F, color(p.type).x, color(p.type).y, color(p.type).z);
                    ring(level, p.ground.add(0, 0.1, 0), 2.4 * Math.min(1.0, p.age / (double) p.delay + 0.3), 1.0F,
                            color(p.type).x, color(p.type).y, color(p.type).z);
                }
            } else if (p.age == p.delay) {
                trigger(level, p);
            } else {
                activeTick(level, p);
            }
            if (p.age >= p.duration()) it.remove();
        }
    }

    private void trigger(ServerLevel level, Portal p) {
        Vec3 top = p.top();
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, top.x, top.y, top.z, 30, 1.0, 1.0, 1.0, 0.3);
        if (p.type == P_FALL) {
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + random.nextDouble();
                double r = i == 0 ? 0.0 : 1.7;
                BlockPos spawn = BlockPos.containing(p.ground.x + Math.cos(a) * r, p.ground.y + 8, p.ground.z + Math.sin(a) * r);
                for (int k = 0; k < 8 && !level.getBlockState(spawn).isAir(); k++) spawn = spawn.below();
                if (!level.getBlockState(spawn).isAir()) continue;
                BlockPos land = spawn;
                for (int k = 0; k < 40 && level.getBlockState(land.below()).getCollisionShape(level, land.below()).isEmpty(); k++) land = land.below();
                Block block = FALLING[random.nextInt(FALLING.length)];
                FallingBlockEntity fb = FallingBlockEntity.fall(level, spawn, block.defaultBlockState());
                fb.dropItem = false;
                fb.setHurtsEntities(2.0F, 40);
                cleanups.add(new Cleanup(land, block, level.getGameTime() + 45));
                cleanups.add(new Cleanup(land, block, level.getGameTime() + 110));
            }
            playSound(SoundEvents.ANVIL_PLACE, 1.0F, 0.6F);
        } else if (p.type == P_FIRE) {
            playSound(SoundEvents.BLAZE_SHOOT, 1.5F, 0.5F);
        } else {
            bolt(level, p.ground);
        }
    }

    private void activeTick(ServerLevel level, Portal p) {
        int t = p.age - p.delay;
        if (p.type == P_FIRE) {
            Vec3 g = p.ground;
            level.sendParticles(ParticleTypes.FLAME, g.x, g.y + 0.2, g.z, 6, 1.3, 0.2, 1.3, 0.02);
            level.sendParticles(ParticleTypes.LAVA, g.x, g.y + 0.5, g.z, 1, 1.0, 0.3, 1.0, 0.0);
            for (double y = 0.5; y < 7.5; y += 1.5) {
                level.sendParticles(ParticleTypes.FLAME, g.x, g.y + y, g.z, 1, 0.5, 0.2, 0.5, 0.01);
            }
            if (t % 10 == 0) {
                for (ServerPlayer pl : around(level, g, 2.7)) {
                    pl.hurt(damageSources().mobAttack(this), dmg(0.22F));
                    pl.setRemainingFireTicks(100);
                }
            }
        } else if (p.type == P_BOLT && (t == 10 || t == 20)) {
            double a = random.nextDouble() * Math.PI * 2;
            bolt(level, p.ground.add(Math.cos(a) * 2.5, 0, Math.sin(a) * 2.5));
        }
    }

    private void bolt(ServerLevel level, Vec3 at) {
        LightningBolt b = EntityType.LIGHTNING_BOLT.create(level);
        if (b != null) {
            b.moveTo(at.x, at.y, at.z);
            b.setVisualOnly(true);
            level.addFreshEntity(b);
        }
        for (ServerPlayer pl : around(level, at, 2.4)) {
            pl.hurt(damageSources().mobAttack(this), dmg(1.0F));
            pl.push(0, 0.4, 0);
            pl.hurtMarked = true;
        }
    }

    private void tickCleanups(ServerLevel level) {
        Iterator<Cleanup> it = cleanups.iterator();
        long now = level.getGameTime();
        while (it.hasNext()) {
            Cleanup c = it.next();
            if (now < c.at) continue;
            if (level.isLoaded(c.pos) && level.getBlockState(c.pos).is(c.block)) {
                level.setBlock(c.pos, Blocks.AIR.defaultBlockState(), 3);
                level.sendParticles(ParticleTypes.POOF, c.pos.getX() + 0.5, c.pos.getY() + 0.5, c.pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
            }
            it.remove();
        }
    }

    private void clearAllCleanups(ServerLevel level) {
        for (Cleanup c : cleanups) {
            if (level.isLoaded(c.pos) && level.getBlockState(c.pos).is(c.block)) {
                level.setBlock(c.pos, Blocks.AIR.defaultBlockState(), 3);
                level.sendParticles(ParticleTypes.POOF, c.pos.getX() + 0.5, c.pos.getY() + 0.5, c.pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
            }
        }
        cleanups.clear();
    }

    // ---- vortex, teleport, slam, dash ----

    private void vortex(ServerLevel level, @Nullable LivingEntity target) {
        face(target);
        Vec3 core = position().add(0, 1.2, 0);
        if (actTick >= 8 && actTick < 30) {
            for (ServerPlayer p : players(level, 16.0)) {
                Vec3 pull = core.subtract(p.position().add(0, 1.0, 0));
                if (pull.length() < 1.5) continue;
                p.setDeltaMovement(p.getDeltaMovement().scale(0.6).add(pull.normalize().scale(0.35)));
                p.hurtMarked = true;
            }
            for (int i = 0; i < 3; i++) {
                double a = actTick * 0.5 + i * 2.1;
                double r = 5.0 - (actTick - 8) * 0.18;
                level.sendParticles(ParticleTypes.PORTAL, core.x + Math.cos(a) * r, core.y + Math.sin(a * 0.7), core.z + Math.sin(a) * r, 4, 0.1, 0.1, 0.1, 0.5);
            }
            if (actTick % 8 == 0) ring(level, position().add(0, 0.2, 0), 6.0, 1.0F, 0.6F, 0.2F, 1.0F);
        } else if (actTick == 31) {
            ring(level, position().add(0, 0.2, 0), 5.0, 1.8F, 0.8F, 0.4F, 1.0F);
            level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1.0, getZ(), 6, 1.5, 0.5, 1.5, 0.0);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.8F, 1.0F);
            for (ServerPlayer p : players(level, 6.0)) {
                Vec3 away = p.position().subtract(position()).multiply(1, 0, 1).normalize();
                p.hurt(damageSources().mobAttack(this), dmg(1.1F));
                p.push(away.x * 1.2, 0.5, away.z * 1.2);
                p.hurtMarked = true;
            }
        }
        if (actTick >= 40) finish(pause());
    }

    private void doTeleport(ServerLevel level, @Nullable LivingEntity target) {
        face(target);
        if (actTick == 1) {
            setPose(WARP);
            setDeltaMovement(Vec3.ZERO);
            playSound(SoundEvents.PORTAL_TRAVEL, 0.6F, 1.8F);
            spawnBossRedPortal(level, position(), getYRot(), RiftPortalEntity.ORIENT_VERTICAL, 34);
        }
        if (actTick < 19) {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.2, getZ(), 12, 0.5, 0.9, 0.5, 0.2);
        } else if (actTick == 19) {
            Vec3 dest = target != null ? findSpot(level, target) : position();
            level.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.2, getZ(), 40, 0.5, 1.0, 0.5, 0.8);
            moveTo(dest.x, dest.y, dest.z, getYRot(), getXRot());
            getNavigation().stop();
            setDeltaMovement(Vec3.ZERO);
            spawnBossRedPortal(level, dest, getYRot(), RiftPortalEntity.ORIENT_VERTICAL, 34);
            level.sendParticles(ParticleTypes.PORTAL, dest.x, dest.y + 1.2, dest.z, 40, 0.5, 1.0, 0.5, 0.8);
            playSound(SoundEvents.ENDERMAN_TELEPORT, 1.5F, 0.7F);
            setPose(enraged ? HOVER : NORMAL);
            triggerAnim("action", "emerge");
        } else if (actTick > 19) {
            face(target);
            if (actTick >= 36) {
                if (target != null && random.nextInt(3) > 0) forced = random.nextBoolean() ? Act.BURST : Act.PORTAL;
                finish(4);
            }
        }
    }

    private boolean inArenaBounds(Vec3 v) {
        if (arena == null) return true;
        BlockPos c = DungeonLayout.arenaCenter(arena);
        double half = DungeonLayout.arenaSize(arena) / 2.0 - 2.0;
        double floor = DungeonLayout.arenaFloor(arena);
        return Math.abs(v.x - (c.getX() + 0.5)) <= half
                && Math.abs(v.z - (c.getZ() + 0.5)) <= half
                && v.y >= floor + 0.9 && v.y <= floor + DungeonLayout.arenaHeight(arena) - 3.5;
    }

    private Vec3 findSpot(ServerLevel level, LivingEntity t) {
        for (int i = 0; i < 24; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double r = i < 18 ? 6 + random.nextDouble() * 9 : 3 + random.nextDouble() * 2;
            double x = t.getX() + Math.cos(a) * r;
            double z = t.getZ() + Math.sin(a) * r;
            if (enraged) {
                double hy = arena != null ? DungeonLayout.arenaFloor(arena) + 4.5 : t.getY() + 3.5;
                Vec3 v = new Vec3(x, hy, z);
                if (inArenaBounds(v) && fits(level, v)) return v;
                continue;
            }
            for (int dy = 5; dy >= -8; dy--) {
                Vec3 v = new Vec3(x, t.getY() + dy, z);
                if (inArenaBounds(v) && level.isLoaded(BlockPos.containing(v)) && fits(level, v) && !fits(level, v.add(0, -0.6, 0))) return v;
            }
        }
        return position();
    }

    private boolean fits(ServerLevel level, Vec3 dest) {
        return level.noCollision(this, getBoundingBox().move(dest.subtract(position())));
    }

    private void slam(ServerLevel level, @Nullable LivingEntity target) {
        if (actTick < 6) face(target);
        if (actTick == 6) {
            setNoGravity(false);
            Vec3 d = target != null ? target.position().subtract(position()) : Vec3.ZERO;
            Vec3 h = new Vec3(d.x, 0, d.z);
            if (enraged || position().y > (target != null ? target.getY() + 2.0 : 0)) {
                Vec3 dive = d.lengthSqr() > 0.01 ? d.normalize().scale(1.1) : new Vec3(0, -1, 0);
                setDeltaMovement(dive.x, Math.min(dive.y, -0.5), dive.z);
            } else {
                Vec3 v = h.lengthSqr() > 0.01 ? h.normalize().scale(Math.min(0.95, h.length() * 0.09)) : Vec3.ZERO;
                setDeltaMovement(v.x, 0.85, v.z);
            }
            hasImpulse = true;
            playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.5F, 0.8F);
        }
        if (actTick > 6 && actTick < 30) {
            level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.1, getZ(), 3, 0.3, 0.2, 0.3, 0.02);
        }
        if ((actTick > 10 && onGround()) || actTick >= 50) {
            if (onGround()) {
                ring(level, position().add(0, 0.2, 0), 5.0, 1.8F, 1.0F, 0.5F, 0.2F);
                level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 6, 2.0, 0.3, 2.0, 0.0);
                playSound(SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 0.7F);
                for (ServerPlayer p : players(level, 6.0)) {
                    Vec3 away = p.position().subtract(position()).multiply(1, 0, 1).normalize();
                    p.hurt(damageSources().mobAttack(this), dmg(1.2F));
                    p.push(away.x * 1.3, 0.7, away.z * 1.3);
                    p.hurtMarked = true;
                }
            }
            finish(pause());
        }
    }

    private void dash(ServerLevel level, @Nullable LivingEntity target) {
        Vec3 dir;
        if (target == null) {
            dir = Vec3.directionFromRotation(0, getYRot());
        } else {
            Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
            to = to.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, getYRot()) : to.normalize();
            if (distanceTo(target) > 9.0) dir = to;
            else {
                Vec3 side = new Vec3(-to.z, 0, to.x).scale(random.nextBoolean() ? 1 : -1);
                dir = side.add(to.scale(-0.4)).normalize();
            }
        }
        setDeltaMovement(dir.x * 1.4, 0.15, dir.z * 1.4);
        hasImpulse = true;
        playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.2F, 1.2F);
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.5, getZ(), 10, 0.3, 0.3, 0.3, 0.05);
    }

    // ---- flight ----

    private void hover(@Nullable LivingEntity target) {
        setNoGravity(true);
        if (target == null || !target.isAlive()) {
            setDeltaMovement(getDeltaMovement().scale(0.85));
            return;
        }
        orbit += 0.03;
        double gx = target.getX() + Math.cos(orbit) * 9.0;
        double gz = target.getZ() + Math.sin(orbit) * 9.0;
        double gy = target.getY() + 3.5;
        if (arena != null) {
            BlockPos c = DungeonLayout.arenaCenter(arena);
            double half = DungeonLayout.arenaSize(arena) / 2.0 - 2.5;
            double floor = DungeonLayout.arenaFloor(arena);
            gx = Mth.clamp(gx, c.getX() + 0.5 - half, c.getX() + 0.5 + half);
            gz = Mth.clamp(gz, c.getZ() + 0.5 - half, c.getZ() + 0.5 + half);
            gy = Mth.clamp(gy, floor + 3.5, floor + DungeonLayout.arenaHeight(arena) - 4.0);
        }
        Vec3 d = new Vec3(gx, gy, gz).subtract(position());
        double len = d.length();
        Vec3 want = len < 0.05 ? Vec3.ZERO : d.scale(Math.min(0.4, len * 0.08) / len);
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

    private static List<ServerPlayer> around(ServerLevel level, Vec3 c, double radius) {
        return level.getEntitiesOfClass(ServerPlayer.class, new AABB(c.x - radius, c.y - 1.0, c.z - radius, c.x + radius, c.y + 4.0, c.z + radius),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && p.position().subtract(c).multiply(1, 0, 1).length() <= radius);
    }

    private static void ring(ServerLevel level, Vec3 c, double radius, float size, float r, float g, float b) {
        int n = Math.max(10, (int) (radius * 8));
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2.0 / n;
            level.sendParticles(new DustParticleOptions(new Vector3f(r, g, b), size),
                    c.x + Math.cos(a) * radius, c.y, c.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    // ---- lifecycle ----

    @Override
    public void die(DamageSource source) {
        setNoGravity(false);
        shots.clear();
        portals.clear();
        setPose(NORMAL);
        super.die(source);
        if (level() instanceof ServerLevel server) {
            if (shipGravity != null) shipGravity.deactivateAll(server);
            bar.removeAllPlayers();
            DungeonManager.onBossDeath(this, server);
        }
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        if (level() instanceof ServerLevel server) {
            tickCleanups(server);
            if (deathTime >= DEATH_TICKS && !isRemoved()) {
                clearAllCleanups(server);
                level().broadcastEntityEvent(this, (byte) 60);
                remove(Entity.RemovalReason.KILLED);
            }
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (level() instanceof ServerLevel server) {
            clearAllCleanups(server);
            if (shipGravity != null) shipGravity.deactivateAll(server);
        }
        super.remove(reason);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        if (DungeonManager.plotOf(this) == null) {
            spawnAtLocation(new ItemStack(ModRegistry.SINGULARITY_CORE.get()));
            spawnAtLocation(new ItemStack(ModRegistry.VOID_ALLOY_PLATE.get(), 2));
            spawnAtLocation(new ItemStack(ModRegistry.RIFT_MICROCHIP.get(), 2));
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
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Enraged", enraged);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        enraged = tag.getBoolean("Enraged");
        setNoGravity(enraged);
        setPose(enraged ? HOVER : NORMAL);
    }
}

