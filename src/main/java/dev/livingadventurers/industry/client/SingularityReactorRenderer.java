package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.reactor.ReactorControllerBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Renders the dazzling 3D active chamber inside the 7x7x7 Singularity Reactor:
 * - Rotating black-hole Singularity core with twin counter-rotating inclined accretion rings on every loaded Stabilizer
 * - Pulsing plasma containment beams linking adjacent Stabilizers and balancing Abyssal Fluxes
 * - Dynamic color shift from violet-cyan (stable) to amber & crimson (high instability)
 */
public class SingularityReactorRenderer implements BlockEntityRenderer<ReactorControllerBlockEntity> {
    private static final ResourceLocation CORE_DARK = LivingAdventurers.id("block/singularity_void");
    private static final ResourceLocation RING_GLOW = LivingAdventurers.id("block/singularity_ring");

    public SingularityReactorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public int getViewDistance() { return 128; }

    @Override
    public AABB getRenderBoundingBox(ReactorControllerBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(8.0);
    }

    @Override
    public void render(ReactorControllerBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        if (be.getLevel() == null || !be.formed()) return;
        List<BlockPos> stabs = be.clientActiveStabilizers();
        if (stabs.isEmpty()) return;

        BlockPos origin = be.getBlockPos();
        boolean running = be.running();
        float inst = be.instabilityFraction();
        float time = be.getLevel().getGameTime() + partialTick;
        float speed = running ? (be.safetyFuse() ? 3.2F : 5.2F) : 0.8F;

        // Color shifts smoothly from cyan-violet -> gold -> crimson as instability increases
        int r1 = (int) Mth.lerp(inst, 178, 255);
        int g1 = (int) Mth.lerp(inst, 94, 52);
        int b1 = (int) Mth.lerp(inst, 255, 72);

        int r2 = (int) Mth.lerp(inst, 84, 255);
        int g2 = (int) Mth.lerp(inst, 238, 165);
        int b2 = (int) Mth.lerp(inst, 255, 58);

        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite voidSprite = atlas.apply(CORE_DARK);
        TextureAtlasSprite ringSprite = atlas.apply(RING_GLOW);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));

        // 1. Render each active Singularity core + dual counter-rotating accretion rings
        for (int i = 0; i < stabs.size(); i++) {
            BlockPos sp = stabs.get(i);
            float sx = sp.getX() - origin.getX() + 0.5F;
            float sy = sp.getY() - origin.getY() + 0.5F;
            float sz = sp.getZ() - origin.getZ() + 0.5F;
            float phase = i * 47.0F;
            float pulse = running ? (1.0F + 0.08F * Mth.sin(time * 0.25F + i)) : 0.88F;

            // Central dark-void Singularity cube-sphere
            poseStack.pushPose();
            poseStack.translate(sx, sy, sz);
            poseStack.mulPose(Axis.YP.rotationDegrees(time * speed + phase));
            poseStack.mulPose(Axis.XP.rotationDegrees(time * speed * 0.7F + phase));
            float cr = 0.22F * pulse;
            drawBox(poseStack.last(), vc, voidSprite, -cr, -cr, -cr, cr, cr, cr, 30, 14, 48, LightTexture.FULL_BRIGHT);
            poseStack.popPose();

            // Accretion Ring 1 (tilted +32 deg)
            poseStack.pushPose();
            poseStack.translate(sx, sy, sz);
            poseStack.mulPose(Axis.ZP.rotationDegrees(32.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(time * speed * 1.4F + phase));
            drawRing(poseStack.last(), vc, ringSprite, 0.42F * pulse, 0.045F, r1, g1, b1);
            poseStack.popPose();

            // Accretion Ring 2 (counter-rotating, tilted -38 deg)
            poseStack.pushPose();
            poseStack.translate(sx, sy, sz);
            poseStack.mulPose(Axis.XP.rotationDegrees(-38.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(-time * speed * 1.1F + phase));
            drawRing(poseStack.last(), vc, ringSprite, 0.36F * pulse, 0.038F, r2, g2, b2);
            poseStack.popPose();
        }

        // 2. Containment & Resonance Beams between adjacent active stabilizers and balancing Abyssal Fluxes
        if (running) {
            PoseStack.Pose worldPose = poseStack.last();
            float bw = 0.045F + 0.015F * Mth.sin(time * 0.35F);

            // Stabilizer <-> Stabilizer resonance beams
            for (int i = 0; i < stabs.size(); i++) {
                BlockPos a = stabs.get(i);
                for (int j = i + 1; j < stabs.size(); j++) {
                    BlockPos b = stabs.get(j);
                    if (a.distManhattan(b) == 1) {
                        drawBeam(worldPose, vc, ringSprite, origin, a, b, bw, r1, g1, b1);
                    }
                }
            }
            // Stabilizer <-> Abyssal Flux balancing beams
            for (BlockPos a : stabs) {
                for (BlockPos flx : be.clientFluxes()) {
                    if (a.distManhattan(flx) == 1) {
                        drawBeam(worldPose, vc, ringSprite, origin, a, flx, bw * 0.85F, 64, 246, 178);
                    }
                }
            }
        }
    }

    private static void drawRing(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                                 float radius, float thick, int r, int g, int b) {
        drawBox(pose, vc, s, -radius, -thick, -radius,  radius, thick, -radius + thick * 2, r, g, b, LightTexture.FULL_BRIGHT);
        drawBox(pose, vc, s, -radius, -thick,  radius - thick * 2, radius, thick, radius, r, g, b, LightTexture.FULL_BRIGHT);
        drawBox(pose, vc, s, -radius, -thick, -radius, -radius + thick * 2, thick, radius, r, g, b, LightTexture.FULL_BRIGHT);
        drawBox(pose, vc, s,  radius - thick * 2, -thick, -radius, radius, thick, radius, r, g, b, LightTexture.FULL_BRIGHT);
    }

    private static void drawBeam(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                                 BlockPos origin, BlockPos a, BlockPos b, float half, int r, int g, int bl) {
        float x0 = Math.min(a.getX(), b.getX()) - origin.getX() + 0.5F - half;
        float x1 = Math.max(a.getX(), b.getX()) - origin.getX() + 0.5F + half;
        float y0 = Math.min(a.getY(), b.getY()) - origin.getY() + 0.5F - half;
        float y1 = Math.max(a.getY(), b.getY()) - origin.getY() + 0.5F + half;
        float z0 = Math.min(a.getZ(), b.getZ()) - origin.getZ() + 0.5F - half;
        float z1 = Math.max(a.getZ(), b.getZ()) - origin.getZ() + 0.5F + half;
        drawBox(pose, vc, s, x0, y0, z0, x1, y1, z1, r, g, bl, LightTexture.FULL_BRIGHT);
    }

    private static void drawBox(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                int r, int g, int b, int light) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        quad(pose, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0,  0,  1,  0, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1,  0, -1,  0, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1,  0,  0,  1, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0,  0,  0, -1, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0,  1,  0,  0, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1,  0,  0, u0, u1, v0, v1, light, r, g, b);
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
