package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.machine.AtomicAssemblerBlock;
import dev.livingadventurers.industry.machine.AtomicAssemblerBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Renders the flagship 4x4x4 Atomic Assembler as a panoramic industrial 3D-Printer & Replicator:
 * - Sculpted 4x4x4 chassis with 1:1 pixel-accurate tiled UVs
 * - Four 2x2 translucent Tungsten Glass walls revealing the 2x2x2 print chamber
 * - Animated X-Y-Z 3D-printer gantry bridge, print head, plasma laser beam (cyan / crimson),
 *   and layer-by-layer vertically growing printed object + glowing horizontal scanline ring
 * - Rear 2x2 Mini-Addon mounting panel with live 3D 1/4-block modules
 */
public class AtomicAssemblerRenderer implements BlockEntityRenderer<AtomicAssemblerBlockEntity> {
    private static final ResourceLocation PLATE = LivingAdventurers.id("block/assembler_plate");
    private static final ResourceLocation TRIM = LivingAdventurers.id("block/assembler_trim");
    private static final ResourceLocation LASER = LivingAdventurers.id("block/assembler_laser");
    private static final ResourceLocation CTRL_FRONT = LivingAdventurers.id("block/atomic_assembler_front");
    private static final ResourceLocation ADDON_GRID = LivingAdventurers.id("block/addon_grid_2x2");
    private static final ResourceLocation GLASS = LivingAdventurers.id("block/tungsten_glass");

    public AtomicAssemblerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public int getViewDistance() { return 128; }

    @Override
    public AABB getRenderBoundingBox(AtomicAssemblerBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(5.0, 5.0, 5.0);
    }

    @Override
    public void render(AtomicAssemblerBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        SideOverlayRenderer.render(level, be.getBlockPos(), be, poseStack, buffer);

        BlockState state = level.getBlockState(be.getBlockPos());
        if (!state.hasProperty(AtomicAssemblerBlock.FORMED) || !state.getValue(AtomicAssemblerBlock.FORMED)) return;

        Direction front = be.facing();
        Direction back = front.getOpposite();
        Direction right = front.getCounterClockWise();
        int ctrlLx = be.controllerLocalX();
        boolean working = be.isWorking();
        boolean rep = be.activeMode() == AtomicAssemblerBlockEntity.MODE_REPLICATION;
        float time = level.getGameTime() + partialTick;
        float prog = be.progressFraction();

        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite plate = atlas.apply(PLATE);
        TextureAtlasSprite trim = atlas.apply(TRIM);
        TextureAtlasSprite laser = atlas.apply(LASER);
        TextureAtlasSprite ctrlFront = atlas.apply(CTRL_FRONT);
        TextureAtlasSprite addonGrid = atlas.apply(ADDON_GRID);
        TextureAtlasSprite glass = atlas.apply(GLASS);

        BlockPos midPos = be.localToWorld(1, 2, 1);
        int ambient = LevelRenderer.getLightColor(level, midPos);
        int[] lights = {ambient, ambient, ambient, ambient, ambient, ambient};
        int[] fullBright = {LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT,
                LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT};

        int lr = rep ? 255 : 120;
        int lg = rep ? 78 : 246;
        int lb = rep ? 104 : 255;

        // Render Mini-Addons on the exact rear-panel block in world-relative coordinates first
        BlockPos rearPanelPos = be.addonPanelBlockPos();
        poseStack.pushPose();
        poseStack.translate(rearPanelPos.getX() - be.getBlockPos().getX(),
                rearPanelPos.getY() - be.getBlockPos().getY(),
                rearPanelPos.getZ() - be.getBlockPos().getZ());
        MiniAddonRenderer.render(be.addonMountFace(), be, poseStack, buffer);
        poseStack.popPose();

        // Now transform into 4x4x4 local center coordinates:
        // local X in [-2..2], local Y in [0..4], local Z in [-2..2] (+Z is front)
        double offsetRight = 1.5 - ctrlLx; // +0.5 when ctrlLx=1, -0.5 when ctrlLx=2
        double offsetBack = 1.5;
        poseStack.pushPose();
        poseStack.translate(
                0.5 + right.getStepX() * offsetRight + back.getStepX() * offsetBack,
                0.0,
                0.5 + right.getStepZ() * offsetRight + back.getStepZ() * offsetBack);
        poseStack.mulPose(Axis.YP.rotationDegrees(-front.toYRot()));
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));

        // 1. Massive 4x4 Base Chassis (y = 0 .. 1.0)
        tiledBox(pose, vc, trim,  -2.00F, 0.002F, -2.00F, 2.00F, 0.16F, 2.00F, lights, 235, 240, 248);
        tiledBox(pose, vc, plate, -1.96F, 0.16F,  -1.96F, 1.96F, 0.90F, 1.96F, lights, 240, 245, 252);
        tiledBox(pose, vc, trim,  -2.00F, 0.88F,  -2.00F, 2.00F, 1.00F, 2.00F, lights, 250, 252, 255);

        // Front Controller screen at exact controller x-offset
        float ctrlCenterX = ctrlLx - 1.5F;
        quadSingle(pose, vc, ctrlFront, ctrlCenterX - 0.42F, 0.86F, 2.005F, ctrlCenterX - 0.42F, 0.16F, 2.005F,
                ctrlCenterX + 0.42F, 0.16F, 2.005F, ctrlCenterX + 0.42F, 0.86F, 2.005F, 0, 0, 1, LightTexture.FULL_BRIGHT);

        // Rear 2x2 Mini-Addon mounting panel directly behind controller on -Z face
        quadSingle(pose, vc, addonGrid, ctrlCenterX + 0.48F, 0.96F, -2.005F, ctrlCenterX + 0.48F, 0.04F, -2.005F,
                ctrlCenterX - 0.48F, 0.04F, -2.005F, ctrlCenterX - 0.48F, 0.96F, -2.005F, 0, 0, -1, LightTexture.FULL_BRIGHT);

        // 2. Four Massive Corner Pillars (y = 1.0 .. 3.0) + vertical glowing mode rails
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                float px0 = sx < 0 ? -1.98F : 1.02F;
                float px1 = sx < 0 ? -1.02F : 1.98F;
                float pz0 = sz < 0 ? -1.98F : 1.02F;
                float pz1 = sz < 0 ? -1.02F : 1.98F;
                tiledBox(pose, vc, plate, px0, 1.00F, pz0, px1, 3.00F, pz1, lights, 238, 244, 250);
                // Brass/steel clamping collars at y = 1.0, 1.94, 2.88
                for (float cy : new float[]{1.00F, 1.94F, 2.88F}) {
                    tiledBox(pose, vc, trim, px0 - 0.02F, cy, pz0 - 0.02F, px1 + 0.02F, cy + 0.12F, pz1 + 0.02F, lights, 255, 255, 255);
                }
                // Inner glowing vertical status rail facing the print chamber
                float rx = sx < 0 ? -1.04F : 0.96F;
                float rz = sz < 0 ? -1.04F : 0.96F;
                tiledBox(pose, vc, laser, rx, 1.12F, rz, rx + 0.08F, 2.88F, rz + 0.08F, fullBright,
                        working ? lr : lr / 2, working ? lg : lg / 2, working ? lb : lb / 2);
            }
        }

        // 3. Heavy 4x4 Roof Crown & Gantry Housing (y = 3.0 .. 4.0)
        tiledBox(pose, vc, trim,  -2.00F, 3.00F, -2.00F, 2.00F, 3.14F, 2.00F, lights, 250, 252, 255);
        tiledBox(pose, vc, plate, -1.96F, 3.14F, -1.96F, 1.96F, 3.86F, 1.96F, lights, 240, 245, 252);
        tiledBox(pose, vc, trim,  -2.00F, 3.86F, -2.00F, 2.00F, 4.00F, 2.00F, lights, 255, 255, 255);
        // Glowing side status strips along the roof fascia
        tiledBox(pose, vc, laser, -1.10F, 3.42F,  1.95F,  1.10F, 3.58F,  1.98F, fullBright, lr, lg, lb);
        tiledBox(pose, vc, laser, -1.10F, 3.42F, -1.98F,  1.10F, 3.58F, -1.95F, fullBright, lr, lg, lb);
        tiledBox(pose, vc, laser,  1.95F, 3.42F, -1.10F,  1.98F, 3.58F,  1.10F, fullBright, lr, lg, lb);
        tiledBox(pose, vc, laser, -1.98F, 3.42F, -1.10F, -1.95F, 3.58F,  1.10F, fullBright, lr, lg, lb);

        // 4. INTERIOR 3D-PRINTER CHAMBER (2x2x2): Print Bed + Moving X/Y/Z Gantry + Laser!
        // Precision leveled print bed in the center (y = 1.00 .. 1.12)
        tiledBox(pose, vc, trim,  -0.84F, 1.00F, -0.84F, 0.84F, 1.08F, 0.84F, lights, 240, 245, 252);
        tiledBox(pose, vc, plate, -0.74F, 1.08F, -0.74F, 0.74F, 1.12F, 0.74F, lights, 225, 232, 240);
        tiledBox(pose, vc, laser, -0.68F, 1.115F, -0.68F, 0.68F, 1.125F, 0.68F, fullBright,
                working ? lr / 2 : lr / 4, working ? lg / 2 : lg / 4, working ? lb / 2 : lb / 4);

        // Upper side gantry rails along Z (at x = +-0.92, y = 2.82)
        tiledBox(pose, vc, trim, -0.96F, 2.78F, -0.98F, -0.86F, 2.88F, 0.98F, lights, 240, 245, 255);
        tiledBox(pose, vc, trim,  0.86F, 2.78F, -0.98F,  0.96F, 2.88F, 0.98F, lights, 240, 245, 255);

        // Animated 3D-Printer Bridge (stepped raster scan along Z) & Print Head (fast sweep along X)
        float printLayerY = 1.14F + (working ? prog : 0.0F) * 0.88F;
        float bridgeZ = working ? Mth.sin(time * 0.14F) * 0.36F : -0.62F;
        float headX = working ? Mth.sin(time * 0.62F) * 0.36F : -0.62F;
        float nozzleTipY = working ? Math.min(2.42F, printLayerY + 0.42F) : 2.38F;

        // Cross-gantry bridge bar spanning X at bridgeZ
        tiledBox(pose, vc, plate, -0.92F, 2.74F, bridgeZ - 0.07F, 0.92F, 2.86F, bridgeZ + 0.07F, lights, 245, 250, 255);
        // Sliding print head carriage
        tiledBox(pose, vc, trim, headX - 0.14F, 2.66F, bridgeZ - 0.14F, headX + 0.14F, 2.90F, bridgeZ + 0.14F, lights, 255, 255, 255);
        // Vertical telescoping Z-axis extruder rod down to the laser nozzle
        tiledBox(pose, vc, plate, headX - 0.045F, nozzleTipY, bridgeZ - 0.045F, headX + 0.045F, 2.68F, bridgeZ + 0.045F, lights, 230, 238, 248);
        tiledBox(pose, vc, laser, headX - 0.06F, nozzleTipY - 0.05F, bridgeZ - 0.06F, headX + 0.06F, nozzleTipY + 0.02F, bridgeZ + 0.06F, fullBright, lr, lg, lb);

        // Active 3D-Printer plasma beam + glowing polymer bead + horizontal scanline ring!
        if (working) {
            tiledBox(pose, vc, laser, headX - 0.022F, printLayerY, bridgeZ - 0.022F,
                    headX + 0.022F, nozzleTipY - 0.04F, bridgeZ + 0.022F, fullBright, lr, lg, lb);
            // Hot glowing polymer deposition dot right where the laser meets the active print layer
            tiledBox(pose, vc, laser, headX - 0.055F, printLayerY - 0.025F, bridgeZ - 0.055F,
                    headX + 0.055F, printLayerY + 0.035F, bridgeZ + 0.055F, fullBright, 255, 250, 220);
            // Glowing print-layer scanline frame rising from bottom to top
            float ringR = 0.48F;
            tiledBox(pose, vc, laser, -ringR, printLayerY - 0.012F, -ringR,  ringR, printLayerY + 0.012F, -ringR + 0.025F, fullBright, lr, lg, lb);
            tiledBox(pose, vc, laser, -ringR, printLayerY - 0.012F,  ringR - 0.025F, ringR, printLayerY + 0.012F,  ringR, fullBright, lr, lg, lb);
            tiledBox(pose, vc, laser, -ringR, printLayerY - 0.012F, -ringR, -ringR + 0.025F, printLayerY + 0.012F,  ringR, fullBright, lr, lg, lb);
            tiledBox(pose, vc, laser,  ringR - 0.025F, printLayerY - 0.012F, -ringR,  ringR, printLayerY + 0.012F,  ringR, fullBright, lr, lg, lb);
        }

        // 5. Four 2x2 Panoramic Cutout-Framed Tungsten Glass Windows (rendered BEFORE items -> ZERO occlusion!)
        VertexConsumer glassVc = buffer.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        int[] glassLight = {ambient, ambient, ambient, ambient, ambient, ambient};
        tiledBoxTranslucent(pose, glassVc, glass, -1.02F, 1.00F,  1.91F,  1.02F, 3.00F,  1.96F, glassLight);
        tiledBoxTranslucent(pose, glassVc, glass, -1.02F, 1.00F, -1.96F,  1.02F, 3.00F, -1.91F, glassLight);
        tiledBoxTranslucent(pose, glassVc, glass,  1.91F, 1.00F, -1.02F,  1.96F, 3.00F,  1.02F, glassLight);
        tiledBoxTranslucent(pose, glassVc, glass, -1.96F, 1.00F, -1.02F, -1.91F, 3.00F,  1.02F, glassLight);

        // 6. Real 3D-Printed item materialization & physical finished output on the print bed!
        // Works identically for ALL vanilla items, modded items, 3D blocks, animated items, and foil items!
        ItemStack preview = be.previewItem();
        ItemStack printed = be.printedItem();
        var itemRenderer = Minecraft.getInstance().getItemRenderer();

        if (working && !preview.isEmpty()) {
            poseStack.pushPose();
            float scale = 0.25F + 0.70F * prog;
            float riseY = 1.18F + prog * 0.42F;
            poseStack.translate(0.0, riseY, 0.0);
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 2.2F));
            poseStack.scale(scale, scale, scale);
            itemRenderer.renderStatic(preview, ItemDisplayContext.FIXED,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, poseStack, buffer, level, 0);
            poseStack.popPose();
        } else if (printed.isEmpty() && !preview.isEmpty()) {
            // Subtle idle blueprint preview hovering cleanly above the bed
            poseStack.pushPose();
            poseStack.translate(0.0, 1.52F + Mth.sin(time * 0.08F) * 0.04F, 0.0);
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 1.0F));
            poseStack.scale(0.68F, 0.68F, 0.68F);
            itemRenderer.renderStatic(preview, ItemDisplayContext.FIXED,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, poseStack, buffer, level, 0);
            poseStack.popPose();
        }

        if (!printed.isEmpty()) {
            // Real finished item(s) displayed prominently above the print bed until collected!
            int shown = printed.getCount() >= 16 ? 3 : printed.getCount() >= 2 ? 2 : 1;
            float baseOffsetX = working ? 0.50F : 0.0F;
            float baseOffsetZ = working ? 0.44F : 0.0F;
            for (int k = 0; k < shown; k++) {
                poseStack.pushPose();
                float sx = baseOffsetX + (k - (shown - 1) * 0.5F) * 0.16F;
                float sz = baseOffsetZ + (k % 2 == 0 ? -0.06F : 0.06F);
                poseStack.translate(sx, 1.44F + k * 0.05F + Mth.sin(time * 0.07F + k) * 0.025F, sz);
                poseStack.mulPose(Axis.YP.rotationDegrees(time * 1.4F + k * 35.0F));
                float sc = working ? 0.54F : 0.85F;
                poseStack.scale(sc, sc, sc);
                itemRenderer.renderStatic(printed, ItemDisplayContext.FIXED,
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, poseStack, buffer, level, 0);
                poseStack.popPose();
            }
        }

        poseStack.popPose();
    }

    private static void tiledBoxTranslucent(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                                            float x0, float y0, float z0, float x1, float y1, float z1, int[] lights) {
        tiledFace(pose, vc, s, x0, y1, z1, 1, 0, 0, x1 - x0, 0, -1, 0, y1 - y0,  0,  0,  1, lights[2], 255, 255, 255, 255);
        tiledFace(pose, vc, s, x1, y1, z0, -1, 0, 0, x1 - x0, 0, -1, 0, y1 - y0, 0,  0, -1, lights[3], 255, 255, 255, 255);
        tiledFace(pose, vc, s, x1, y1, z1, 0, 0, -1, z1 - z0, 0, -1, 0, y1 - y0, 1,  0,  0, lights[4], 255, 255, 255, 255);
        tiledFace(pose, vc, s, x0, y1, z0, 0, 0, 1, z1 - z0, 0, -1, 0, y1 - y0, -1,  0,  0, lights[5], 255, 255, 255, 255);
    }

    private static void tiledBox(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                                 float x0, float y0, float z0, float x1, float y1, float z1,
                                 int[] lights, int r, int g, int b) {
        tiledFace(pose, vc, s, x0, y1, z0, 1, 0, 0, x1 - x0, 0, 0, 1, z1 - z0,  0,  1,  0, lights[0], r, g, b, 255);
        tiledFace(pose, vc, s, x0, y0, z1, 1, 0, 0, x1 - x0, 0, 0, -1, z1 - z0, 0, -1,  0, lights[1], r, g, b, 255);
        tiledFace(pose, vc, s, x0, y1, z1, 1, 0, 0, x1 - x0, 0, -1, 0, y1 - y0, 0,  0,  1, lights[2], r, g, b, 255);
        tiledFace(pose, vc, s, x1, y1, z0, -1, 0, 0, x1 - x0, 0, -1, 0, y1 - y0, 0, 0, -1, lights[3], r, g, b, 255);
        tiledFace(pose, vc, s, x1, y1, z1, 0, 0, -1, z1 - z0, 0, -1, 0, y1 - y0, 1, 0,  0, lights[4], r, g, b, 255);
        tiledFace(pose, vc, s, x0, y1, z0, 0, 0, 1, z1 - z0, 0, -1, 0, y1 - y0, -1, 0,  0, lights[5], r, g, b, 255);
    }

    private static void tiledFace(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                                  float ox, float oy, float oz,
                                  float ux, float uy, float uz, float width,
                                  float vx, float vy, float vz, float height,
                                  float nx, float ny, float nz, int light, int r, int g, int b, int a) {
        if (width <= 1.0E-4F || height <= 1.0E-4F) return;
        float u0 = s.getU0(), uSpan = s.getU1() - u0;
        float v0 = s.getV0(), vSpan = s.getV1() - v0;
        for (float uPos = 0.0F; uPos < width - 1.0E-4F; uPos += 1.0F) {
            float dw = Math.min(1.0F, width - uPos);
            float uOff = width < 0.5F ? (1.0F - dw) * 0.5F : 0.0F;
            float ua = u0 + uSpan * uOff, ub = u0 + uSpan * (uOff + dw);
            for (float vPos = 0.0F; vPos < height - 1.0E-4F; vPos += 1.0F) {
                float dh = Math.min(1.0F, height - vPos);
                float vOff = height < 0.5F ? (1.0F - dh) * 0.5F : 0.0F;
                float va = v0 + vSpan * vOff, vb = v0 + vSpan * (vOff + dh);

                float ax = ox + ux * uPos + vx * vPos, ay = oy + uy * uPos + vy * vPos, az = oz + uz * uPos + vz * vPos;
                float bx = ax + vx * dh, by = ay + vy * dh, bz = az + vz * dh;
                float cx = bx + ux * dw, cy = by + uy * dw, cz = bz + uz * dw;
                float dx = ax + ux * dw, dy = ay + uy * dw, dz = az + uz * dw;

                vc.addVertex(pose, ax, ay, az).setColor(r, g, b, a).setUv(ua, va).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
                vc.addVertex(pose, bx, by, bz).setColor(r, g, b, a).setUv(ua, vb).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
                vc.addVertex(pose, cx, cy, cz).setColor(r, g, b, a).setUv(ub, vb).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
                vc.addVertex(pose, dx, dy, dz).setColor(r, g, b, a).setUv(ub, va).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
            }
        }
    }

    private static void quadSingle(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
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
