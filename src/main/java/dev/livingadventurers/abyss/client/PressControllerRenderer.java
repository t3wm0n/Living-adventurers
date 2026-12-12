package dev.livingadventurers.abyss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.abyss.AbyssalFluxBlock;
import dev.livingadventurers.abyss.AbyssalFluxBlockEntity;
import dev.livingadventurers.abyss.PressControllerBlockEntity;
import dev.livingadventurers.abyss.PressStructure;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Renders the 4 mechanical claws of the 3x5x3 vacuum press:
 * - Idle: parked claws gripping the 4 Abyssal Flux cells at y = 3, leaving 2 blocks of open clearance below.
 * - Running: telescoping pistons lower the 4 cells to y = 1, clamp inward to squeeze the central block,
 *   then release and lift the cells back up to y = 3.
 */
public class PressControllerRenderer implements BlockEntityRenderer<PressControllerBlockEntity> {
    private static final ResourceLocation CASING = LivingAdventurers.id("block/press_casing");
    private static final ResourceLocation CHROME = LivingAdventurers.id("block/chrome_block");
    private static final ResourceLocation FLUX = LivingAdventurers.id("block/abyssal_flux");
    private static final ResourceLocation FLUX_DEPLETED = LivingAdventurers.id("block/abyssal_flux_depleted");

    public PressControllerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public AABB getRenderBoundingBox(PressControllerBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(3.0, 5.0, 3.0);
    }

    private static float smoothstep(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    @Override
    public void render(PressControllerBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        BlockPos origin = be.getBlockPos();
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite casingSprite = atlas.apply(CASING);
        TextureAtlasSprite chromeSprite = atlas.apply(CHROME);

        if (!be.running()) {
            PressStructure.Layout layout = be.clientLayout();
            if (layout == null) return;
            VertexConsumer solid = buffer.getBuffer(RenderType.solid());
            for (BlockPos fluxPos : layout.fluxes()) {
                int packed = LevelRenderer.getLightColor(level, fluxPos);
                float fx = fluxPos.getX() - origin.getX();
                float fy = fluxPos.getY() - origin.getY();
                float fz = fluxPos.getZ() - origin.getZ();
                drawClaw(poseStack.last(), solid, chromeSprite, casingSprite, fx + 0.5F, fy + 0.5F, fz + 0.5F, 0.0F, 0.0F, 0.0F, packed);
            }
            return;
        }

        List<BlockPos> fluxes = be.fluxes();
        if (fluxes.isEmpty()) return;
        BlockPos center = be.centerPos();
        int craftTick = Math.max(1, be.craftTick());
        float t = Math.min(be.total(), be.progress() + partialTick);

        float drop;
        float inward;
        float clamp;
        if (t < PressControllerBlockEntity.DESCENT_TICKS) {
            drop = 2.0F * smoothstep(t / PressControllerBlockEntity.DESCENT_TICKS);
            inward = 0.0F;
            clamp = 0.0F;
        } else if (t < craftTick) {
            drop = 2.0F;
            float sq = smoothstep((t - PressControllerBlockEntity.DESCENT_TICKS) / PressControllerBlockEntity.SQUEEZE_IN_TICKS);
            float pulse = t > PressControllerBlockEntity.DESCENT_TICKS + PressControllerBlockEntity.SQUEEZE_IN_TICKS
                    ? Mth.sin(t * 2.2F) * 0.025F : 0.0F;
            inward = 0.48F * sq + pulse;
            clamp = sq;
        } else if (t < craftTick + PressControllerBlockEntity.RELEASE_TICKS) {
            drop = 2.0F;
            float rel = 1.0F - smoothstep((t - craftTick) / PressControllerBlockEntity.RELEASE_TICKS);
            inward = 0.48F * rel;
            clamp = rel;
        } else {
            float up = 1.0F - smoothstep((t - craftTick - PressControllerBlockEntity.RELEASE_TICKS) / PressControllerBlockEntity.ASCENT_TICKS);
            drop = 2.0F * up;
            inward = 0.0F;
            clamp = 0.0F;
        }

        float time = level.getGameTime() + partialTick;
        TextureAtlasSprite fluxSprite = atlas.apply(FLUX);
        TextureAtlasSprite depletedSprite = atlas.apply(FLUX_DEPLETED);

        // 1. Solid mechanical shafts and claws
        VertexConsumer solid = buffer.getBuffer(RenderType.solid());
        for (BlockPos fluxPos : fluxes) {
            float fx = fluxPos.getX() - origin.getX();
            float fy = fluxPos.getY() - origin.getY();
            float fz = fluxPos.getZ() - origin.getZ();
            float dirX = Integer.signum(center.getX() - fluxPos.getX());
            float dirZ = Integer.signum(center.getZ() - fluxPos.getZ());
            float cx = fx + 0.5F + dirX * inward;
            float cy = fy + 0.5F - drop;
            float cz = fz + 0.5F + dirZ * inward;
            BlockPos samplePos = BlockPos.containing(origin.getX() + cx, origin.getY() + cy, origin.getZ() + cz);
            int packed = LevelRenderer.getLightColor(level, samplePos);
            drawShaftAndClaw(poseStack.last(), solid, chromeSprite, casingSprite, fx + 0.5F, fy + 0.5F, fz + 0.5F,
                    cx, cy, cz, dirX, dirZ, drop, inward, clamp, packed);
        }

        // 2. Floating reagent items inside the moving flux cubes
        for (BlockPos fluxPos : fluxes) {
            if (!(level.getBlockEntity(fluxPos) instanceof AbyssalFluxBlockEntity fluxBe)) continue;
            ItemStack stack = fluxBe.stored();
            if (stack.isEmpty()) continue;
            float fx = fluxPos.getX() - origin.getX();
            float fy = fluxPos.getY() - origin.getY();
            float fz = fluxPos.getZ() - origin.getZ();
            float dirX = Integer.signum(center.getX() - fluxPos.getX());
            float dirZ = Integer.signum(center.getZ() - fluxPos.getZ());
            float cx = fx + 0.5F + dirX * inward;
            float cy = fy + 0.5F - drop;
            float cz = fz + 0.5F + dirZ * inward;
            poseStack.pushPose();
            poseStack.translate(cx, cy + Math.sin(time / 10.0) * 0.05, cz);
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 3.0F));
            poseStack.scale(0.55F, 0.55F, 0.55F);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, poseStack, buffer, level, 0);
            poseStack.popPose();
        }

        // 3. Translucent moving Abyssal Flux cubes (squishing slightly along the press axis during squeeze)
        VertexConsumer translucent = buffer.getBuffer(RenderType.translucent());
        for (BlockPos fluxPos : fluxes) {
            BlockState state = level.getBlockState(fluxPos);
            boolean charged = !state.is(AbyssRegistry.ABYSSAL_FLUX.get()) || state.getValue(AbyssalFluxBlock.CHARGES) > 0;
            float fx = fluxPos.getX() - origin.getX();
            float fy = fluxPos.getY() - origin.getY();
            float fz = fluxPos.getZ() - origin.getZ();
            float dirX = Integer.signum(center.getX() - fluxPos.getX());
            float dirZ = Integer.signum(center.getZ() - fluxPos.getZ());
            float cx = fx + 0.5F + dirX * inward;
            float cy = fy + 0.5F - drop;
            float cz = fz + 0.5F + dirZ * inward;
            float halfX = (dirX != 0 ? 0.48F - 0.14F * clamp : 0.48F + 0.03F * clamp);
            float halfY = 0.48F + 0.03F * clamp;
            float halfZ = (dirZ != 0 ? 0.48F - 0.14F * clamp : 0.48F + 0.03F * clamp);
            int cubeLight = charged ? LightTexture.FULL_BRIGHT : LevelRenderer.getLightColor(level, fluxPos);
            drawBox(poseStack.last(), translucent, charged ? fluxSprite : depletedSprite,
                    cx - halfX, cy - halfY, cz - halfZ, cx + halfX, cy + halfY, cz + halfZ,
                    255, 255, 255, 220, cubeLight);
        }
    }

    private static void drawShaftAndClaw(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite chrome, TextureAtlasSprite casing,
                                         float anchorX, float anchorY, float anchorZ,
                                         float cx, float cy, float cz,
                                         float dirX, float dirZ, float drop, float inward, float clamp, int light) {
        // Upper housing cap at the top frame
        drawBox(pose, vc, casing, anchorX - 0.24F, anchorY + 0.36F, anchorZ - 0.24F,
                anchorX + 0.24F, anchorY + 0.499F, anchorZ + 0.24F, 220, 220, 225, 255, light);
        // Telescoping vertical piston shaft from top frame down to lowered elbow
        if (drop > 0.01F) {
            drawBox(pose, vc, casing, anchorX - 0.11F, cy + 0.42F, anchorZ - 0.11F,
                    anchorX + 0.11F, anchorY + 0.44F, anchorZ + 0.11F, 185, 190, 200, 255, light);
            // Outer telescopic sleeve for the upper half
            float sleeveBot = anchorY + 0.42F - drop * 0.5F;
            drawBox(pose, vc, chrome, anchorX - 0.15F, sleeveBot, anchorZ - 0.15F,
                    anchorX + 0.15F, anchorY + 0.42F, anchorZ + 0.15F, 200, 205, 215, 255, light);
        }
        // Horizontal push actuator arm when squeezing inward
        if (inward > 0.01F) {
            float minX = Math.min(anchorX, cx) - (dirX == 0 ? 0.10F : 0.06F);
            float maxX = Math.max(anchorX, cx) + (dirX == 0 ? 0.10F : 0.06F);
            float minZ = Math.min(anchorZ, cz) - (dirZ == 0 ? 0.10F : 0.06F);
            float maxZ = Math.max(anchorZ, cz) + (dirZ == 0 ? 0.10F : 0.06F);
            drawBox(pose, vc, chrome, minX, cy + 0.42F, minZ, maxX, cy + 0.58F, maxZ, 210, 215, 225, 255, light);
        }
        drawClaw(pose, vc, chrome, casing, cx, cy, cz, dirX, dirZ, clamp, light);
    }

    private static void drawClaw(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite chrome, TextureAtlasSprite casing,
                                 float cx, float cy, float cz, float dirX, float dirZ, float clamp, int light) {
        // Mechanical yoke sitting atop the flux cell
        drawBox(pose, vc, casing, cx - 0.34F, cy + 0.46F, cz - 0.34F,
                cx + 0.34F, cy + 0.499F, cz + 0.34F, 215, 220, 230, 255, light);
        // 4 corner claw prongs gripping the flux cell
        float offsetX = (dirX != 0 ? 0.46F - 0.12F * clamp : 0.46F);
        float offsetZ = (dirZ != 0 ? 0.46F - 0.12F * clamp : 0.46F);
        float p = 0.055F;
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                float px = cx + sx * offsetX;
                float pz = cz + sz * offsetZ;
                // Upper arm from yoke to prong corner
                float armMinX = Math.min(cx + sx * 0.25F, px) - 0.04F;
                float armMaxX = Math.max(cx + sx * 0.25F, px) + 0.04F;
                float armMinZ = Math.min(cz + sz * 0.25F, pz) - 0.04F;
                float armMaxZ = Math.max(cz + sz * 0.25F, pz) + 0.04F;
                drawBox(pose, vc, chrome, armMinX, cy + 0.47F, armMinZ, armMaxX, cy + 0.498F, armMaxZ, 230, 235, 245, 255, light);
                // Vertical pincer finger hugging the corner of the flux cube
                drawBox(pose, vc, chrome, px - p, cy - 0.32F, pz - p, px + p, cy + 0.495F, pz + p, 230, 235, 245, 255, light);
                // Lower inward tip of the claw
                drawBox(pose, vc, casing, px - p - (sx > 0 ? 0.07F : 0.0F), cy - 0.38F, pz - p - (sz > 0 ? 0.07F : 0.0F),
                        px + p + (sx < 0 ? 0.07F : 0.0F), cy - 0.30F, pz + p + (sz < 0 ? 0.07F : 0.0F), 180, 185, 195, 255, light);
            }
        }
    }

    private static void drawBox(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                int r, int g, int b, int a, int light) {
        float u0 = sprite.getU0(), u1 = sprite.getU1(), v0 = sprite.getV0(), v1 = sprite.getV1();
        // Top (+Y)
        vc.addVertex(pose, x0, y1, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x0, y1, z1).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y1, z0).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        // Bottom (-Y)
        vc.addVertex(pose, x0, y0, z1).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, -1, 0);
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, -1, 0);
        vc.addVertex(pose, x1, y0, z0).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, -1, 0);
        vc.addVertex(pose, x1, y0, z1).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, -1, 0);
        // South (+Z)
        vc.addVertex(pose, x0, y1, z1).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x0, y0, z1).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x1, y0, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
        // North (-Z)
        vc.addVertex(pose, x1, y1, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, -1);
        vc.addVertex(pose, x1, y0, z0).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, -1);
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, -1);
        vc.addVertex(pose, x0, y1, z0).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, -1);
        // East (+X)
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 1, 0, 0);
        vc.addVertex(pose, x1, y0, z1).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 1, 0, 0);
        vc.addVertex(pose, x1, y0, z0).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 1, 0, 0);
        vc.addVertex(pose, x1, y1, z0).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 1, 0, 0);
        // West (-X)
        vc.addVertex(pose, x0, y1, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, -1, 0, 0);
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, -1, 0, 0);
        vc.addVertex(pose, x0, y0, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, -1, 0, 0);
        vc.addVertex(pose, x0, y1, z1).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, -1, 0, 0);
    }
}
