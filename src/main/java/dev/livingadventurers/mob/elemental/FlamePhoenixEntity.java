package dev.livingadventurers.mob.elemental;

import dev.livingadventurers.compat.spellengine.SpellEngineCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Circles above its prey, dives with a fire burst, rains embers, and is reborn once from its ashes. */
public class FlamePhoenixEntity extends ElementalBeast {
    private Vec3 lock = Vec3.ZERO;
    private boolean reborn;
    private boolean exploded;
    private double angle;

    public FlamePhoenixEntity(EntityType<? extends FlamePhoenixEntity> type, Level level) {
        super(type, level, 12.0D);
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 100.0D).add(Attributes.ATTACK_DAMAGE, 12.0D)
                .add(Attributes.FLYING_SPEED, 0.7D).add(Attributes.MOVEMENT_SPEED, 0.4D).add(Attributes.FOLLOW_RANGE, 40.0D)
                .add(Attributes.ARMOR, 2.0D);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        return navigation;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new Hover(this));
        registerTargets();
    }

    private static final class Hover extends Goal {
        private final FlamePhoenixEntity bird;

        Hover(FlamePhoenixEntity bird) {
            this.bird = bird;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !bird.busy() && bird.getTarget() != null;
        }

        @Override
        public void tick() {
            LivingEntity target = bird.getTarget();
            if (target == null) return;
            bird.angle += 0.08;
            bird.getMoveControl().setWantedPosition(target.getX() + Math.cos(bird.angle) * 7.0, target.getY() + 5.0,
                    target.getZ() + Math.sin(bird.angle) * 7.0, 1.0D);
            bird.getLookControl().setLookAt(target, 30.0F, 30.0F);
        }
    }

    @Override
    protected Element element() {
        return Element.FLAME;
    }

    @Override
    protected String prefix() {
        return "flame_phoenix";
    }

    @Override
    protected String idleAnimation() {
        return "fly";
    }

    @Override
    protected String walkAnimation() {
        return "fly";
    }

    @Override
    protected int abilityCount() {
        return 2;
    }

    @Override
    protected String abilityName(int id) {
        return id == 0 ? "dive" : "rain";
    }

    @Override
    protected int abilityLength(int id) {
        return id == 0 ? 56 : 36;
    }

    @Override
    protected String[] spells() {
        return new String[]{"wizards:fireball", "wizards:fire_breath", "wizards:fire_meteor", "wizards:fire_wall", "wizards:fire_blast", "mrpg_lib:dragon_breath"};
    }

    @Override
    protected boolean replacedBySpells(int id) {
        return id == 1;
    }

    @Override
    protected boolean abilityUsable(int id, LivingEntity target, double distance) {
        return id == 0 ? distance >= 3 : distance <= 26 && hasLineOfSight(target);
    }

    @Override
    protected void abilityTick(ServerLevel level, LivingEntity target, int id, int t) {
        if (id == 1) {
            getLookControl().setLookAt(target, 40.0F, 40.0F);
            if (t == 14 || t == 20 || t == 26) {
                SpellEngineCompat.bolt(this, target, "fire", dmg(9.0F));
                level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.5, getZ(), 20, 0.8, 0.4, 0.8, 0.05);
            }
            return;
        }
        if (t == 1) exploded = false;
        if (t <= 20) {
            getMoveControl().setWantedPosition(target.getX(), target.getY() + 9.0, target.getZ(), 1.2D);
            if (t == 20) lock = target.position();
        } else if (t < 36) {
            ring(level, lock, 4.5);
            getMoveControl().setWantedPosition(lock.x, lock.y + 9.0, lock.z, 0.4D);
        } else if (t <= 52 && !exploded) {
            Vec3 to = lock.subtract(position());
            if (to.length() < 1.8 || onGround()) {
                exploded = true;
                explode(level);
                return;
            }
            setDeltaMovement(to.normalize().scale(1.3));
            hurtMarked = true;
            level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.5, getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        }
    }

    private void explode(ServerLevel level) {
        Vec3 c = position();
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.LAVA, c.x, c.y + 0.5, c.z, 30, 2.0, 0.3, 2.0, 0);
        playSound(SoundEvents.DRAGON_FIREBALL_EXPLODE, 1.5F, 0.8F);
        for (net.minecraft.server.level.ServerPlayer p : players(level, c, 4.5)) {
            strike(p, 18.0F);
            p.igniteForSeconds(6.0F);
        }
        setDeltaMovement(0, 0.4, 0);
    }

    @Override
    protected void abilityEnd(int id) {
        setDeltaMovement(getDeltaMovement().multiply(0.2, 0.2, 0.2));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!reborn && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && getHealth() - amount <= 0.0F && !level().isClientSide) {
            reborn = true;
            setHealth(getMaxHealth() * 0.4F);
            ((ServerLevel) level()).sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.0, getZ(), 120, 1.5, 1.0, 1.5, 0.15);
            playSound(SoundEvents.FIRECHARGE_USE, 2.0F, 0.6F);
            for (net.minecraft.server.level.ServerPlayer p : players((ServerLevel) level(), position(), 5.0)) {
                strike(p, 10.0F);
                p.igniteForSeconds(4.0F);
            }
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    public void die(DamageSource source) {
        setNoGravity(false);
        super.die(source);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Reborn", reborn);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        reborn = tag.getBoolean("Reborn");
    }
}
