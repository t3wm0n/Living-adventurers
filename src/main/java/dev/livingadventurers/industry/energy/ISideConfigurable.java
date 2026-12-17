package dev.livingadventurers.industry.energy;

import net.minecraft.core.Direction;

/**
 * Implemented by BlockEntities whose sides can be configured with the Industrial Wrench
 * (INPUT / OUTPUT / DISABLED). Used by EnergyCableBlock to detach from DISABLED faces
 * and by SideOverlayRenderer to render crisp port overlays on every configurable face.
 */
public interface ISideConfigurable {
    EnergySideMode getSideMode(Direction side);

    EnergySideMode cycleSideMode(Direction side);

    /** Whether SideOverlayRenderer should draw the IN / OUT / OFF port texture on this face. */
    default boolean showSideOverlay(Direction side) {
        return true;
    }
}
