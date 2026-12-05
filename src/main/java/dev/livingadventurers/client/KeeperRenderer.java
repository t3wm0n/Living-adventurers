package dev.livingadventurers.client;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.dungeon.KeeperEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class KeeperRenderer extends GeoEntityRenderer<KeeperEntity> {
    public KeeperRenderer(EntityRendererProvider.Context context) {
        super(context, new KeeperModel());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = 1.2F;
    }

    /** assets: geo/entity/keeper.geo.json, animations/entity/keeper.animation.json, textures/entity/keeper(.png|_glowmask.png) */
    static class KeeperModel extends DefaultedEntityGeoModel<KeeperEntity> {
        KeeperModel() {
            super(LivingAdventurers.id("keeper"), true);
        }

        @Override
        public void setCustomAnimations(KeeperEntity animatable, long instanceId, AnimationState<KeeperEntity> state) {
            super.setCustomAnimations(animatable, instanceId, state);
            var shield = getAnimationProcessor().getBone("shield");
            if (shield != null) shield.setHidden(!animatable.isShielded());
        }
    }
}
