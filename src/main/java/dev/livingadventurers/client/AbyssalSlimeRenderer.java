package dev.livingadventurers.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.dungeon.AbyssalCoreEntity;
import dev.livingadventurers.dungeon.AbyssalCoreSlimeEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** assets: geo/entity/abyssal_core_slime.geo.json, animations/entity/abyssal_core_slime.animation.json, textures/entity/abyssal_core_slime(.png|_glowmask.png) */
public class AbyssalSlimeRenderer extends GeoEntityRenderer<AbyssalCoreSlimeEntity> {
    public AbyssalSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new SlimeModel());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = 2.0F;
    }

    @Override
    protected float getDeathMaxRotation(AbyssalCoreSlimeEntity animatable) {
        return 0.0F;
    }

    static class SlimeModel extends DefaultedEntityGeoModel<AbyssalCoreSlimeEntity> {
        SlimeModel() {
            super(LivingAdventurers.id("abyssal_core_slime"), true);
        }

        @Override
        public void setCustomAnimations(AbyssalCoreSlimeEntity animatable, long instanceId, AnimationState<AbyssalCoreSlimeEntity> state) {
            super.setCustomAnimations(animatable, instanceId, state);
            int mask = animatable.coresMask();
            for (int i = 0; i < 4; i++) {
                var bone = getAnimationProcessor().getBone("core_" + (i + 1));
                if (bone != null) bone.setHidden((mask & (1 << i)) == 0);
            }
        }
    }

    /** The core hitbox itself is invisible: the slime model draws the core. */
    public static class CoreHitboxRenderer extends EntityRenderer<AbyssalCoreEntity> {
        private static final ResourceLocation NONE = LivingAdventurers.id("textures/entity/abyssal_core_slime.png");

        public CoreHitboxRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.0F;
        }

        @Override
        public void render(AbyssalCoreEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {}

        @Override
        public ResourceLocation getTextureLocation(AbyssalCoreEntity entity) {
            return NONE;
        }
    }
}
