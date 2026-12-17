package dev.livingadventurers.industry.gear;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.teleport.PortalManipulatorItem;
import dev.livingadventurers.industry.teleport.RiftPortalEntity;
import dev.livingadventurers.industry.teleport.TeleportAnchorBlockEntity;
import dev.livingadventurers.industry.teleport.TeleportHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Registers client->server payloads for Jetpack/Exosuit flight, Portal Gun LMB/menu, & Teleport Anchor Network. */
public final class IndustryNetwork {
    public record JetpackControlPayload(boolean thrusting, boolean dash, boolean toggleHover) implements CustomPacketPayload {
        public static final Type<JetpackControlPayload> TYPE = new Type<>(LivingAdventurers.id("jetpack_control"));
        public static final StreamCodec<RegistryFriendlyByteBuf, JetpackControlPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, JetpackControlPayload::thrusting,
                ByteBufCodecs.BOOL, JetpackControlPayload::dash,
                ByteBufCodecs.BOOL, JetpackControlPayload::toggleHover,
                JetpackControlPayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record PortalLeftClickPayload(boolean openMenu) implements CustomPacketPayload {
        public static final Type<PortalLeftClickPayload> TYPE = new Type<>(LivingAdventurers.id("portal_lmb"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PortalLeftClickPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, PortalLeftClickPayload::openMenu,
                PortalLeftClickPayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record TeleportJumpPayload(BlockPos targetPos, ResourceLocation dimensionId) implements CustomPacketPayload {
        public static final Type<TeleportJumpPayload> TYPE = new Type<>(LivingAdventurers.id("teleport_jump"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TeleportJumpPayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, TeleportJumpPayload::targetPos,
                ResourceLocation.STREAM_CODEC, TeleportJumpPayload::dimensionId,
                TeleportJumpPayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record PortalDismissPayload(boolean all) implements CustomPacketPayload {
        public static final Type<PortalDismissPayload> TYPE = new Type<>(LivingAdventurers.id("portal_dismiss"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PortalDismissPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, PortalDismissPayload::all,
                PortalDismissPayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record AnchorRenamePayload(BlockPos anchorPos, String name) implements CustomPacketPayload {
        public static final Type<AnchorRenamePayload> TYPE = new Type<>(LivingAdventurers.id("anchor_rename"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AnchorRenamePayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, AnchorRenamePayload::anchorPos,
                ByteBufCodecs.STRING_UTF8, AnchorRenamePayload::name,
                AnchorRenamePayload::new
        );
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(JetpackControlPayload.TYPE, JetpackControlPayload.STREAM_CODEC, (payload, ctx) ->
                ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        GearEvents.handleJetpackPacket(sp, payload.thrusting(), payload.dash(), payload.toggleHover());
                    }
                }));
        registrar.playToServer(PortalLeftClickPayload.TYPE, PortalLeftClickPayload.STREAM_CODEC, (payload, ctx) ->
                ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        ItemStack gun = TeleportHelper.findManipulator(sp);
                        if (gun.isEmpty()) return;
                        if (payload.openMenu()) PortalManipulatorItem.openAnchorMenu(sp, gun);
                        else TeleportHelper.shootPairedPortal(sp, RiftPortalEntity.KIND_A);
                    }
                }));
        registrar.playToServer(TeleportJumpPayload.TYPE, TeleportJumpPayload.STREAM_CODEC, (payload, ctx) ->
                ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        TeleportHelper.openAnchorRift(sp, payload.targetPos(), payload.dimensionId());
                    }
                }));
        registrar.playToServer(PortalDismissPayload.TYPE, PortalDismissPayload.STREAM_CODEC, (payload, ctx) ->
                ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) {
                        TeleportHelper.dismissAllPortals(sp);
                    }
                }));
        registrar.playToServer(AnchorRenamePayload.TYPE, AnchorRenamePayload.STREAM_CODEC, (payload, ctx) ->
                ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp && sp.distanceToSqr(payload.anchorPos().getCenter()) <= 64.0) {
                        if (sp.serverLevel().getBlockEntity(payload.anchorPos()) instanceof TeleportAnchorBlockEntity be) {
                            be.setAnchorName(payload.name());
                        }
                    }
                }));
    }

    private IndustryNetwork() {}
}
