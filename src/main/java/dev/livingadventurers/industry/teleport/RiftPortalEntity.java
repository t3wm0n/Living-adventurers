package dev.livingadventurers.industry.teleport;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.IndustrySounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Shimmering 3D Spatial Rift Portal:
 * - KIND_A (0, Cyan) <-> KIND_B (1, Emerald): paired portals supporting vertical walls, floors, and ceilings
 * - KIND_ANCHOR (2, Violet-Gold): 30s Anchor Rift
 * - KIND_BOSS (3, Crimson Red): Cosmic Hunter boss visual portal (overhead drop portals & warp portals)
 * - Shift+RMB on any player portal cleanly dismisses it!
 */
public class RiftPortalEntity extends Entity {
    public static final int KIND_A = 0;
    public static final int KIND_B = 1;
    public static final int KIND_ANCHOR = 2;
    public static final int KIND_BOSS = 3;

    public static final int ORIENT_VERTICAL = 0;
    public static final int ORIENT_HORIZONTAL_FLOOR = 1;
    public static final int ORIENT_HORIZONTAL_CEILING = 2;

    private static final String COOLDOWN_TAG = "la_portal_cd";

    private static final EntityDataAccessor<Integer> DATA_KIND =
            SynchedEntityData.defineId(RiftPortalEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_YAW =
            SynchedEntityData.defineId(RiftPortalEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_ORIENT =
            SynchedEntityData.defineId(RiftPortalEntity.class, EntityDataSerializers.INT);

    @Nullable private UUID ownerId;
    @Nullable private UUID linkedPortalId;
    @Nullable private BlockPos anchorPos;
    @Nullable private ResourceLocation anchorDim;
    private int lifetime = 1200;

    public RiftPortalEntity(EntityType<? extends RiftPortalEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void configurePaired(UUID owner, int kind, float yaw, int orientation, int ticks) {
        this.ownerId = owner;
        this.entityData.set(DATA_KIND, kind);
        this.entityData.set(DATA_YAW, yaw);
        this.entityData.set(DATA_ORIENT, orientation);
        this.lifetime = ticks;
    }

    public void configureAnchorRift(UUID owner, BlockPos targetPos, ResourceLocation targetDim, float yaw, int ticks) {
        this.ownerId = owner;
        this.anchorPos = targetPos.immutable();
        this.anchorDim = targetDim;
        this.entityData.set(DATA_KIND, KIND_ANCHOR);
        this.entityData.set(DATA_YAW, yaw);
        this.entityData.set(DATA_ORIENT, ORIENT_VERTICAL);
        this.lifetime = ticks;
    }

    /** Visual-only Crimson Red portal spawned by Cosmic Hunter boss. */
    public void configureBossVisual(float yaw, int orientation, int ticks) {
        this.ownerId = null;
        this.entityData.set(DATA_KIND, KIND_BOSS);
        this.entityData.set(DATA_YAW, yaw);
        this.entityData.set(DATA_ORIENT, orientation);
        this.lifetime = ticks;
    }

    public void linkTo(@Nullable UUID otherId) { this.linkedPortalId = otherId; }
    public int portalKind() { return this.entityData.get(DATA_KIND); }
    public float portalYaw() { return this.entityData.get(DATA_YAW); }
    public int orientation() { return this.entityData.get(DATA_ORIENT); }
    @Nullable public UUID ownerId() { return ownerId; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, KIND_A);
        builder.define(DATA_YAW, 0.0F);
        builder.define(DATA_ORIENT, ORIENT_VERTICAL);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (portalKind() == KIND_BOSS) return InteractionResult.PASS;
        if (player.isShiftKeyDown()) {
            if (!level().isClientSide() && level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.8, getZ(), 14, 0.4, 0.6, 0.4, 0.05);
                sl.playSound(null, blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.6F, 1.5F);
                discard();
            }
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        return InteractionResult.PASS;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;
        ServerLevel sl = (ServerLevel) level();

        if (--lifetime <= 0) {
            sl.sendParticles(ParticleTypes.POOF, getX(), getY() + (orientation() == ORIENT_VERTICAL ? 1.1 : 0.2), getZ(),
                    10, 0.35, 0.5, 0.35, 0.04);
            discard();
            return;
        }

        if (tickCount % 4 == 0) {
            var pType = portalKind() == KIND_B ? ParticleTypes.HAPPY_VILLAGER
                    : portalKind() == KIND_BOSS ? ParticleTypes.CRIMSON_SPORE
                    : portalKind() == KIND_ANCHOR ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.ELECTRIC_SPARK;
            double py = orientation() == ORIENT_VERTICAL ? getY() + 1.15 : getY() + 0.15;
            sl.sendParticles(pType, getX(), py, getZ(), 3, 0.45, orientation() == ORIENT_VERTICAL ? 0.85 : 0.15, 0.45, 0.03);
        }
        if (portalKind() != KIND_BOSS && tickCount % 32 == 0) {
            IndustrySounds.playPortalHum(sl, blockPosition());
        }
        if (portalKind() == KIND_BOSS) return;

        // Teleport any player or living mob entering the portal vortex
        long now = sl.getGameTime();
        AABB box = orientation() == ORIENT_VERTICAL
                ? new AABB(getX() - 0.75, getY(), getZ() - 0.75, getX() + 0.75, getY() + 2.2, getZ() + 0.75)
                : new AABB(getX() - 0.95, getY() - 0.35, getZ() - 0.95, getX() + 0.95, getY() + 0.65, getZ() + 0.95);
        List<LivingEntity> entering = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !e.isSpectator() && now >= e.getPersistentData().getLong(COOLDOWN_TAG));

        for (LivingEntity traveler : entering) {
            if (portalKind() == KIND_ANCHOR) {
                teleportToAnchor(sl, traveler);
            } else {
                teleportToLinkedPortal(sl, traveler);
            }
        }
    }

    private void teleportToLinkedPortal(ServerLevel sl, LivingEntity traveler) {
        if (linkedPortalId == null) return;
        Entity other = sl.getEntity(linkedPortalId);
        if (!(other instanceof RiftPortalEntity dest) || !dest.isAlive()) return;

        long now = sl.getGameTime();
        traveler.getPersistentData().putLong(COOLDOWN_TAG, now + 35);

        float destYaw = dest.portalYaw();
        double exitX, exitY, exitZ;
        Vec3 exitVel = traveler.getDeltaMovement();

        if (dest.orientation() == ORIENT_HORIZONTAL_FLOOR) {
            exitX = dest.getX();
            exitY = dest.getY() + 0.35;
            exitZ = dest.getZ();
            exitVel = new Vec3(exitVel.x * 0.5, Math.max(0.62, Math.abs(exitVel.y)), exitVel.z * 0.5);
        } else if (dest.orientation() == ORIENT_HORIZONTAL_CEILING) {
            exitX = dest.getX();
            exitY = dest.getY() - traveler.getBbHeight() - 0.25;
            exitZ = dest.getZ();
            exitVel = new Vec3(exitVel.x * 0.5, -0.35, exitVel.z * 0.5);
        } else {
            double rad = Math.toRadians(destYaw);
            exitX = dest.getX() - Math.sin(rad) * 1.15;
            exitY = dest.getY() + 0.1;
            exitZ = dest.getZ() + Math.cos(rad) * 1.15;
        }

        sl.sendParticles(ParticleTypes.PORTAL, traveler.getX(), traveler.getY() + 1.0, traveler.getZ(), 24, 0.4, 0.8, 0.4, 0.2);
        traveler.teleportTo(sl, exitX, exitY, exitZ, java.util.Set.of(), destYaw, traveler.getXRot());
        traveler.setDeltaMovement(exitVel);
        traveler.hurtMarked = true;
        traveler.resetFallDistance();
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, exitX, exitY + 1.0, exitZ, 24, 0.4, 0.8, 0.4, 0.2);
        IndustrySounds.playPortalWarp(sl, BlockPos.containing(exitX, exitY, exitZ));
    }

    private void teleportToAnchor(ServerLevel sl, LivingEntity traveler) {
        if (anchorPos == null || anchorDim == null) return;
        ResourceKey<Level> targetKey = ResourceKey.create(Registries.DIMENSION, anchorDim);
        ServerLevel targetLevel = sl.getServer().getLevel(targetKey);
        if (targetLevel == null || !targetLevel.getBlockState(anchorPos).is(IndustryRegistry.TELEPORT_ANCHOR.get())) {
            discard();
            return;
        }
        traveler.getPersistentData().putLong(COOLDOWN_TAG, targetLevel.getGameTime() + 45);
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, traveler.getX(), traveler.getY() + 1.0, traveler.getZ(), 32, 0.4, 0.9, 0.4, 0.25);

        double tx = anchorPos.getX() + 0.5;
        double ty = anchorPos.getY() + 0.55;
        double tz = anchorPos.getZ() + 0.5;
        traveler.teleportTo(targetLevel, tx, ty, tz, java.util.Set.of(), traveler.getYRot(), traveler.getXRot());
        traveler.resetFallDistance();

        targetLevel.sendParticles(ParticleTypes.PORTAL, tx, ty + 1.0, tz, 40, 0.5, 0.9, 0.5, 0.3);
        IndustrySounds.playPortalWarp(targetLevel, anchorPos);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(DATA_KIND, tag.getInt("Kind"));
        entityData.set(DATA_YAW, tag.getFloat("Yaw"));
        entityData.set(DATA_ORIENT, tag.getInt("Orient"));
        lifetime = tag.getInt("Life");
        if (tag.hasUUID("Owner")) ownerId = tag.getUUID("Owner");
        if (tag.hasUUID("Linked")) linkedPortalId = tag.getUUID("Linked");
        if (tag.contains("AnchorPos")) anchorPos = BlockPos.of(tag.getLong("AnchorPos"));
        if (tag.contains("AnchorDim")) anchorDim = ResourceLocation.parse(tag.getString("AnchorDim"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Kind", portalKind());
        tag.putFloat("Yaw", portalYaw());
        tag.putInt("Orient", orientation());
        tag.putInt("Life", lifetime);
        if (ownerId != null) tag.putUUID("Owner", ownerId);
        if (linkedPortalId != null) tag.putUUID("Linked", linkedPortalId);
        if (anchorPos != null) tag.putLong("AnchorPos", anchorPos.asLong());
        if (anchorDim != null) tag.putString("AnchorDim", anchorDim.toString());
    }

    @Override public boolean isPickable() { return portalKind() != KIND_BOSS; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double dist) { return dist < 128.0 * 128.0; }
}
