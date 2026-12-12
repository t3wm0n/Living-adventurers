package dev.livingadventurers.dungeon;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/** Invisible hitbox that follows one core of the Abyssal Core Slime; the slime model draws the core itself. */
public class AbyssalCoreEntity extends Mob {
    private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(AbyssalCoreEntity.class, EntityDataSerializers.INT);
    /** Hitbox centres in the slime's local space: left, up, forward (blocks). */
    static final double[][] CLOSED = {{0.0, 1.06, 0.44}, {-0.5, 0.94, -0.19}, {0.5, 0.94, -0.19}, {0.0, 1.5, -0.06}};
    static final double[][] OPENED = {{0.0, 0.94, 1.12}, {-2.94, 0.81, -0.5}, {2.94, 0.81, -0.5}, {0.0, 1.25, 0.81}};
    private static final EntityDataAccessor<Boolean> OPEN = SynchedEntityData.defineId(AbyssalCoreEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private UUID ownerId;
    @Nullable
    private AbyssalCoreSlimeEntity owner;

    public AbyssalCoreEntity(EntityType<? extends AbyssalCoreEntity> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        noPhysics = true;
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 100.0D).add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    static AbyssalCoreEntity create(AbyssalCoreSlimeEntity boss, int index, float health) {
        AbyssalCoreEntity core = dev.livingadventurers.ModRegistry.ABYSSAL_CORE.get().create(boss.level());
        if (core == null) return null;
        core.owner = boss;
        core.ownerId = boss.getUUID();
        core.entityData.set(INDEX, index);
        core.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        core.setHealth(health);
        core.setPersistenceRequired();
        core.follow(boss);
        return core;
    }

    void setOpenFlag(boolean value) {
        entityData.set(OPEN, value);
    }

    public int index() {
        return entityData.get(INDEX);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(INDEX, 0);
        builder.define(OPEN, false);
    }

    private void follow(AbyssalCoreSlimeEntity boss) {
        int i = Math.floorMod(index(), 4);
        double t = boss.splitBlend();
        double[] o = {Mth.lerp(t, CLOSED[i][0], OPENED[i][0]), Mth.lerp(t, CLOSED[i][1], OPENED[i][1]), Mth.lerp(t, CLOSED[i][2], OPENED[i][2])};
        float yaw = boss.getYRot() * ((float) Math.PI / 180F);
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 left = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
        double bob = Math.sin((boss.tickCount + index() * 13) * 0.14) * 0.12;
        Vec3 p = boss.position().add(left.scale(o[0])).add(fwd.scale(o[2])).add(0, o[1] + bob, 0);
        setPos(p.x, p.y - getBbHeight() / 2.0, p.z);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;
        if (owner == null && ownerId != null && level() instanceof ServerLevel sl && sl.getEntity(ownerId) instanceof AbyssalCoreSlimeEntity boss) owner = boss;
        if (owner == null || !owner.isAlive()) {
            discard();
            return;
        }
        follow(owner);
        entityData.set(OPEN, owner.coresOpen());
        if (owner.coresOpen() && tickCount % 4 == 0 && level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.55, getZ(), 2, 0.35, 0.35, 0.35, 0.01);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean bypass = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (!bypass && (owner == null || source.getEntity() == owner || !entityData.get(OPEN))) return false;
        boolean hit = super.hurt(source, amount);
        if (hit && owner != null && level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.5, getZ(), 10, 0.4, 0.4, 0.4, 0.2);
            playSound(SoundEvents.AMETHYST_BLOCK_HIT, 1.2F, 0.7F + random.nextFloat() * 0.3F);
            owner.flinch();
        }
        return hit;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (owner != null && level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.5, getZ(), 40, 0.5, 0.5, 0.5, 0.25);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.5, getZ(), 30, 0.5, 0.5, 0.5, 0.15);
            playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0F, 0.5F);
            playSound(SoundEvents.GLASS_BREAK, 1.5F, 0.6F);
            owner.coreBroken(this);
        }
    }

    @Override
    public void tickDeath() {
        if (!level().isClientSide() && !isRemoved()) remove(RemovalReason.KILLED);
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return entityData.get(OPEN) && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) {
        return !effect.is(net.minecraft.world.effect.MobEffects.POISON) && super.canBeAffected(effect);
    }

    @Override
    public void knockback(double strength, double x, double z) {}

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public Iterable<ItemStack> getArmorSlots() {
        return java.util.List.of();
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {}

    @Override
    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {}
}
