package dev.livingadventurers.client;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.mob.MadAdventurerEntity;
import dev.livingadventurers.mob.MimicEntity;
import dev.livingadventurers.mob.SkeletonMageEntity;
import dev.livingadventurers.mob.SkeletonWarriorEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public final class MobRenderers {
    public static class Mimic extends GeoEntityRenderer<MimicEntity> {
        public Mimic(EntityRendererProvider.Context context) {
            super(context, new MimicModel());
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
            this.shadowRadius = 0.5F;
        }
    }

    static class MimicModel extends DefaultedEntityGeoModel<MimicEntity> {
        MimicModel() {
            super(LivingAdventurers.id("mimic"));
        }

        @Override
        public ResourceLocation getTextureResource(MimicEntity mimic) {
            return LivingAdventurers.id("textures/entity/mimic/" + mimic.disguise().id() + ".png");
        }

        @Override
        public void setCustomAnimations(MimicEntity mimic, long instanceId, AnimationState<MimicEntity> state) {
            super.setCustomAnimations(mimic, instanceId, state);
            boolean chest = mimic.disguise() == MimicEntity.Disguise.CHEST;
            var block = getAnimationProcessor().getBone("shell_b");
            var box = getAnimationProcessor().getBone("shell_c");
            var legs = getAnimationProcessor().getBone("legs");
            if (block != null) block.setHidden(chest);
            if (box != null) box.setHidden(!chest);
            if (legs != null) legs.setHidden(!mimic.isRevealed());
        }
    }

    public static class Mad extends GeoEntityRenderer<MadAdventurerEntity> {
        public Mad(EntityRendererProvider.Context context) {
            super(context, new DefaultedEntityGeoModel<>(LivingAdventurers.id("mad_adventurer"), true));
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
            this.shadowRadius = 0.5F;
        }
    }

    public static class SkeletonWarrior extends GeoEntityRenderer<SkeletonWarriorEntity> {
        public SkeletonWarrior(EntityRendererProvider.Context context) {
            super(context, new DefaultedEntityGeoModel<>(LivingAdventurers.id("skeleton_warrior"), true));
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
            this.shadowRadius = 0.5F;
        }
    }

    public static class SkeletonMage extends GeoEntityRenderer<SkeletonMageEntity> {
        public SkeletonMage(EntityRendererProvider.Context context) {
            super(context, new MageModel());
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
            this.shadowRadius = 0.5F;
        }
    }

    static class MageModel extends DefaultedEntityGeoModel<SkeletonMageEntity> {
        MageModel() {
            super(LivingAdventurers.id("skeleton_mage"), true);
        }

        @Override
        public ResourceLocation getTextureResource(SkeletonMageEntity mage) {
            return LivingAdventurers.id("textures/entity/skeleton_mage/" + mage.school().id() + ".png");
        }
    }

    public static class Beast<T extends dev.livingadventurers.mob.elemental.ElementalBeast> extends GeoEntityRenderer<T> {
        public Beast(EntityRendererProvider.Context context, String id) {
            super(context, new DefaultedEntityGeoModel<>(LivingAdventurers.id(id), true));
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
            this.shadowRadius = 0.9F;
        }
    }

    private MobRenderers() {}
}
