package dev.livingadventurers.client;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.dungeon.BabaYagaHutEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class HutRenderer extends GeoEntityRenderer<BabaYagaHutEntity> {
    public HutRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(LivingAdventurers.id("baba_yaga_hut"), false));
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.scaleWidth = 0.7F;
        this.scaleHeight = 0.7F;
        this.shadowRadius = 2.0F;
    }
}
