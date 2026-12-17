package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.energy.ThermalTurbineBlockEntity;
import dev.livingadventurers.industry.energy.TurbineRotorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/** Renders the installed Turbine Rotor spinning inside the shroud, tinted by material (hidden if no rotor installed). */
public class ThermalTurbineRenderer implements BlockEntityRenderer<ThermalTurbineBlockEntity> {
    private static final ResourceLocation ROTOR = LivingAdventurers.id("block/thermal_turbine_rotor");

    public ThermalTurbineRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(ThermalTurbineBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        if (be.getLevel() == null || be.rotorTierOrdinal() < 0) return;
        TurbineRotorItem.Tier tier = TurbineRotorItem.Tier.byOrdinal(be.rotorTierOrdinal());
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ROTOR);
        int rate = be.currentRate();
        float speed = rate <= 0 ? 0.0F : (3.0F + 18.0F * Math.min(1.0F, rate / 600.0F));
        float angle = ((be.getLevel().getGameTime() + partialTick) * speed) % 360.0F;

        poseStack.pushPose();
        poseStack.translate(0.5, 0.72, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(angle));
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));

        box(pose, vc, sprite, -0.10F, -0.12F, -0.10F, 0.10F, 0.14F, 0.10F, light, tier.r(), tier.g(), tier.b());
        for (int i = 0; i < 4; i++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(i * 90.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(18.0F));
            box(poseStack.last(), vc, sprite, 0.08F, -0.025F, -0.09F, 0.38F, 0.025F, 0.09F, light, tier.r(), tier.g(), tier.b());
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static void box(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                            float x0, float y0, float z0, float x1, float y1, float z1, int light, int r, int g, int b) {
        quad(pose, vc, s, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0, light, r, g, b);
        quad(pose, vc, s, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0, light, r, g, b);
        quad(pose, vc, s, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0, 0, 1, light, r, g, b);
        quad(pose, vc, s, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0, 0, -1, light, r, g, b);
        quad(pose, vc, s, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 1, 0, 0, light, r, g, b);
        quad(pose, vc, s, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1, 0, 0, light, r, g, b);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, int light, int r, int g, int b) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        vc.addVertex(pose, ax, ay, az).setColor(r, g, b, 255).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, bx, by, bz).setColor(r, g, b, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, cx, cy, cz).setColor(r, g, b, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, dx, dy, dz).setColor(r, g, b, 255).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
