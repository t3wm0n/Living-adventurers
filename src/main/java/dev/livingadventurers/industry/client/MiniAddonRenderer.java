package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.machine.AddonType;
import dev.livingadventurers.industry.machine.IMiniAddonHost;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/**
 * Renders up to 4 compact 1/4-block (6x6x3 px) Mini-Addon modules snapped directly into the 2x2 rear mounting grid.
 * Caller translates PoseStack so (0, 0, 0) .. (1, 1, 1) is the block carrying the 2x2 rear socket on rearFace.
 */
public final class MiniAddonRenderer {
    private static final ResourceLocation[] TEX = {
            LivingAdventurers.id("block/addon_speed"),
            LivingAdventurers.id("block/addon_efficiency"),
            LivingAdventurers.id("block/addon_capacity"),
            LivingAdventurers.id("block/addon_resonance")
    };

    public static void render(Direction rearFace, IMiniAddonHost host, PoseStack poseStack, MultiBufferSource buffer) {
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));

        // 4 quadrants: 0=top-left, 1=top-right, 2=bottom-left, 3=bottom-right (when facing the rear panel)
        float depth = 0.1875F; // 3 pixels thick
        for (int q = 0; q < 4; q++) {
            AddonType type = host.getAddon(q);
            if (type == null) continue;
            TextureAtlasSprite sprite = atlas.apply(TEX[type.ordinal()]);
            boolean right = (q & 1) == 1;
            boolean bottom = q >= 2;
            float u0 = right ? 0.5625F : 0.0625F;
            float u1 = right ? 0.9375F : 0.4375F;
            float y0 = bottom ? 0.0625F : 0.5625F;
            float y1 = bottom ? 0.4375F : 0.9375F;

            float x0, x1, z0, z1;
            switch (rearFace) {
                case NORTH -> { x0 = 1.0F - u1; x1 = 1.0F - u0; z0 = -depth; z1 = 0.002F; }
                case SOUTH -> { x0 = u0; x1 = u1; z0 = 0.998F; z1 = 1.0F + depth; }
                case EAST  -> { x0 = 0.998F; x1 = 1.0F + depth; z0 = 1.0F - u1; z1 = 1.0F - u0; }
                case WEST  -> { x0 = -depth; x1 = 0.002F; z0 = u0; z1 = u1; }
                default    -> { continue; }
            }
            drawUnitBox(pose, vc, sprite, x0, y0, z0, x1, y1, z1, LightTexture.FULL_BRIGHT);
        }
    }

    private static void drawUnitBox(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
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

    private MiniAddonRenderer() {}
}
