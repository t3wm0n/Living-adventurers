package dev.livingadventurers.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.dungeon.BoneSpikeEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class BoneSpikeRenderer extends GeoEntityRenderer<BoneSpikeEntity> {
    public BoneSpikeRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(LivingAdventurers.id("bone_spike")));
        this.shadowRadius = 0.0F;
    }

    @Override
    public void scaleModelForRender(float widthScale, float heightScale, PoseStack poseStack, BoneSpikeEntity animatable, BakedGeoModel model,
                                    boolean isReRender, float partialTick, int packedLight, int packedOverlay) {
        float s = animatable.scale();
        super.scaleModelForRender(widthScale * s, heightScale * s, poseStack, animatable, model, isReRender, partialTick, packedLight, packedOverlay);
    }
}
