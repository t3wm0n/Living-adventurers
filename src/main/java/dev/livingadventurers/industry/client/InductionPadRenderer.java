package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.machine.InductionPadBlock;
import dev.livingadventurers.industry.machine.InductionPadBlockEntity;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Renders the formed 2x2x1 Induction Charging Platform as one sleek glowing induction pad with rising energy rings. */
public class InductionPadRenderer implements BlockEntityRenderer<InductionPadBlockEntity> {
    private static final ResourceLocation PLATE = LivingAdventurers.id("block/assembler_plate");
    private static final ResourceLocation TRIM = LivingAdventurers.id("block/assembler_trim");
    private static final ResourceLocation GLOW = LivingAdventurers.id("block/assembler_laser");

    public InductionPadRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public AABB getRenderBoundingBox(InductionPadBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(2.5, 2.5, 2.5);
    }

    @Override
    public void render(InductionPadBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        if (be.getLevel() == null) return;
        BlockState state = be.getBlockState();
        if (!state.getValue(InductionPadBlock.FORMED) || !state.getValue(InductionPadBlock.MASTER)) return;

        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite plate = atlas.apply(PLATE);
        TextureAtlasSprite trim = atlas.apply(TRIM);
        TextureAtlasSprite glow = atlas.apply(GLOW);

        float time = be.getLevel().getGameTime() + partialTick;
        boolean charging = be.chargingActive();

        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));

        // 2x2 sculpted base plinth (y = 0 .. 0.44)
        box(pose, vc, trim,  0.02F, 0.002F, 0.02F, 1.98F, 0.18F, 1.98F, light, 235, 240, 248);
        box(pose, vc, plate, 0.08F, 0.18F,  0.08F, 1.92F, 0.44F, 1.92F, light, 240, 245, 252);
        // 4 corner bumper bevels
        for (float cx : new float[]{0.02F, 1.72F}) {
            for (float cz : new float[]{0.02F, 1.72F}) {
                box(pose, vc, trim, cx, 0.18F, cz, cx + 0.26F, 0.50F, cz + 0.26F, light, 255, 255, 255);
            }
        }
        // Central glowing induction coil grid
        int r = charging ? 120 : 60, g = charging ? 250 : 185, b = 255;
        box(pose, vc, glow, 0.26F, 0.44F, 0.26F, 1.74F, 0.48F, 1.74F, LightTexture.FULL_BRIGHT, r, g, b);
        box(pose, vc, plate, 0.42F, 0.46F, 0.42F, 1.58F, 0.495F, 1.58F, light, 225, 234, 246);
        box(pose, vc, glow, 0.68F, 0.48F, 0.68F, 1.32F, 0.505F, 1.32F, LightTexture.FULL_BRIGHT, r, g, b);

        // Rising holographic induction charge rings when a player is actively charging!
        if (charging) {
            for (int i = 0; i < 2; i++) {
                float p = ((time * 0.055F + i * 0.5F) % 1.0F);
                float ry = 0.52F + p * 1.45F;
                float rad = 0.72F - p * 0.10F;
                float th = 0.025F;
                int cr = 110, cg = 248, cb = 255;
                box(pose, vc, glow, 1.0F - rad, ry, 1.0F - rad, 1.0F + rad, ry + th, 1.0F - rad + th, LightTexture.FULL_BRIGHT, cr, cg, cb);
                box(pose, vc, glow, 1.0F - rad, ry, 1.0F + rad - th, 1.0F + rad, ry + th, 1.0F + rad, LightTexture.FULL_BRIGHT, cr, cg, cb);
                box(pose, vc, glow, 1.0F - rad, ry, 1.0F - rad, 1.0F - rad + th, ry + th, 1.0F + rad, LightTexture.FULL_BRIGHT, cr, cg, cb);
                box(pose, vc, glow, 1.0F + rad - th, ry, 1.0F - rad, 1.0F + rad, ry + th, 1.0F + rad, LightTexture.FULL_BRIGHT, cr, cg, cb);
            }
        }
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
