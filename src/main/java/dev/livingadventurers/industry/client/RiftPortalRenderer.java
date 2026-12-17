package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.teleport.RiftPortalEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;

/**
 * Renders shimmering 3D Spatial Rift Portals in Vertical, Horizontal Floor, or Horizontal Ceiling orientation:
 * - KIND_A: Cyan / Ice Blue
 * - KIND_B: Rick & Morty Emerald-Lime
 * - KIND_ANCHOR: Violet / Gold
 * - KIND_BOSS: Cosmic Hunter Crimson-Red / Scarlet!
 */
public class RiftPortalRenderer extends EntityRenderer<RiftPortalEntity> {
    private static final ResourceLocation RING = LivingAdventurers.id("block/singularity_ring");
    private static final ResourceLocation VOID = LivingAdventurers.id("block/singularity_void");

    public RiftPortalRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(RiftPortalEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Override
    public void render(RiftPortalEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light) {
        float time = entity.tickCount + partialTick;
        int kind = entity.portalKind();
        int orient = entity.orientation();

        int r1, g1, b1, r2, g2, b2;
        if (kind == RiftPortalEntity.KIND_BOSS) {
            r1 = 232; g1 = 28;  b1 = 44;
            r2 = 255; g2 = 112; b2 = 64;
        } else if (kind == RiftPortalEntity.KIND_B) {
            r1 = 76;  g1 = 255; b1 = 112;
            r2 = 212; g2 = 255; b2 = 128;
        } else if (kind == RiftPortalEntity.KIND_ANCHOR) {
            r1 = 196; g1 = 92;  b1 = 255;
            r2 = 255; g2 = 212; b2 = 108;
        } else {
            r1 = 56;  g1 = 218; b1 = 255;
            r2 = 178; g2 = 252; b2 = 255;
        }

        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite ringSprite = atlas.apply(RING);
        TextureAtlasSprite voidSprite = atlas.apply(VOID);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));

        float pulse = 1.0F + 0.05F * Mth.sin(time * 0.22F);
        boolean horizontal = orient != RiftPortalEntity.ORIENT_VERTICAL;
        float bossScale = kind == RiftPortalEntity.KIND_BOSS ? (horizontal ? 1.55F : 1.25F) : 1.0F;

        poseStack.pushPose();
        if (horizontal) {
            poseStack.translate(0.0, orient == RiftPortalEntity.ORIENT_HORIZONTAL_CEILING ? -0.04 : 0.06, 0.0);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
        } else {
            poseStack.translate(0.0, 1.15 * bossScale, 0.0);
            poseStack.mulPose(Axis.YP.rotationDegrees(-entity.portalYaw()));
        }

        float rx = (horizontal ? 0.92F : 0.68F) * bossScale;
        float ry = (horizontal ? 0.92F : 1.12F) * bossScale;

        // Outer glowing shimmering ring
        poseStack.pushPose();
        poseStack.scale(rx * pulse, ry * pulse, 1.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(time * 4.5F));
        drawOctagonRing(poseStack.last(), vc, ringSprite, 0.90F, 1.08F, 0.02F, r1, g1, b1);
        poseStack.popPose();

        // Middle swirling inner ring (opposite spin)
        poseStack.pushPose();
        poseStack.scale(rx * 0.84F * pulse, ry * 0.84F * pulse, 1.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(-time * 6.5F));
        drawOctagonRing(poseStack.last(), vc, ringSprite, 0.62F, 0.92F, 0.04F, r2, g2, b2);
        poseStack.popPose();

        // Swirling bright vortex core disk
        poseStack.pushPose();
        poseStack.scale(rx * 0.70F, ry * 0.70F, 1.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(time * 9.0F));
        drawOctagonDisc(poseStack.last(), vc, voidSprite, 0.85F, 0.0F, (r1 + 40) / 2, (g1 + 30) / 2, (b1 + 30) / 2);
        poseStack.popPose();

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, light);
    }

    private static void drawOctagonRing(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                                        float rIn, float rOut, float z, int r, int g, int b) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        int segs = 12;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (2.0 * Math.PI * i / segs);
            float a1 = (float) (2.0 * Math.PI * (i + 1) / segs);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            int l = LightTexture.FULL_BRIGHT;
            vc.addVertex(pose, c0 * rIn,  s0 * rIn,  z).setColor(r, g, b, 255).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(pose, 0, 0, 1);
            vc.addVertex(pose, c0 * rOut, s0 * rOut, z).setColor(r, g, b, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(pose, 0, 0, 1);
            vc.addVertex(pose, c1 * rOut, s1 * rOut, z).setColor(r, g, b, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(pose, 0, 0, 1);
            vc.addVertex(pose, c1 * rIn,  s1 * rIn,  z).setColor(r, g, b, 255).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(pose, 0, 0, 1);
        }
    }

    private static void drawOctagonDisc(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                                        float rad, float z, int r, int g, int b) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        float uc = (u0 + u1) * 0.5F, vc0 = (v0 + v1) * 0.5F;
        int segs = 12;
        int l = LightTexture.FULL_BRIGHT;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (2.0 * Math.PI * i / segs);
            float a1 = (float) (2.0 * Math.PI * (i + 1) / segs);
            float c0 = Mth.cos(a0) * rad, s0 = Mth.sin(a0) * rad;
            float c1 = Mth.cos(a1) * rad, s1 = Mth.sin(a1) * rad;
            vc.addVertex(pose, 0,  0,  z).setColor(r, g, b, 255).setUv(uc, vc0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(pose, 0, 0, 1);
            vc.addVertex(pose, c0, s0, z).setColor(r, g, b, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(pose, 0, 0, 1);
            vc.addVertex(pose, c1, s1, z).setColor(r, g, b, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(pose, 0, 0, 1);
            vc.addVertex(pose, 0,  0,  z).setColor(r, g, b, 255).setUv(uc, vc0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(pose, 0, 0, 1);
        }
    }
}
