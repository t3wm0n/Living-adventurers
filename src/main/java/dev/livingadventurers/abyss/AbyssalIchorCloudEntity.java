package dev.livingadventurers.abyss;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Green slime haze left by the Abyssal Core Slime; up to four bottles of ichor can be drawn from it. */
public class AbyssalIchorCloudEntity extends AreaEffectCloud {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> BOTTLES =
            SynchedEntityData.defineId(AbyssalIchorCloudEntity.class, EntityDataSerializers.INT);
    private static final float START_RADIUS = 3.5F;
    private static final int LIFETIME = 600;

    public AbyssalIchorCloudEntity(EntityType<? extends AreaEffectCloud> type, Level level) {
        super(type, level);
    }

    public static void spawn(ServerLevel level, Vec3 pos) {
        AbyssalIchorCloudEntity cloud = new AbyssalIchorCloudEntity(AbyssRegistry.ICHOR_CLOUD.get(), level);
        cloud.setPos(pos.x, pos.y, pos.z);
        cloud.setRadius(START_RADIUS);
        cloud.setDuration(LIFETIME);
        cloud.setWaitTime(0);
        cloud.setRadiusPerTick(-(START_RADIUS - 0.5F) / LIFETIME);
        cloud.setParticle(new DustParticleOptions(Vec3.fromRGB24(0x2BFF6B).toVector3f(), 1.4F));
        cloud.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
        level.addFreshEntity(cloud);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BOTTLES, 4);
    }

    public int remainingBottles() {
        return entityData.get(BOTTLES);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide && tickCount % 3 == 0) {
            double r = getRadius();
            for (int i = 0; i < 2; i++) {
                double a = random.nextDouble() * Math.PI * 2;
                double d = Math.sqrt(random.nextDouble()) * r;
                level().addParticle(ParticleTypes.ITEM_SLIME, getX() + Math.cos(a) * d, getY() + 0.05, getZ() + Math.sin(a) * d, 0, 0.02, 0);
            }
        }
    }

    /** Draws one bottle; the caller has already checked that the player holds an empty glass bottle. */
    public void take(Player player, ItemStack bottle) {
        if (level().isClientSide || remainingBottles() <= 0) return;
        entityData.set(BOTTLES, remainingBottles() - 1);
        if (!player.getAbilities().instabuild) bottle.shrink(1);
        ItemStack ichor = new ItemStack(AbyssRegistry.ICHOR.get());
        if (!player.getInventory().add(ichor)) player.drop(ichor, false);
        level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 1.0F);
        if (remainingBottles() <= 0) {
            level().playSound(null, blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 0.8F);
            if (level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), 20, getRadius() / 2, 0.2, getRadius() / 2, 0.02);
            }
            discard();
        } else {
            setRadius(Math.max(0.6F, getRadius() - 0.75F));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Bottles", remainingBottles());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Bottles")) entityData.set(BOTTLES, tag.getInt("Bottles"));
    }
}
