package dev.livingadventurers.abyss;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** The 3x3x3 vacuum press, anchored on its pedestal. */
public final class PressStructure {
    public record Layout(BlockPos pedestal, BlockPos center, BlockPos controller, BlockPos battery, List<BlockPos> fluxes) {}

    private PressStructure() {}

    /** The layout the controller belongs to, or null if no complete press stands around it. */
    public static Layout find(Level level, BlockPos controller) {
        for (int dx = -1; dx <= 1; dx += 2) {
            for (int dz = -1; dz <= 1; dz += 2) {
                BlockPos pedestal = controller.offset(dx, -1, dz);
                Layout layout = validate(level, pedestal);
                if (layout != null && layout.controller().equals(controller)) return layout;
            }
        }
        return null;
    }

    public static Layout validate(Level level, BlockPos pedestal) {
        if (!level.getBlockState(pedestal).is(AbyssRegistry.PRESS_PEDESTAL.get())) return null;
        BlockPos controller = null;
        BlockPos battery = null;
        int casings = 0;
        List<BlockPos> fluxes = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean centre = dx == 0 && dz == 0;
                if (!centre && !level.getBlockState(pedestal.offset(dx, 0, dz)).is(AbyssRegistry.PRESS_CASING.get())) return null;
                if (!level.getBlockState(pedestal.offset(dx, 2, dz)).is(AbyssRegistry.PRESS_CASING.get())) return null;
                if (centre) continue;
                BlockPos pos = pedestal.offset(dx, 1, dz);
                BlockState state = level.getBlockState(pos);
                if (dx != 0 && dz != 0) {
                    if (state.is(AbyssRegistry.PRESS_CASING.get())) casings++;
                    else if (state.is(AbyssRegistry.PRESS_CONTROLLER.get()) && controller == null) controller = pos;
                    else if (state.is(AbyssRegistry.PRESS_BATTERY.get()) && battery == null) battery = pos;
                    else return null;
                } else if (state.is(AbyssRegistry.ABYSSAL_FLUX.get())) {
                    fluxes.add(pos);
                } else {
                    return null;
                }
            }
        }
        if (controller == null || battery == null || casings != 2 || fluxes.size() != 4) return null;
        return new Layout(pedestal, pedestal.above(), controller, battery, fluxes);
    }
}
