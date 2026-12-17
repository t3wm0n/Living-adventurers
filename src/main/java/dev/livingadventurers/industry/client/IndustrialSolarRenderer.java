package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.energy.IndustrialSolarBlock;
import dev.livingadventurers.industry.energy.IndustrialSolarBlockEntity;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Renders the 2x2x2 Industrial Solar Array with armored plinth, hydraulic mast, and sun-tracking photovoltaic wings! */
public class IndustrialSolarRenderer implements BlockEntityRenderer<IndustrialSolarBlockEntity> {
    private static final ResourceLocation PLATE = LivingAdventurers.id("block/assembler_plate");
    private static final ResourceLocation TRIM = LivingAdventurers.id("block/assembler_trim");
    private static final ResourceLocation CELL = LivingAdventurers.id("block/solar_panel_top");
    private static final ResourceLocation GLOW = LivingAdventurers.id("block/assembler_laser");

    public IndustrialSolarRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public AABB getRenderBoundingBox(IndustrialSolarBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(2.5, 2.5, 2.5);
    }

    @Override
    public void render(IndustrialSolarBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        BlockState state = be.getBlockState();
        if (!state.getValue(IndustrialSolarBlock.FORMED) || !state.getValue(IndustrialSolarBlock.MASTER)) return;

        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite plate = atlas.apply(PLATE);
        TextureAtlasSprite trim = atlas.apply(TRIM);
        TextureAtlasSprite cell = atlas.apply(CELL);
        TextureAtlasSprite glow = atlas.apply(GLOW);

        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
        poseStack.pushPose();
        poseStack.translate(0.0F, -1.0F, 0.0F);
        PoseStack.Pose basePose = poseStack.last();

        // 1. Armored 2x2 Base Pedestal (y = 0 .. 0.42)
        box(basePose, vc, trim,  0.02F, 0.002F, 0.02F, 1.98F, 0.16F, 1.98F, light, 235, 240, 248);
        box(basePose, vc, plate, 0.14F, 0.16F,  0.14F, 1.86F, 0.42F, 1.86F, light, 240, 246, 255);
        box(basePose, vc, glow,  0.22F, 0.24F,  0.12F, 1.78F, 0.32F, 1.88F, LightTexture.FULL_BRIGHT, 72, 224, 255);

        // 2. Central Hydraulic Mast (y = 0.42 .. 1.32)
        box(basePose, vc, trim,  0.76F, 0.42F, 0.76F, 1.24F, 1.34F, 1.24F, light, 250, 252, 255);
        box(basePose, vc, plate, 0.84F, 1.34F, 0.84F, 1.16F, 1.56F, 1.16F, light, 235, 242, 252);

        // 3. Sun-Tracking Tilted Photovoltaic Array (tilts gently east -> west with time of day!)
        float sunAngle = level.getTimeOfDay(partialTick); // 0 = noon, 0.25 = sunset, 0.75 = sunrise
        float tilt = Mth.clamp(Mth.sin(sunAngle * Mth.TWO_PI) * 28.0F, -26.0F, 26.0F);
        if (!level.isDay()) tilt = 0.0F;

        poseStack.pushPose();
        poseStack.translate(1.0F, 1.56F, 1.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(-tilt));
        PoseStack.Pose wing = poseStack.last();

        // Outer structural wing frame
        box(wing, vc, trim, -0.96F, -0.08F, -0.96F, 0.96F, 0.06F, 0.96F, light, 245, 250, 255);
        // 4 gleaming photovoltaic tiles tiled cleanly on top of the frame
        for (float wx : new float[]{-0.90F, 0.04F}) {
            for (float wz : new float[]{-0.90F, 0.04F}) {
                box(wing, vc, cell, wx, 0.04F, wz, wx + 0.86F, 0.11F, wz + 0.86F, LightTexture.FULL_BRIGHT, 255, 255, 255);
            }
        }
        poseStack.popPose();
        poseStack.popPose();
    }

    private static void box(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                            float x0, float y0, float z0, float x1, float y1, float z1, int light, int r, int g, int b) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        quad(pose, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0, 0, 1, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0, 0, -1, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 1, 0, 0, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1, 0, 0, u0, u1, v0, v1, light, r, g, b);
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
