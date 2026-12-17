package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.livingadventurers.industry.machine.PolymerizerBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public class PolymerizerRenderer implements BlockEntityRenderer<PolymerizerBlockEntity> {
    public PolymerizerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(PolymerizerBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        SideOverlayRenderer.render(be.getLevel(), be.getBlockPos(), be, poseStack, buffer);
        MiniAddonRenderer.render(be.addonMountFace(), be, poseStack, buffer);
    }
}
