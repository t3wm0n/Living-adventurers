package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.livingadventurers.industry.reactor.ReactorPowerPortBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public class ReactorPowerPortRenderer implements BlockEntityRenderer<ReactorPowerPortBlockEntity> {
    public ReactorPowerPortRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(ReactorPowerPortBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        SideOverlayRenderer.render(be.getLevel(), be.getBlockPos(), be, poseStack, buffer);
    }
}
