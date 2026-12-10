package dev.livingadventurers.client;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.dungeon.BoneDemonEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** assets: geo/entity/bone_demon.geo.json, animations/entity/bone_demon.animation.json, textures/entity/bone_demon(.png|_glowmask.png) */
public class BoneDemonRenderer extends GeoEntityRenderer<BoneDemonEntity> {
    public BoneDemonRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(LivingAdventurers.id("bone_demon"), true));
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = 1.4F;
    }
}
