package dev.livingadventurers.abyss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.abyss.CauldronFluid;
import dev.livingadventurers.abyss.EternalCauldronBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

public class EternalCauldronRenderer implements BlockEntityRenderer<EternalCauldronBlockEntity> {
    private static final ResourceLocation WATER = ResourceLocation.withDefaultNamespace("block/water_still");
    private static final ResourceLocation LAVA = ResourceLocation.withDefaultNamespace("block/lava_still");
    private static final ResourceLocation SNOW = ResourceLocation.withDefaultNamespace("block/powder_snow");
    private static final ResourceLocation ICHOR = LivingAdventurers.id("block/abyssal_ichor");
    private static final ResourceLocation FLUX = LivingAdventurers.id("block/abyssal_flux");

    public EternalCauldronRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(EternalCauldronBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        CauldronFluid fluid = be.fluid();
        if (fluid == CauldronFluid.EMPTY || be.amount() <= 0) return;
        ResourceLocation texture = switch (fluid) {
            case WATER -> WATER;
            case LAVA -> LAVA;
            case SNOW -> SNOW;
            case ICHOR -> ICHOR;
            default -> FLUX;
        };
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
        int r = 255, g = 255, b = 255, a = 255;
        switch (fluid) {
            case WATER -> { r = 0x3F; g = 0x76; b = 0xE4; a = 210; }
            case LAVA -> {
                float t = be.ichorAdded() / 4.0F;
                r = Math.round(255 - 135 * t);
                b = Math.round(255 - 40 * t);
            }
            case ICHOR, FLUX -> a = 230;
            default -> { }
        }
        int packed = fluid == CauldronFluid.WATER || fluid == CauldronFluid.SNOW ? light : LightTexture.FULL_BRIGHT;
        float y = (4.0F + 2.5F * be.amount()) / 16.0F;
        float lo = 2.5F / 16.0F;
        float hi = 13.5F / 16.0F;
        VertexConsumer vc = buffer.getBuffer(RenderType.translucent());
        PoseStack.Pose pose = poseStack.last();
        float u0 = sprite.getU0(), u1 = sprite.getU1(), v0 = sprite.getV0(), v1 = sprite.getV1();
        vc.addVertex(pose, lo, y, lo).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packed).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, lo, y, hi).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packed).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, hi, y, hi).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packed).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, hi, y, lo).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packed).setNormal(pose, 0, 1, 0);
    }
}
