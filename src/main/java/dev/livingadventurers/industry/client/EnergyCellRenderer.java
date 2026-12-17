package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.livingadventurers.industry.energy.EnergyCellBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Renders live visual INPUT / OUTPUT / DISABLED port overlays on all 6 faces of Energy Cells. */
public class EnergyCellRenderer implements BlockEntityRenderer<EnergyCellBlockEntity> {
    public EnergyCellRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(EnergyCellBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        SideOverlayRenderer.render(be.getLevel(), be.getBlockPos(), be, poseStack, buffer);
    }
}
