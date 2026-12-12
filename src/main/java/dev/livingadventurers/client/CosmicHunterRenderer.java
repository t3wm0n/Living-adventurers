package dev.livingadventurers.client;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.mob.CosmicHunterEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** assets: geo/entity/cosmic_hunter.geo.json, animations/entity/cosmic_hunter.animation.json, textures/entity/cosmic_hunter(.png|_glowmask.png) */
public class CosmicHunterRenderer extends GeoEntityRenderer<CosmicHunterEntity> {
    public CosmicHunterRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(LivingAdventurers.id("cosmic_hunter"), true));
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = 0.8F;
    }

    @Override
    protected float getDeathMaxRotation(CosmicHunterEntity animatable) {
        return 0.0F;
    }
}
