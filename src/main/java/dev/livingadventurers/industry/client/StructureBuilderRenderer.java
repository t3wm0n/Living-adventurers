package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.builder.MultiblockBlueprints;
import dev.livingadventurers.industry.builder.StructureBuilderBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Projects a faint, barely-visible translucent holographic blueprint silhouette to the LEFT of the Structure Builder:
 * - Already correctly placed blocks disappear automatically so only remaining blocks are shown
 * - Air / replaceable spots render the real block model at ~26% translucent opacity (subtle cool hologram)
 * - Wrong blocks occupying a blueprint slot get a subtle translucent crimson outline warning
 */
public class StructureBuilderRenderer implements BlockEntityRenderer<StructureBuilderBlockEntity> {
    private static final ResourceLocation LASER = LivingAdventurers.id("block/assembler_laser");
    private static final int GHOST_ALPHA = 68; // ~27% opacity: subtle, barely-visible guide silhouette

    public StructureBuilderRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public int getViewDistance() { return 128; }
    @Override public boolean shouldRenderOffScreen(StructureBuilderBlockEntity be) { return true; }

    @Override
    public AABB getRenderBoundingBox(StructureBuilderBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(14.0, 10.0, 14.0);
    }

    @Override
    public void render(StructureBuilderBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null || !be.hologramEnabled()) return;
        MultiblockBlueprints.Blueprint bp = be.selectedBlueprint();
        if (bp == null) return;

        BlockPos origin = be.getBlockPos();
        Direction front = be.facing();
        int layerFilter = be.layerFilter();

        BlockRenderDispatcher brd = Minecraft.getInstance().getBlockRenderer();
        TextureAtlasSprite laserSprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(LASER);
        VertexConsumer transVc = buffer.getBuffer(RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS));
        MultiBufferSource ghostBuffer = new GhostBufferSource(buffer, 210, 240, 255, GHOST_ALPHA);

        // Subtle holographic tether line from the left face of the Builder to the nearest corner of the footprint
        BlockPos nearCorner = bp.toWorldPos(origin, front, bp.sizeX() - 1, 0, 0);
        drawTether(poseStack.last(), transVc, laserSprite, origin, nearCorner);

        for (MultiblockBlueprints.Voxel v : bp.voxels()) {
            if (layerFilter >= 0 && v.y() != layerFilter) continue;

            BlockPos wp = bp.toWorldPos(origin, front, v.x(), v.y(), v.z());
            BlockState expected = v.orientedState(front);
            BlockState real = level.getBlockState(wp);

            // Already built correctly -> hide ghost!
            if (real.is(expected.getBlock())) continue;

            double dx = wp.getX() - origin.getX();
            double dy = wp.getY() - origin.getY();
            double dz = wp.getZ() - origin.getZ();

            if (!real.isAir() && !real.canBeReplaced()) {
                // Wrong block in this blueprint slot -> faint red warning box
                poseStack.pushPose();
                poseStack.translate(dx, dy, dz);
                drawBox(poseStack.last(), transVc, laserSprite, -0.01F, -0.01F, -0.01F, 1.01F, 1.01F, 1.01F, 255, 72, 86, 85);
                poseStack.popPose();
                continue;
            }

            if (expected.getRenderShape() != RenderShape.MODEL) {
                // Fluid/custom-rendered blueprint cell (e.g., Abyssal Flux) -> faint translucent glowing block
                poseStack.pushPose();
                poseStack.translate(dx, dy, dz);
                drawBox(poseStack.last(), transVc, laserSprite, 0.08F, 0.08F, 0.08F, 0.92F, 0.92F, 0.92F, 72, 245, 168, 76);
                poseStack.popPose();
            } else {
                // Standard block -> faint translucent ghost of the actual block model!
                poseStack.pushPose();
                poseStack.translate(dx + 0.008, dy + 0.008, dz + 0.008);
                poseStack.scale(0.984F, 0.984F, 0.984F);
                brd.renderSingleBlock(expected, poseStack, ghostBuffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                poseStack.popPose();
            }
        }
    }

    private static void drawTether(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s, BlockPos origin, BlockPos nearCorner) {
        float tx = nearCorner.getX() - origin.getX() + 0.5F;
        float tz = nearCorner.getZ() - origin.getZ() + 0.5F;
        float x0 = Math.min(0.5F, tx) - 0.03F, x1 = Math.max(0.5F, tx) + 0.03F;
        float z0 = Math.min(0.5F, tz) - 0.03F, z1 = Math.max(0.5F, tz) + 0.03F;
        drawBox(pose, vc, s, x0, 0.04F, z0, x1, 0.09F, z1, 96, 232, 255, 90);
    }

    private static void drawBox(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                int r, int g, int b, int a) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        int l = LightTexture.FULL_BRIGHT;
        quad(pose, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0, u0, u1, v0, v1, l, r, g, b, a);
        quad(pose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0, u0, u1, v0, v1, l, r, g, b, a);
        quad(pose, vc, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0, 0, 1, u0, u1, v0, v1, l, r, g, b, a);
        quad(pose, vc, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0, 0, -1, u0, u1, v0, v1, l, r, g, b, a);
        quad(pose, vc, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 1, 0, 0, u0, u1, v0, v1, l, r, g, b, a);
        quad(pose, vc, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1, 0, 0, u0, u1, v0, v1, l, r, g, b, a);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, float u0, float u1, float v0, float v1,
                             int light, int r, int g, int b, int a) {
        vc.addVertex(pose, ax, ay, az).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, bx, by, bz).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, cx, cy, cz).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, dx, dy, dz).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    /** Routes all block model quads into entityTranslucentCull with faint holographic alpha. */
    private static final class GhostBufferSource implements MultiBufferSource {
        private final MultiBufferSource delegate;
        private final int tintR, tintG, tintB, alpha;

        GhostBufferSource(MultiBufferSource delegate, int tintR, int tintG, int tintB, int alpha) {
            this.delegate = delegate;
            this.tintR = tintR;
            this.tintG = tintG;
            this.tintB = tintB;
            this.alpha = alpha;
        }

        @Override
        public VertexConsumer getBuffer(RenderType renderType) {
            return new GhostVertexConsumer(
                    delegate.getBuffer(RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS)),
                    tintR, tintG, tintB, alpha
            );
        }
    }

    private static final class GhostVertexConsumer implements VertexConsumer {
        private final VertexConsumer inner;
        private final int tintR, tintG, tintB, alpha;

        GhostVertexConsumer(VertexConsumer inner, int tintR, int tintG, int tintB, int alpha) {
            this.inner = inner;
            this.tintR = tintR;
            this.tintG = tintG;
            this.tintB = tintB;
            this.alpha = alpha;
        }

        @Override public VertexConsumer addVertex(float x, float y, float z) { inner.addVertex(x, y, z); return this; }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            int nr = (r * tintR) / 255;
            int ng = (g * tintG) / 255;
            int nb = (b * tintB) / 255;
            int na = Math.min(alpha, a);
            inner.setColor(nr, ng, nb, na);
            return this;
        }

        @Override
        public VertexConsumer setColor(int packedColor) {
            return setColor(
                    FastColor.ARGB32.red(packedColor),
                    FastColor.ARGB32.green(packedColor),
                    FastColor.ARGB32.blue(packedColor),
                    FastColor.ARGB32.alpha(packedColor)
            );
        }

        @Override public VertexConsumer setUv(float u, float v) { inner.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { inner.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { inner.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { inner.setNormal(x, y, z); return this; }
    }
}
