package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.energy.HelioCoreBlock;
import dev.livingadventurers.industry.energy.HelioCoreBlockEntity;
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

/**
 * Renders the 3x2x3 Tier 3 Monocrystalline Solar Panel:
 * - Armored dark-carbon 3x3 reinforced industrial base (over the 9 Heavy Machine Frames below)
 * - Dual heavy hydraulic gimbal columns
 * - Massive seamless near-black glossy monocrystalline photovoltaic surface tilting smoothly toward the sun (ZERO white dividers!)
 */
public class HelioCollectorRenderer implements BlockEntityRenderer<HelioCoreBlockEntity> {
    private static final ResourceLocation BASE = LivingAdventurers.id("block/reactor_casing");
    private static final ResourceLocation TRIM = LivingAdventurers.id("block/assembler_trim");
    private static final ResourceLocation MONO_GLASS = LivingAdventurers.id("block/helio_mirror");
    private static final ResourceLocation GLOW = LivingAdventurers.id("block/assembler_laser");

    public HelioCollectorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public int getViewDistance() { return 128; }

    @Override
    public AABB getRenderBoundingBox(HelioCoreBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(2.5, 2.5, 2.5);
    }

    @Override
    public void render(HelioCoreBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        BlockState state = be.getBlockState();
        if (!state.getValue(HelioCoreBlock.FORMED)) return;

        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite base = atlas.apply(BASE);
        TextureAtlasSprite trim = atlas.apply(TRIM);
        TextureAtlasSprite mono = atlas.apply(MONO_GLASS);
        TextureAtlasSprite glow = atlas.apply(GLOW);

        boolean active = be.clientActive();
        boolean day = level.isDay();
        float sunAngle = level.getTimeOfDay(partialTick);
        float tilt = day ? Mth.clamp(Mth.sin(sunAngle * Mth.TWO_PI) * 22.0F, -22.0F, 22.0F) : 0.0F;

        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.0F, 0.5F);
        PoseStack.Pose p = poseStack.last();

        // 1. Armored 3x3 Heavy Frame Pedestal (y = -1.0 .. -0.36)
        box(p, vc, trim, -1.48F, -0.998F, -1.48F, 1.48F, -0.84F, 1.48F, light, 210, 220, 232);
        box(p, vc, base, -1.44F, -0.84F,  -1.44F, 1.44F, -0.36F, 1.44F, light, 220, 226, 238);
        int gr = active ? (day ? 78 : 138) : 40;
        int gg = active ? (day ? 232 : 164) : 70;
        int gb = active ? 255 : 95;
        box(p, vc, glow, -1.10F, -0.66F,  1.43F,  1.10F, -0.56F,  1.46F, LightTexture.FULL_BRIGHT, gr, gg, gb);
        box(p, vc, glow, -1.10F, -0.66F, -1.46F,  1.10F, -0.56F, -1.43F, LightTexture.FULL_BRIGHT, gr, gg, gb);
        box(p, vc, glow,  1.43F, -0.66F, -1.10F,  1.46F, -0.56F,  1.10F, LightTexture.FULL_BRIGHT, gr, gg, gb);
        box(p, vc, glow, -1.46F, -0.66F, -1.10F, -1.43F, -0.56F,  1.10F, LightTexture.FULL_BRIGHT, gr, gg, gb);

        // 2. Central Heavy Gimbal Column + Twin Hydraulic Support Struts (y = -0.36 .. +0.34)
        box(p, vc, base, -0.44F, -0.36F, -0.44F, 0.44F, 0.34F, 0.44F, light, 225, 230, 240);
        box(p, vc, trim, -0.52F, -0.36F, -0.52F, 0.52F, -0.22F, 0.52F, light, 235, 240, 248);
        for (float sz : new float[]{-0.82F, 0.82F}) {
            box(p, vc, trim, -0.14F, -0.36F, sz - 0.14F, 0.14F, 0.24F, sz + 0.14F, light, 225, 232, 244);
        }

        // 3. Single Unified Seamless 3x3 Near-Black Monocrystalline Solar Panel
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.40F, 0.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(-tilt));
        PoseStack.Pose panel = poseStack.last();

        box(panel, vc, base, -1.48F, -0.10F, -1.48F, 1.48F, 0.04F, 1.48F, light, 185, 194, 210);
        box(panel, vc, mono, -1.43F,  0.03F, -1.43F, 1.43F, 0.09F, 1.43F, LightTexture.FULL_BRIGHT, 255, 255, 255);
        box(panel, vc, trim, -1.49F, -0.02F,  1.43F,  1.49F, 0.105F,  1.49F, light, 175, 185, 200);
        box(panel, vc, trim, -1.49F, -0.02F, -1.49F,  1.49F, 0.105F, -1.43F, light, 175, 185, 200);
        box(panel, vc, trim,  1.43F, -0.02F, -1.43F,  1.49F, 0.105F,  1.43F, light, 175, 185, 200);
        box(panel, vc, trim, -1.49F, -0.02F, -1.43F, -1.43F, 0.105F,  1.43F, light, 175, 185, 200);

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
