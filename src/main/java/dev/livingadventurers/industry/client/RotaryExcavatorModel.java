package dev.livingadventurers.industry.client;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.excavator.RotaryExcavatorBlockEntity;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;

/**
 * Custom GeckoLib 4 GeoModel for the Claude Bucket-Wheel Excavator:
 * - Loads geo/block/bucket_wheel_excavator.geo.json, animations/block/bucket_wheel_excavator.animation.json,
 *   textures/block/bucket_wheel_excavator.png (and _glowmask.png via AutoGlowingGeoLayer).
 * - Dynamically rotates `turret_rotator` to aim the bucket wheel right at the block currently being excavated!
 */
public class RotaryExcavatorModel extends DefaultedBlockGeoModel<RotaryExcavatorBlockEntity> {
    public RotaryExcavatorModel() {
        super(LivingAdventurers.id("bucket_wheel_excavator"));
    }

    @Override
    public void setCustomAnimations(RotaryExcavatorBlockEntity animatable, long instanceId, AnimationState<RotaryExcavatorBlockEntity> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);
        GeoBone turret = getAnimationProcessor().getBone("turret_rotator");
        if (turret != null) {
            float blockRotDeg = switch (animatable.facing()) {
                case WEST -> 90.0F;
                case SOUTH -> 180.0F;
                case EAST -> 270.0F;
                default -> 0.0F; // NORTH
            };
            float partialTick = animationState.getPartialTick();
            float worldYawDeg = animatable.smoothTurretYawDeg(partialTick);
            turret.setRotY((float) Math.toRadians(worldYawDeg - blockRotDeg));
        }
    }
}
