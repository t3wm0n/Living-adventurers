package dev.livingadventurers.abyss;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * The 3x5x3 vacuum press, anchored on its pedestal (y = 0):
 * - y = 0: pedestal in center, 8 casings around it.
 * - y = 1: corners hold 2 casings, 1 controller and 1 battery; 4 cardinal sides open; center holds recipe block (or air for powders).
 * - y = 2: corners hold 4 casings; 4 cardinal sides and center open (2-block walk-in clearance).
 * - y = 3: corners hold 4 casings; center holds Press Casing OR Flux Conveyor (enables stack batching in surrounding fluxes);
 *          4 cardinal sides hold the 4 Abyssal Flux cells suspended on claws.
 * - y = 4: full 3x3 cap of 9 casings sealing the top of the press.
 */
public final class PressStructure {
    public record Layout(BlockPos pedestal, BlockPos center, BlockPos controller, BlockPos battery, List<BlockPos> fluxes, boolean conveyor) {}

    private PressStructure() {}

    /** True when a Flux Conveyor sits directly adjacent (horizontally) to the given Abyssal Flux cell. */
    public static boolean hasAdjacentConveyor(Level level, BlockPos fluxPos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(fluxPos.relative(d)).is(IndustryRegistry.FLUX_CONVEYOR.get())) {
                return true;
            }
        }
        return false;
    }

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

    private static boolean isOpen(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    public static Layout validate(Level level, BlockPos pedestal) {
        if (!level.getBlockState(pedestal).is(AbyssRegistry.PRESS_PEDESTAL.get())) return null;
        if (!isOpen(level, pedestal.above(2))) return null;
        BlockPos controller = null;
        BlockPos battery = null;
        int casings = 0;
        boolean conveyor = false;
        List<BlockPos> fluxes = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!level.getBlockState(pedestal.offset(dx, 4, dz)).is(AbyssRegistry.PRESS_CASING.get())) return null;
                boolean centre = dx == 0 && dz == 0;
                boolean corner = dx != 0 && dz != 0;
                if (!centre && !level.getBlockState(pedestal.offset(dx, 0, dz)).is(AbyssRegistry.PRESS_CASING.get())) return null;
                if (centre) {
                    BlockState hub = level.getBlockState(pedestal.offset(0, 3, 0));
                    if (hub.is(IndustryRegistry.FLUX_CONVEYOR.get())) {
                        conveyor = true;
                    } else if (!hub.is(AbyssRegistry.PRESS_CASING.get())) {
                        return null;
                    }
                    continue;
                }
                BlockPos pos1 = pedestal.offset(dx, 1, dz);
                BlockPos pos2 = pedestal.offset(dx, 2, dz);
                BlockPos pos3 = pedestal.offset(dx, 3, dz);
                if (corner) {
                    BlockState s1 = level.getBlockState(pos1);
                    if (s1.is(AbyssRegistry.PRESS_CASING.get())) casings++;
                    else if (s1.is(AbyssRegistry.PRESS_CONTROLLER.get()) && controller == null) controller = pos1;
                    else if (s1.is(AbyssRegistry.PRESS_BATTERY.get()) && battery == null) battery = pos1;
                    else return null;
                    if (!level.getBlockState(pos2).is(AbyssRegistry.PRESS_CASING.get())) return null;
                    if (!level.getBlockState(pos3).is(AbyssRegistry.PRESS_CASING.get())) return null;
                } else {
                    if (!isOpen(level, pos1) || !isOpen(level, pos2)) return null;
                    if (!level.getBlockState(pos3).is(AbyssRegistry.ABYSSAL_FLUX.get())) return null;
                    fluxes.add(pos3);
                }
            }
        }
        if (controller == null || battery == null || casings != 2 || fluxes.size() != 4) return null;
        return new Layout(pedestal, pedestal.above(), controller, battery, fluxes, conveyor);
    }
}
