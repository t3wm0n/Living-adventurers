package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.energy.EnergySideMode;
import dev.livingadventurers.industry.energy.ISideConfigurable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;

/**
 * Draws crisp 16x16 per-face I/O port overlays (cyan = INPUT, amber = OUTPUT, bolted cover = DISABLED)
 * on every configurable face of any ISideConfigurable BlockEntity.
 */
public final class SideOverlayRenderer {
    private static final ResourceLocation PORT_IN = LivingAdventurers.id("block/port_input");
    private static final ResourceLocation PORT_OUT = LivingAdventurers.id("block/port_output");
    private static final ResourceLocation PORT_OFF = LivingAdventurers.id("block/port_disabled");

    public static void render(Level level, BlockPos pos, ISideConfigurable cfg, PoseStack poseStack, MultiBufferSource buffer) {
        if (level == null) return;
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite inSprite = atlas.apply(PORT_IN);
        TextureAtlasSprite outSprite = atlas.apply(PORT_OUT);
        TextureAtlasSprite offSprite = atlas.apply(PORT_OFF);

        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));

        float e = 0.003F;
        for (Direction dir : Direction.values()) {
            if (!cfg.showSideOverlay(dir)) continue;
            EnergySideMode mode = cfg.getSideMode(dir);
            TextureAtlasSprite sprite = switch (mode) {
                case INPUT -> inSprite;
                case OUTPUT -> outSprite;
                case DISABLED -> offSprite;
            };
            int light = mode == EnergySideMode.DISABLED
                    ? LevelRenderer.getLightColor(level, pos.relative(dir))
                    : LightTexture.FULL_BRIGHT;
            drawFace(pose, vc, sprite, dir, e, light);
        }
    }

    private static void drawFace(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s, Direction dir, float e, int light) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        switch (dir) {
            case NORTH -> quad(pose, vc, 1, 1, -e, 1, 0, -e, 0, 0, -e, 0, 1, -e, 0, 0, -1, u0, u1, v0, v1, light);
            case SOUTH -> quad(pose, vc, 0, 1, 1 + e, 0, 0, 1 + e, 1, 0, 1 + e, 1, 1, 1 + e, 0, 0, 1, u0, u1, v0, v1, light);
            case WEST  -> quad(pose, vc, -e, 1, 0, -e, 0, 0, -e, 0, 1, -e, 1, 1, -1, 0, 0, u0, u1, v0, v1, light);
            case EAST  -> quad(pose, vc, 1 + e, 1, 1, 1 + e, 0, 1, 1 + e, 0, 0, 1 + e, 1, 0, 1, 0, 0, u0, u1, v0, v1, light);
            case UP    -> quad(pose, vc, 0, 1 + e, 0, 0, 1 + e, 1, 1, 1 + e, 1, 1, 1 + e, 0, 0, 1, 0, u0, u1, v0, v1, light);
            case DOWN  -> quad(pose, vc, 0, -e, 1, 0, -e, 0, 1, -e, 0, 1, -e, 1, 0, -1, 0, u0, u1, v0, v1, light);
        }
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

    private SideOverlayRenderer() {}
}
