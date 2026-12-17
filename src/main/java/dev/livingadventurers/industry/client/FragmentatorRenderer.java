package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.machine.FragmentatorBlockEntity;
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

/** Renders counter-rotating dual shredder drums in the Fragmentator's open hopper bay + live side I/O port overlays. */
public class FragmentatorRenderer implements BlockEntityRenderer<FragmentatorBlockEntity> {
    private static final ResourceLocation DRUM = LivingAdventurers.id("block/fragmentator_drum");

    public FragmentatorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(FragmentatorBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        SideOverlayRenderer.render(be.getLevel(), be.getBlockPos(), be, poseStack, buffer);
        MiniAddonRenderer.render(be.addonMountFace(), be, poseStack, buffer);
        if (be.getLevel() == null) return;

        Direction facing = be.facing();
        float time = be.getLevel().getGameTime() + partialTick;
        float angle = be.isWorking() ? (time * 22.0F) % 360.0F : 0.0F;

        TextureAtlasSprite drumSprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(DRUM);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));

        for (int side : new int[]{-1, 1}) {
            poseStack.pushPose();
            poseStack.translate(0.5, 0.78, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
            poseStack.translate(0.0, 0.0, side * 0.16);
            poseStack.mulPose(Axis.XP.rotationDegrees(side * angle));
            box(poseStack.last(), vc, drumSprite, -0.32F, -0.10F, -0.10F, 0.32F, 0.10F, 0.10F, light);
            poseStack.popPose();
        }

        ItemStack stack = be.inputItem();
        if (!stack.isEmpty()) {
            poseStack.pushPose();
            float jitter = be.isWorking() ? (float) Math.sin(time * 2.4F) * 0.025F : 0.0F;
            poseStack.translate(0.5 + jitter, 0.88, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(time * (be.isWorking() ? 8.0F : 1.5F)));
            poseStack.scale(0.42F, 0.42F, 0.42F);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED,
                    light, OverlayTexture.NO_OVERLAY, poseStack, buffer, be.getLevel(), 0);
            poseStack.popPose();
        }
    }

    private static void box(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                            float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        quad(pose, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0,  0,  1,  0, u0, u1, v0, v1, light);
        quad(pose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1,  0, -1,  0, u0, u1, v0, v1, light);
        quad(pose, vc, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1,  0,  0,  1, u0, u1, v0, v1, light);
        quad(pose, vc, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0,  0,  0, -1, u0, u1, v0, v1, light);
        quad(pose, vc, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0,  1,  0,  0, u0, u1, v0, v1, light);
        quad(pose, vc, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1,  0,  0, u0, u1, v0, v1, light);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, float u0, float u1, float v0, float v1, int light) {
        vc.addVertex(pose, ax, ay, az).setColor(255, 255, 255, 255).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, bx, by, bz).setColor(255, 255, 255, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, cx, cy, cz).setColor(255, 255, 255, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, dx, dy, dz).setColor(255, 255, 255, 255).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
