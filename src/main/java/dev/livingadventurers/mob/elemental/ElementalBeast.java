package dev.livingadventurers.mob.elemental;

import dev.livingadventurers.Config;
import dev.livingadventurers.compat.mrpg.MobSpells;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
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

import java.util.List;

/**
 * Mini-boss beast of one element. Subclasses define their abilities; this class schedules them,
 * keeps the boss bar and plays the matching trigger animation (named animation.&lt;prefix&gt;.&lt;ability&gt;).
 */
public abstract class ElementalBeast extends Monster implements GeoEntity {
    public enum Element {
        STORM("lightning", BossEvent.BossBarColor.YELLOW, ParticleTypes.ELECTRIC_SPARK),
        FLAME("fire", BossEvent.BossBarColor.RED, ParticleTypes.FLAME),
        FROST("frost", BossEvent.BossBarColor.BLUE, ParticleTypes.SNOWFLAKE),
        SOUL("soul", BossEvent.BossBarColor.GREEN, ParticleTypes.SOUL_FIRE_FLAME),
        ARCANE("arcane", BossEvent.BossBarColor.PINK, ParticleTypes.REVERSE_PORTAL);

        public final String school;
        final BossEvent.BossBarColor color;
        final ParticleOptions particle;

        Element(String school, BossEvent.BossBarColor color, ParticleOptions particle) {
            this.school = school;
            this.color = color;
            this.particle = particle;
        }
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar;
    private int ability = -1;
    private int abilityTime;
    private int cooldown = 60;
    private boolean spellsReady;
    private int spellCount;

    protected ElementalBeast(EntityType<? extends ElementalBeast> type, Level level, double damage) {
        super(type, level);
        xpReward = 120;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Config.ELEMENTAL_HEALTH.get());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage * Config.ELEMENTAL_DAMAGE.get());
        setHealth(getMaxHealth());
        bar = new ServerBossEvent(getDisplayName(), element().color, BossEvent.BossBarOverlay.PROGRESS);
    }

    protected abstract Element element();

    protected abstract String prefix();

    protected abstract int abilityCount();

    protected abstract String abilityName(int id);

    protected abstract int abilityLength(int id);

    protected abstract boolean abilityUsable(int id, LivingEntity target, double distance);

    protected abstract void abilityTick(ServerLevel level, LivingEntity target, int id, int t);

    protected void abilityEnd(int id) {}

    /** Spell Engine spell ids this beast casts through More RPG Library. */
    protected String[] spells() {
        return new String[0];
    }

    /** Custom ability that is superseded by real spells when they are available. */
    protected boolean replacedBySpells(int id) {
        return false;
    }

    protected void onBite(LivingEntity target) {}

    protected String idleAnimation() {
        return "idle";
    }

    protected String walkAnimation() {
        return "walk";
    }

    protected final boolean busy() {
        return ability >= 0;
    }

    // ---- helpers ----

    protected final float dmg(float base) {
        return (float) (base * Config.ELEMENTAL_DAMAGE.get());
    }

    protected final boolean strike(LivingEntity target, float base) {
        return target.hurt(damageSources().mobAttack(this), dmg(base));
    }

    protected final void ring(ServerLevel level, Vec3 c, double radius) {
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12.0;
            level.sendParticles(element().particle, c.x + Math.cos(a) * radius, c.y + 0.1, c.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    protected final void line(ServerLevel level, Vec3 from, Vec3 dir, double length) {
        for (int i = 1; i <= length; i++) {
            level.sendParticles(element().particle, from.x + dir.x * i, from.y + 0.3, from.z + dir.z * i, 1, 0.1, 0.05, 0.1, 0);
        }
    }

    protected final List<ServerPlayer> players(ServerLevel level, Vec3 c, double radius) {
        return level.getEntitiesOfClass(ServerPlayer.class, new net.minecraft.world.phys.AABB(c.x - radius, c.y - 4, c.z - radius, c.x + radius, c.y + 5, c.z + radius),
                p -> !p.isCreative() && !p.isSpectator() && Math.hypot(p.getX() - c.x, p.getZ() - c.z) <= radius);
    }

    protected final Vec3 flatToward(Entity target) {
        Vec3 d = new Vec3(target.getX() - getX(), 0.0D, target.getZ() - getZ());
        return d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
    }

    // ---- goals ----

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new BeastMelee(this));
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.7D));
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 16.0F));
        registerTargets();
    }

    protected final void registerTargets() {
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private static final class BeastMelee extends MeleeAttackGoal {
        private final ElementalBeast beast;

        BeastMelee(ElementalBeast beast) {
            super(beast, 1.1D, true);
            this.beast = beast;
        }

        @Override
        public boolean canUse() {
            return !beast.busy() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return !beast.busy() && super.canContinueToUse();
        }
    }

    // ---- ability scheduling ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        bar.setProgress(Math.max(0.0F, getHealth() / getMaxHealth()));
        if (!spellsReady) {
            spellsReady = true;
            spellCount = MobSpells.install(this, goalSelector, 1, java.util.Arrays.asList(spells()), 14.0D * Config.ELEMENTAL_DAMAGE.get());
        }
        LivingEntity target = getTarget();
        if (ability >= 0) {
            abilityTime++;
            if (target == null || !target.isAlive()) {
                endAbility();
                return;
            }
            abilityTick(level, target, ability, abilityTime);
            if (abilityTime >= abilityLength(ability)) endAbility();
            return;
        }
        if (target == null || --cooldown > 0 || MobSpells.isCasting(this)) return;
        double distance = distanceTo(target);
        int count = abilityCount();
        int first = random.nextInt(count);
        for (int i = 0; i < count; i++) {
            int id = (first + i) % count;
            if (spellCount > 0 && replacedBySpells(id)) continue;
            if (!abilityUsable(id, target, distance)) continue;
            ability = id;
            abilityTime = 0;
            getNavigation().stop();
            triggerAnim("act", abilityName(id));
            return;
        }
        cooldown = 20;
    }

    private void endAbility() {
        int id = ability;
        ability = -1;
        abilityTime = 0;
        cooldown = 50 + random.nextInt(40);
        abilityEnd(id);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        triggerAnim("act", "bite");
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) onBite(living);
        return hit;
    }

    // ---- boss bar ----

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
    public void setCustomName(Component name) {
        super.setCustomName(name);
        bar.setName(getDisplayName());
    }

    @Override
    public void remove(RemovalReason reason) {
        bar.removeAllPlayers();
        super.remove(reason);
    }

    // ---- animation ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String p = "animation." + prefix() + ".";
        RawAnimation idle = RawAnimation.begin().thenLoop(p + idleAnimation());
        RawAnimation walk = RawAnimation.begin().thenLoop(p + walkAnimation());
        controllers.add(new AnimationController<>(this, "move", 4, state -> state.setAndContinue(state.isMoving() ? walk : idle)));
        AnimationController<ElementalBeast> act = new AnimationController<>(this, "act", 2, state -> PlayState.STOP);
        act.triggerableAnim("bite", RawAnimation.begin().thenPlay(p + "bite"));
        for (int i = 0; i < abilityCount(); i++) {
            act.triggerableAnim(abilityName(i), RawAnimation.begin().thenPlay(p + abilityName(i)));
        }
        controllers.add(act);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    public boolean isPushable() {
        return !busy() && super.isPushable();
    }
}
