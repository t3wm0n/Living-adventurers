package dev.livingadventurers.abyss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.livingadventurers.abyss.AbyssalFluxBlock;
import dev.livingadventurers.abyss.AbyssalFluxBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class FluxRenderer implements BlockEntityRenderer<AbyssalFluxBlockEntity> {
    public FluxRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(AbyssalFluxBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        if (be.getBlockState().getValue(AbyssalFluxBlock.ANIMATING)) return;
        ItemStack stack = be.stored();
        if (stack.isEmpty() || be.getLevel() == null) return;
        float time = be.getLevel().getGameTime() + partialTick;
        float bob = (float) (Math.sin(time / 10.0) * 0.06);

        poseStack.pushPose();
        poseStack.translate(0.5, 0.5 + bob, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(time * 2.0F));
        poseStack.scale(0.6F, 0.6F, 0.6F);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, poseStack, buffer, be.getLevel(), 0);
        if (stack.getCount() > 1) {
            poseStack.translate(0.14, 0.06, 0.14);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, poseStack, buffer, be.getLevel(), 0);
        }
        poseStack.popPose();

        // Floating stack count badge when Flux Conveyor batching is used
        if (stack.getCount() > 1) {
            Minecraft mc = Minecraft.getInstance();
            String label = "x" + stack.getCount();
            poseStack.pushPose();
            poseStack.translate(0.5, 0.92 + bob, 0.5);
            poseStack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
            poseStack.scale(0.022F, -0.022F, 0.022F);
            Font font = mc.font;
            float x = -font.width(label) / 2.0F;
            font.drawInBatch(label, x, 0, 0xFF7BFFBE, false, poseStack.last().pose(), buffer,
                    Font.DisplayMode.NORMAL, 0x80000000, LightTexture.FULL_BRIGHT);
            poseStack.popPose();
        }
    }
}
