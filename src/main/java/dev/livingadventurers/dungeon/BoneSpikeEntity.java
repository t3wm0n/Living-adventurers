package dev.livingadventurers.dungeon;

import dev.livingadventurers.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Purely visual cluster of bones that bursts out of the ground, stays briefly and sinks back. Damage is dealt by whoever spawns it. */
public class BoneSpikeEntity extends Entity implements GeoEntity {
    public static final int HOLD = 26;
    public static final int LIFE = 34;
    private static final EntityDataAccessor<Integer> DELAY = SynchedEntityData.defineId(BoneSpikeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SCALE = SynchedEntityData.defineId(BoneSpikeEntity.class, EntityDataSerializers.FLOAT);
    private static final RawAnimation HIDDEN = RawAnimation.begin().thenPlayAndHold("animation.bone_spike.hidden");
    private static final RawAnimation EMERGE = RawAnimation.begin().thenPlayAndHold("animation.bone_spike.emerge");
    private static final RawAnimation RETRACT = RawAnimation.begin().thenPlayAndHold("animation.bone_spike.retract");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public BoneSpikeEntity(EntityType<? extends BoneSpikeEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DELAY, 0);
        builder.define(SCALE, 1.0F);
    }

    public float scale() {
        return entityData.get(SCALE);
    }

    private int delay() {
        return entityData.get(DELAY);
    }

    @Override
    public void tick() {
        super.tick();
        int age = tickCount - delay();
        if (level() instanceof ServerLevel level) {
            if (age == 1) {
                level.playSound(null, blockPosition(), SoundEvents.BONE_BLOCK_BREAK, SoundSource.HOSTILE, 1.0F, 0.6F + random.nextFloat() * 0.3F);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()),
                        getX(), getY() + 0.2, getZ(), 6, 0.3 * scale(), 0.1, 0.3 * scale(), 0.15);
            }
            if (age > LIFE) discard();
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 0, state -> {
            int age = tickCount - delay();
            return state.setAndContinue(age < 0 ? HIDDEN : age < HOLD ? EMERGE : RETRACT);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    // ---- spawning helpers ----

    public static double groundY(ServerLevel level, Vec3 from) {
        BlockPos.MutableBlockPos p = BlockPos.containing(from).mutable();
        for (int i = 0; i < 14 && p.getY() > level.getMinBuildHeight(); i++) {
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return p.getY() + 1.0;
            p.move(0, -1, 0);
        }
        return from.y;
    }

    public static void spawn(ServerLevel level, double x, double y, double z, float scale, int delay) {
        BoneSpikeEntity e = ModRegistry.BONE_SPIKE.get().create(level);
        if (e == null) return;
        e.entityData.set(SCALE, scale);
        e.entityData.set(DELAY, delay);
        double gy = groundY(level, new Vec3(x, y + 1.5, z));
        e.moveTo(x, gy, z, level.random.nextFloat() * 360.0F, 0.0F);
        level.addFreshEntity(e);
    }

    /** One big spike in the middle plus {@code count - 1} random ones inside the radius. */
    public static void burst(ServerLevel level, Vec3 c, double radius, int count, float scale, int maxDelay) {
        spawn(level, c.x, c.y, c.z, scale * 1.4F, 0);
        for (int i = 1; i < count; i++) {
            double a = level.random.nextDouble() * Math.PI * 2.0;
            double r = Math.sqrt(level.random.nextDouble()) * radius;
            spawn(level, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, scale * (0.7F + level.random.nextFloat() * 0.4F),
                    level.random.nextInt(maxDelay + 1));
        }
    }

    public static void ring(ServerLevel level, Vec3 c, double radius, int count, float scale, int delay) {
        double off = level.random.nextDouble() * Math.PI;
        for (int i = 0; i < count; i++) {
            double a = off + i * Math.PI * 2.0 / count;
            spawn(level, c.x + Math.cos(a) * radius, c.y, c.z + Math.sin(a) * radius, scale, delay + level.random.nextInt(3));
        }
    }
}
