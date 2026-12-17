package dev.livingadventurers.industry.teleport;

import dev.livingadventurers.dungeon.DungeonProtection;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.IndustrySounds;
import dev.livingadventurers.industry.gear.RfItemUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dual-mode Portal Gun controller:
 * - Mode 1 (Portal A <-> B): LMB shoots Cyan Portal A, RMB shoots Emerald Portal B (up to 48 blocks, 5,000 RF).
 * - Mode 2 (Anchor Rift): opens a 3D Violet Rift Portal right in front of the player linked to a powered Teleport Anchor
 *   (100,000-250,000 RF same dim / 350,000 RF cross-dim; Anchor itself MUST have at least 50% of the RF cost!).
 * - Blocked inside uncleared dungeons via DungeonProtection.isLocked().
 */
public final class TeleportHelper {
    public static final int PAIRED_PORTAL_RF = 5_000;
    public static final int BASE_SAME_DIM_RF = 100_000;
    public static final int RF_PER_BLOCK = 25;
    public static final int MAX_SAME_DIM_RF = 250_000;
    public static final int CROSS_DIM_RF = 350_000;

    private static final Map<UUID, UUID> PORTAL_A = new ConcurrentHashMap<>();
    private static final Map<UUID, UUID> PORTAL_B = new ConcurrentHashMap<>();

    public static int computeCost(BlockPos from, ResourceLocation fromDim, BlockPos to, ResourceLocation toDim) {
        if (!fromDim.equals(toDim)) return CROSS_DIM_RF;
        double dist = Math.sqrt(from.distSqr(to));
        return Math.min(MAX_SAME_DIM_RF, BASE_SAME_DIM_RF + (int) Math.round(dist * RF_PER_BLOCK));
    }

    /** Mode 1: Fire paired Portal A (Cyan, kind=0) or Portal B (Emerald, kind=1) at raycast target. */
    public static void shootPairedPortal(ServerPlayer player, int kind) {
        ItemStack gun = findManipulator(player);
        if (gun.isEmpty()) return;
        ServerLevel sl = player.serverLevel();

        if (!player.isCreative() && DungeonProtection.isLocked(sl, player.blockPosition())) {
            player.displayClientMessage(Component.translatable("msg.livingadventurers.portal.dungeon_blocked")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(48.0));
        BlockHitResult hit = sl.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            player.displayClientMessage(Component.translatable("msg.livingadventurers.portal.no_surface")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        BlockPos spawnBlock = hit.getBlockPos().relative(hit.getDirection());
        if (!player.isCreative() && DungeonProtection.isLocked(sl, spawnBlock)) {
            player.displayClientMessage(Component.translatable("msg.livingadventurers.portal.dungeon_blocked")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!player.isCreative() && !RfItemUtil.consume(gun, PAIRED_PORTAL_RF)) {
            player.displayClientMessage(Component.translatable("msg.livingadventurers.teleport.no_energy", PAIRED_PORTAL_RF)
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        // Orientation matches the exact surface clicked: Floor/Ceiling -> horizontal, Side wall -> vertical!
        Direction face = hit.getDirection();
        int orientation = face == Direction.UP ? RiftPortalEntity.ORIENT_HORIZONTAL_FLOOR
                : face == Direction.DOWN ? RiftPortalEntity.ORIENT_HORIZONTAL_CEILING
                : RiftPortalEntity.ORIENT_VERTICAL;

        double px = hit.getLocation().x + face.getStepX() * (orientation == RiftPortalEntity.ORIENT_VERTICAL ? 0.14 : 0.0);
        double py = orientation == RiftPortalEntity.ORIENT_HORIZONTAL_FLOOR ? spawnBlock.getY()
                : orientation == RiftPortalEntity.ORIENT_HORIZONTAL_CEILING ? (hit.getBlockPos().getY())
                : spawnBlock.getY();
        double pz = hit.getLocation().z + face.getStepZ() * (orientation == RiftPortalEntity.ORIENT_VERTICAL ? 0.14 : 0.0);
        float yaw = face.getAxis().isHorizontal() ? face.toYRot() : (player.getYRot() + 180.0F);

        Map<UUID, UUID> ownMap = kind == RiftPortalEntity.KIND_A ? PORTAL_A : PORTAL_B;
        Map<UUID, UUID> otherMap = kind == RiftPortalEntity.KIND_A ? PORTAL_B : PORTAL_A;

        UUID prevId = ownMap.remove(player.getUUID());
        if (prevId != null) {
            Entity old = sl.getEntity(prevId);
            if (old != null) old.discard();
        }

        RiftPortalEntity portal = new RiftPortalEntity(IndustryRegistry.RIFT_PORTAL.get(), sl);
        portal.setPos(px, py, pz);
        portal.configurePaired(player.getUUID(), kind, yaw, orientation, 1200);

        UUID otherId = otherMap.get(player.getUUID());
        if (otherId != null && sl.getEntity(otherId) instanceof RiftPortalEntity other && other.isAlive()) {
            portal.linkTo(other.getUUID());
            other.linkTo(portal.getUUID());
        }

        sl.addFreshEntity(portal);
        ownMap.put(player.getUUID(), portal.getUUID());

        sl.sendParticles(kind == RiftPortalEntity.KIND_A ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.HAPPY_VILLAGER,
                px, py + 1.1, pz, 20, 0.4, 0.8, 0.4, 0.08);
        IndustrySounds.playPortalShot(sl, spawnBlock, false);
        player.displayClientMessage(Component.translatable(kind == RiftPortalEntity.KIND_A
                ? "msg.livingadventurers.portal.opened_a" : "msg.livingadventurers.portal.opened_b")
                .withStyle(kind == RiftPortalEntity.KIND_A ? ChatFormatting.AQUA : ChatFormatting.GREEN), true);
    }

    /** Mode 2: Binds anchor and spawns a 30s 3D Violet Rift Portal right in front of the player (NO instant teleport!). */
    public static void openAnchorRift(ServerPlayer player, BlockPos targetPos, ResourceLocation dimId) {
        ItemStack gun = findManipulator(player);
        if (gun.isEmpty()) return;
        ServerLevel sl = player.serverLevel();

        if (!player.isCreative() && DungeonProtection.isLocked(sl, player.blockPosition())) {
            player.displayClientMessage(Component.translatable("msg.livingadventurers.portal.dungeon_blocked")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        MinecraftServer server = player.server;
        TeleportNetworkData data = TeleportNetworkData.get(server);
        TeleportNetworkData.Entry entry = data.find(targetPos, dimId);
        if (entry == null) {
            player.displayClientMessage(Component.translatable("msg.livingadventurers.teleport.missing")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        ResourceKey<Level> targetKey = ResourceKey.create(Registries.DIMENSION, dimId);
        ServerLevel targetLevel = server.getLevel(targetKey);
        if (targetLevel == null || !targetLevel.getBlockState(targetPos).is(IndustryRegistry.TELEPORT_ANCHOR.get())) {
            data.remove(targetPos, dimId);
            player.displayClientMessage(Component.translatable("msg.livingadventurers.teleport.missing")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        // Save bound anchor on the Portal Gun for quick Shift+RMB activation later!
        gun.set(IndustryRegistry.BOUND_ANCHOR_POS.get(), targetPos.immutable());
        gun.set(IndustryRegistry.BOUND_ANCHOR_DIM.get(), dimId);
        gun.set(IndustryRegistry.BOUND_ANCHOR_NAME.get(), entry.name());

        int totalCost = computeCost(player.blockPosition(), sl.dimension().location(), targetPos, dimId);
        int anchorMinShare = totalCost / 2; // Anchor itself MUST be powered with at least 50% of cost!

        TeleportAnchorBlockEntity anchorBe = targetLevel.getBlockEntity(targetPos) instanceof TeleportAnchorBlockEntity be ? be : null;
        int anchorRf = anchorBe != null ? anchorBe.energy().getEnergyStored() : 0;
        int gunRf = RfItemUtil.getEnergy(gun);

        if (!player.isCreative()) {
            if (anchorRf < anchorMinShare) {
                player.displayClientMessage(Component.translatable("msg.livingadventurers.teleport.anchor_low_rf", anchorMinShare)
                        .withStyle(ChatFormatting.RED), true);
                return;
            }
            if ((long) gunRf + anchorRf < totalCost) {
                player.displayClientMessage(Component.translatable("msg.livingadventurers.teleport.no_energy", totalCost)
                        .withStyle(ChatFormatting.RED), true);
                return;
            }
            int fromAnchor = Math.min(anchorRf, Math.max(anchorMinShare, totalCost - gunRf));
            int fromGun = totalCost - fromAnchor;
            if (fromAnchor > 0 && anchorBe != null) anchorBe.energy().consumeEnergyInternal(fromAnchor);
            if (fromGun > 0) RfItemUtil.consume(gun, fromGun);
        }

        // Spawn a visible shimmering 3D Violet Rift Portal 2.6 blocks in front of the player!
        Vec3 horizLook = new Vec3(player.getLookAngle().x, 0.0, player.getLookAngle().z);
        if (horizLook.lengthSqr() < 0.01) horizLook = new Vec3(0, 0, 1);
        horizLook = horizLook.normalize();
        Vec3 spawn = player.position().add(horizLook.scale(2.6));

        RiftPortalEntity rift = new RiftPortalEntity(IndustryRegistry.RIFT_PORTAL.get(), sl);
        rift.setPos(spawn.x, player.getY(), spawn.z);
        rift.configureAnchorRift(player.getUUID(), targetPos, dimId, player.getYRot() + 180.0F, 600);
        sl.addFreshEntity(rift);

        player.closeContainer();
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, spawn.x, player.getY() + 1.1, spawn.z, 36, 0.5, 0.9, 0.5, 0.2);
        IndustrySounds.playPortalShot(sl, BlockPos.containing(spawn), true);
        player.displayClientMessage(Component.translatable("msg.livingadventurers.portal.rift_opened", entry.name())
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    /** Closes all active Rift Portals (paired A/B & anchor rifts) belonging to this player. */
    public static void dismissAllPortals(ServerPlayer player) {
        int removed = 0;
        UUID uid = player.getUUID();
        PORTAL_A.remove(uid);
        PORTAL_B.remove(uid);
        for (ServerLevel lvl : player.server.getAllLevels()) {
            for (RiftPortalEntity rp : lvl.getEntities(IndustryRegistry.RIFT_PORTAL.get(),
                    e -> e.portalKind() != RiftPortalEntity.KIND_BOSS && uid.equals(e.ownerId()))) {
                lvl.sendParticles(ParticleTypes.POOF, rp.getX(), rp.getY() + 0.8, rp.getZ(), 12, 0.35, 0.5, 0.35, 0.04);
                rp.discard();
                removed++;
            }
        }
        if (removed > 0) {
            player.serverLevel().playSound(null, player.blockPosition(),
                    net.minecraft.sounds.SoundEvents.BEACON_DEACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS, 0.7F, 1.4F);
            player.displayClientMessage(Component.translatable("msg.livingadventurers.portal.dismissed", removed)
                    .withStyle(ChatFormatting.YELLOW), true);
        } else {
            player.displayClientMessage(Component.translatable("msg.livingadventurers.portal.none_active")
                    .withStyle(ChatFormatting.GRAY), true);
        }
    }

    public static ItemStack findManipulator(ServerPlayer player) {
        if (player.getMainHandItem().is(IndustryRegistry.PORTAL_MANIPULATOR.get())) return player.getMainHandItem();
        if (player.getOffhandItem().is(IndustryRegistry.PORTAL_MANIPULATOR.get())) return player.getOffhandItem();
        for (ItemStack s : player.getInventory().items) {
            if (s.is(IndustryRegistry.PORTAL_MANIPULATOR.get())) return s;
        }
        return ItemStack.EMPTY;
    }

    private TeleportHelper() {}
}
