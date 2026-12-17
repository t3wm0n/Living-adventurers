package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.teleport.TeleportAnchorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;

/** Renders a floating rotating violet-cyan portal ring & crystal beacon above the Teleport Anchor pad. */
public class TeleportAnchorRenderer implements BlockEntityRenderer<TeleportAnchorBlockEntity> {
    private static final ResourceLocation RING = LivingAdventurers.id("block/singularity_ring");

    public TeleportAnchorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(TeleportAnchorBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        if (be.getLevel() == null) return;
        float time = be.getLevel().getGameTime() + partialTick;
        float bob = Mth.sin(time * 0.08F) * 0.06F;

        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(RING);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));

        // Floating diamond-angled portal beacon crystal
        poseStack.pushPose();
        poseStack.translate(0.5, 0.72 + bob, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(time * 2.5F));
        poseStack.mulPose(Axis.XP.rotationDegrees(45.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(45.0F));
        box(poseStack.last(), vc, sprite, -0.10F, -0.10F, -0.10F, 0.10F, 0.10F, 0.10F, 128, 244, 255);
        poseStack.popPose();

        // Outer spinning holographic ring
        poseStack.pushPose();
        poseStack.translate(0.5, 0.72 + bob, 0.5);
        poseStack.mulPose(Axis.ZP.rotationDegrees(18.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(-time * 3.0F));
        float r = 0.34F, th = 0.025F;
        PoseStack.Pose p = poseStack.last();
        box(p, vc, sprite, -r, -th, -r,  r, th, -r + th * 2, 186, 108, 255);
        box(p, vc, sprite, -r, -th,  r - th * 2, r, th, r, 186, 108, 255);
        box(p, vc, sprite, -r, -th, -r, -r + th * 2, th, r, 186, 108, 255);
        box(p, vc, sprite,  r - th * 2, -th, -r, r, th, r, 186, 108, 255);
        poseStack.popPose();
    }

    private static void box(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                            float x0, float y0, float z0, float x1, float y1, float z1, int r, int g, int b) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        int l = LightTexture.FULL_BRIGHT;
        quad(pose, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0, u0, u1, v0, v1, l, r, g, b);
        quad(pose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0, u0, u1, v0, v1, l, r, g, b);
        quad(pose, vc, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0, 0, 1, u0, u1, v0, v1, l, r, g, b);
        quad(pose, vc, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0, 0, -1, u0, u1, v0, v1, l, r, g, b);
        quad(pose, vc, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 1, 0, 0, u0, u1, v0, v1, l, r, g, b);
        quad(pose, vc, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1, 0, 0, u0, u1, v0, v1, l, r, g, b);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, float u0, float u1, float v0, float v1,
                             int light, int r, int g, int b) {
        vc.addVertex(pose, ax, ay, az).setColor(r, g, b, 255).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, bx, by, bz).setColor(r, g, b, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, cx, cy, cz).setColor(r, g, b, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, dx, dy, dz).setColor(r, g, b, 255).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
