package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.HandRollingMillBlock;
import dev.livingadventurers.industry.HandRollingMillBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Renders the animated 3D crank handle on the side of the Hand Rolling Mill (rotating smoothly while cranking,
 * using proper atlas UVs with zero overflow) and the flattening ingot sliding between the rollers.
 */
public class HandRollingMillRenderer implements BlockEntityRenderer<HandRollingMillBlockEntity> {
    private static final ResourceLocation FRAME = LivingAdventurers.id("block/hand_rolling_mill_frame");
    private static final ResourceLocation ROLLER = LivingAdventurers.id("block/hand_rolling_mill_roller");
    private static final ResourceLocation HANDLE = LivingAdventurers.id("block/hand_rolling_mill_handle");

    public HandRollingMillRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(HandRollingMillBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        Direction facing = be.getBlockState().hasProperty(HandRollingMillBlock.FACING)
                ? be.getBlockState().getValue(HandRollingMillBlock.FACING)
                : Direction.NORTH;
        float angle = be.interpolatedRollerAngle(partialTick);

        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite frameSprite = atlas.apply(FRAME);
        TextureAtlasSprite rollerSprite = atlas.apply(ROLLER);
        TextureAtlasSprite handleSprite = atlas.apply(HANDLE);

        // 1. Rotating side crank hub, arm & wooden grip handle (pivoted on upper roller axis)
        poseStack.pushPose();
        poseStack.translate(0.5, 0.59375, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        poseStack.mulPose(Axis.XP.rotationDegrees(angle));
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));

        // Axle stub sticking out of the right side frame (x = 0.4375 .. 0.52)
        box(pose, vc, rollerSprite, 0.435F, -0.06F, -0.06F, 0.525F, 0.06F, 0.06F, light);
        // Crank lever arm extending radially upward from the axle
        box(pose, vc, frameSprite, 0.505F, -0.05F, -0.045F, 0.575F, 0.28F, 0.045F, light);
        // Turned oak wooden grip sticking outward from the end of the lever arm
        box(pose, vc, handleSprite, 0.565F, 0.19F, -0.05F, 0.745F, 0.285F, 0.05F, light);
        poseStack.popPose();

        // 2. Workpiece ingot sliding & flattening across the roller nip
        ItemStack stack = be.workpiece();
        if (stack.isEmpty()) return;
        float frac = be.progressFraction();
        poseStack.pushPose();
        poseStack.translate(0.5, 0.45, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        poseStack.translate(0.0, 0.0, -0.18 + frac * 0.36);
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
        float stretch = 0.52F + frac * 0.18F;
        float thickness = Math.max(0.18F, 0.65F - frac * 0.45F);
        poseStack.scale(0.52F, stretch, thickness);

        Minecraft.getInstance().getItemRenderer().renderStatic(
                stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, poseStack, buffer, be.getLevel(), 0);
        poseStack.popPose();
    }

    private static void box(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                            float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        quad(pose, vc, s, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0,  0,  1,  0, light);
        quad(pose, vc, s, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1,  0, -1,  0, light);
        quad(pose, vc, s, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1,  0,  0,  1, light);
        quad(pose, vc, s, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0,  0,  0, -1, light);
        quad(pose, vc, s, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0,  1,  0,  0, light);
        quad(pose, vc, s, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1,  0,  0, light);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, int light) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        vc.addVertex(pose, ax, ay, az).setColor(255, 255, 255, 255).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, bx, by, bz).setColor(255, 255, 255, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, cx, cy, cz).setColor(255, 255, 255, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, dx, dy, dz).setColor(255, 255, 255, 255).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
