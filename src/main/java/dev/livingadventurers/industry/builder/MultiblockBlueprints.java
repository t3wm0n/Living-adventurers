package dev.livingadventurers.industry.builder;

import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared exact blueprints of all 9 multiblock structures in Living Adventurers.
 * Local coordinates:
 * - lx in [0 .. sizeX-1] from left to right when looking at the structure's front face
 * - ly in [0 .. sizeY-1] from bottom to top
 * - lz in [0 .. sizeZ-1] from front (facing player) to back (away from player)
 */
public final class MultiblockBlueprints {
    public record Voxel(int x, int y, int z, BlockState state, boolean orientFront) {
        public BlockState orientedState(Direction front) {
            if (orientFront && state.hasProperty(HorizontalDirectionalBlock.FACING)) {
                return state.setValue(HorizontalDirectionalBlock.FACING, front);
            }
            return state;
        }
    }

    public record Blueprint(
            String id,
            String sizeLabel,
            int sizeX, int sizeY, int sizeZ,
            ItemStack icon,
            List<Voxel> voxels,
            List<ItemStack> requiredItems
    ) {
        /**
         * Places the multiblock to the LEFT of the Structure Builder (with a 1-block walkable gap),
         * flush with the Builder's front line and floor level, facing the player.
         */
        public BlockPos toWorldPos(BlockPos builderPos, Direction builderFacing, int lx, int ly, int lz) {
            Direction left = builderFacing.getClockWise();
            Direction back = builderFacing.getOpposite();
            int offsetLeft = 2 + (sizeX - 1 - lx);
            return builderPos.relative(left, offsetLeft).relative(back, lz).above(ly);
        }
    }

    private static List<Blueprint> cached;

    public static List<Blueprint> all() {
        if (cached == null) {
            cached = List.of(
                    buildCoreFurnace(),
                    buildVacuumPress(),
                    buildThermalTurbine(),
                    buildIndustrialSolar(),
                    buildHelioCollector(),
                    buildInductionPad(),
                    buildAtomicAssembler(),
                    buildRotaryExcavator(),
                    buildSingularityReactor()
            );
        }
        return cached;
    }

    public static int count() {
        return all().size();
    }

    public static Blueprint byIndex(int idx) {
        List<Blueprint> list = all();
        if (idx < 0 || idx >= list.size()) return list.get(0);
        return list.get(idx);
    }

    private static List<ItemStack> aggregateRequired(List<Voxel> voxels) {
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (Voxel v : voxels) {
            Block b = v.state().getBlock();
            Item it = b == AbyssRegistry.ABYSSAL_FLUX.get() ? AbyssRegistry.FLUX_BUCKET.get() : b.asItem();
            if (it == Items.AIR) continue;
            counts.merge(it, 1, Integer::sum);
        }
        List<ItemStack> out = new ArrayList<>(counts.size());
        for (var e : counts.entrySet()) {
            out.add(new ItemStack(e.getKey(), e.getValue()));
        }
        return List.copyOf(out);
    }

    private static Blueprint make(String id, String sizeLabel, int sx, int sy, int sz, ItemStack icon, List<Voxel> v) {
        return new Blueprint(id, sizeLabel, sx, sy, sz, icon, List.copyOf(v), aggregateRequired(v));
    }

    private static Blueprint buildCoreFurnace() {
        List<Voxel> v = new ArrayList<>();
        BlockState core = ModRegistry.FLAME_CORE_BLOCK.get().defaultBlockState();
        BlockState casing = ModRegistry.CORE_FURNACE_CASING.get().defaultBlockState();
        BlockState maw = ModRegistry.CORE_FURNACE.get().defaultBlockState();
        BlockState cruc = IndustryRegistry.FURNACE_CRUCIBLE.get().defaultBlockState();
        BlockState volc = ModRegistry.FURNACE_VOLCANO.get().defaultBlockState();
        BlockState vent = ModRegistry.FURNACE_HEAT_VENT.get().defaultBlockState();
        for (int y = 0; y < 5; y++) {
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) {
                    if (y == 0) v.add(new Voxel(x, y, z, core, false));
                    else if (y == 2 && x == 1 && z == 0) v.add(new Voxel(x, y, z, maw, true));
                    else if (y == 2 && x == 1 && z == 1) v.add(new Voxel(x, y, z, cruc, false));
                    else if (y == 3 && x == 1 && z == 1) v.add(new Voxel(x, y, z, volc, false));
                    else if (y == 4 && x == 1 && z == 1) v.add(new Voxel(x, y, z, vent, false));
                    else v.add(new Voxel(x, y, z, casing, false));
                }
            }
        }
        return make("core_furnace", "3x5x3", 3, 5, 3, new ItemStack(ModRegistry.CORE_FURNACE_ITEM.get()), v);
    }

    private static Blueprint buildVacuumPress() {
        List<Voxel> v = new ArrayList<>();
        BlockState casing = AbyssRegistry.PRESS_CASING.get().defaultBlockState();
        BlockState ped = AbyssRegistry.PRESS_PEDESTAL.get().defaultBlockState();
        BlockState ctrl = AbyssRegistry.PRESS_CONTROLLER.get().defaultBlockState();
        BlockState bat = AbyssRegistry.PRESS_BATTERY.get().defaultBlockState();
        BlockState flux = AbyssRegistry.ABYSSAL_FLUX.get().defaultBlockState();
        BlockState conv = IndustryRegistry.FLUX_CONVEYOR.get().defaultBlockState();
        for (int y = 0; y < 5; y++) {
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) {
                    boolean center = (x == 1 && z == 1);
                    boolean corner = (x != 1 && z != 1);
                    if (y == 0) v.add(new Voxel(x, y, z, center ? ped : casing, false));
                    else if (y == 1 && corner) {
                        if (x == 0 && z == 0) v.add(new Voxel(x, y, z, ctrl, false));
                        else if (x == 2 && z == 0) v.add(new Voxel(x, y, z, bat, false));
                        else v.add(new Voxel(x, y, z, casing, false));
                    } else if (y == 2 && corner) v.add(new Voxel(x, y, z, casing, false));
                    else if (y == 3) {
                        if (center) v.add(new Voxel(x, y, z, conv, false));
                        else if (corner) v.add(new Voxel(x, y, z, casing, false));
                        else v.add(new Voxel(x, y, z, flux, false));
                    } else if (y == 4) v.add(new Voxel(x, y, z, casing, false));
                }
            }
        }
        return make("vacuum_press", "3x5x3", 3, 5, 3, new ItemStack(AbyssRegistry.PRESS_CONTROLLER_ITEM.get()), v);
    }

    private static Blueprint buildThermalTurbine() {
        List<Voxel> v = new ArrayList<>();
        BlockState casing = ModRegistry.CORE_FURNACE_CASING.get().defaultBlockState();
        BlockState vent = ModRegistry.FURNACE_HEAT_VENT.get().defaultBlockState();
        BlockState turb = IndustryRegistry.THERMAL_TURBINE.get().defaultBlockState();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                v.add(new Voxel(x, 0, z, (x == 1 && z == 1) ? vent : casing, false));
            }
        }
        v.add(new Voxel(1, 1, 1, turb, false));
        return make("thermal_turbine", "3x2x3", 3, 2, 3, new ItemStack(IndustryRegistry.THERMAL_TURBINE_ITEM.get()), v);
    }

    private static Blueprint buildIndustrialSolar() {
        List<Voxel> v = new ArrayList<>();
        BlockState frame = IndustryRegistry.STEEL_MACHINE_FRAME.get().defaultBlockState();
        BlockState solar = IndustryRegistry.INDUSTRIAL_SOLAR.get().defaultBlockState();
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                v.add(new Voxel(x, 0, z, frame, false));
                v.add(new Voxel(x, 1, z, solar, false));
            }
        }
        return make("industrial_solar", "2x2x2", 2, 2, 2, new ItemStack(IndustryRegistry.INDUSTRIAL_SOLAR_ITEM.get()), v);
    }

    private static Blueprint buildHelioCollector() {
        List<Voxel> v = new ArrayList<>();
        BlockState frame = IndustryRegistry.HEAVY_MACHINE_FRAME.get().defaultBlockState();
        BlockState mod = IndustryRegistry.HELIO_COLLECTOR.get().defaultBlockState();
        BlockState core = IndustryRegistry.HELIO_CORE.get().defaultBlockState();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                v.add(new Voxel(x, 0, z, frame, false));
                v.add(new Voxel(x, 1, z, (x == 1 && z == 1) ? core : mod, false));
            }
        }
        return make("helio_collector", "3x2x3", 3, 2, 3, new ItemStack(IndustryRegistry.HELIO_CORE_ITEM.get()), v);
    }

    private static Blueprint buildInductionPad() {
        List<Voxel> v = new ArrayList<>();
        BlockState pad = IndustryRegistry.INDUCTION_PAD.get().defaultBlockState();
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                v.add(new Voxel(x, 0, z, pad, false));
            }
        }
        return make("induction_pad", "2x1x2", 2, 1, 2, new ItemStack(IndustryRegistry.INDUCTION_PAD_ITEM.get()), v);
    }

    private static Blueprint buildAtomicAssembler() {
        List<Voxel> v = new ArrayList<>();
        BlockState frame = IndustryRegistry.HEAVY_MACHINE_FRAME.get().defaultBlockState();
        BlockState glass = IndustryRegistry.TUNGSTEN_GLASS.get().defaultBlockState();
        BlockState ctrl = IndustryRegistry.ATOMIC_ASSEMBLER.get().defaultBlockState();
        for (int y = 0; y < 4; y++) {
            for (int x = 0; x < 4; x++) {
                for (int z = 0; z < 4; z++) {
                    boolean edgeX = (x == 0 || x == 3), edgeZ = (z == 0 || z == 3);
                    if (y == 0) v.add(new Voxel(x, y, z, (x == 1 && z == 0) ? ctrl : frame, x == 1 && z == 0));
                    else if (y == 3) v.add(new Voxel(x, y, z, frame, false));
                    else if (edgeX && edgeZ) v.add(new Voxel(x, y, z, frame, false));
                    else if (edgeX ^ edgeZ) v.add(new Voxel(x, y, z, glass, false));
                }
            }
        }
        return make("atomic_assembler", "4x4x4", 4, 4, 4, new ItemStack(IndustryRegistry.ATOMIC_ASSEMBLER_ITEM.get()), v);
    }

    private static Blueprint buildRotaryExcavator() {
        List<Voxel> v = new ArrayList<>();
        BlockState frame = IndustryRegistry.HEAVY_MACHINE_FRAME.get().defaultBlockState();
        BlockState casing = IndustryRegistry.EXCAVATOR_CASING.get().defaultBlockState();
        BlockState glass = IndustryRegistry.TUNGSTEN_GLASS.get().defaultBlockState();
        BlockState ctrl = IndustryRegistry.EXCAVATOR_CONTROLLER.get().defaultBlockState();
        BlockState pPort = IndustryRegistry.EXCAVATOR_POWER_PORT.get().defaultBlockState();
        BlockState oPort = IndustryRegistry.EXCAVATOR_OUTPUT_PORT.get().defaultBlockState();
        for (int y = 0; y <= 2; y++) {
            for (int x = 0; x <= 4; x++) {
                for (int z = 0; z <= 2; z++) {
                    if (y == 0) {
                        v.add(new Voxel(x, y, z, (x == 0 || x == 4) ? frame : casing, false));
                    } else if (y == 1) {
                        if (x == 2 && z == 0) v.add(new Voxel(x, y, z, ctrl, true));
                        else if ((x == 1 || x == 3) && z == 0) v.add(new Voxel(x, y, z, glass, false));
                        else if (x == 1 && z == 2) v.add(new Voxel(x, y, z, pPort, false));
                        else if (x == 3 && z == 2) v.add(new Voxel(x, y, z, oPort, false));
                        else v.add(new Voxel(x, y, z, casing, false));
                    } else if (x >= 1 && x <= 3) {
                        v.add(new Voxel(x, y, z, casing, false));
                    }
                }
            }
        }
        return make("rotary_excavator", "5x3x3", 5, 3, 3, new ItemStack(IndustryRegistry.EXCAVATOR_CONTROLLER_ITEM.get()), v);
    }

    private static Blueprint buildSingularityReactor() {
        List<Voxel> v = new ArrayList<>();
        BlockState casing = IndustryRegistry.REACTOR_CASING.get().defaultBlockState();
        BlockState glass = IndustryRegistry.TUNGSTEN_GLASS.get().defaultBlockState();
        BlockState ctrl = IndustryRegistry.REACTOR_CONTROLLER.get().defaultBlockState();
        BlockState port = IndustryRegistry.REACTOR_POWER_PORT.get().defaultBlockState();
        BlockState stab = IndustryRegistry.SINGULARITY_STABILIZER.get().defaultBlockState();
        BlockState flux = AbyssRegistry.ABYSSAL_FLUX.get().defaultBlockState();
        BlockState graph = IndustryRegistry.GRAPHITE_BLOCK.get().defaultBlockState();
        BlockState cooling = IndustryRegistry.GRAPHENE_BLOCK.get().defaultBlockState();
        for (int y = 0; y < 7; y++) {
            for (int x = 0; x < 7; x++) {
                for (int z = 0; z < 7; z++) {
                    boolean bx = (x == 0 || x == 6), by = (y == 0 || y == 6), bz = (z == 0 || z == 6);
                    int edges = (bx ? 1 : 0) + (by ? 1 : 0) + (bz ? 1 : 0);
                    if (edges >= 2) v.add(new Voxel(x, y, z, casing, false));
                    else if (edges == 1) {
                        if (by) v.add(new Voxel(x, y, z, casing, false));
                        else if (z == 0 && x == 3 && y == 1) v.add(new Voxel(x, y, z, ctrl, true));
                        else if (z == 6 && x == 3 && y == 1) v.add(new Voxel(x, y, z, port, false));
                        else v.add(new Voxel(x, y, z, glass, false));
                    } else if (y == 3) {
                        if ((x == 2 || x == 4) && (z == 2 || z == 4)) v.add(new Voxel(x, y, z, stab, false));
                        else if (x == 3 && z == 3) v.add(new Voxel(x, y, z, cooling, false));
                        else if ((x == 3 && (z == 2 || z == 4)) || (z == 3 && (x == 2 || x == 4))) v.add(new Voxel(x, y, z, flux, false));
                    } else if (y == 2 && (x == 2 || x == 4) && (z == 2 || z == 4)) {
                        v.add(new Voxel(x, y, z, graph, false));
                    } else if (y == 4 && (x == 2 || x == 4) && (z == 2 || z == 4)) {
                        v.add(new Voxel(x, y, z, cooling, false));
                    }
                }
            }
        }
        return make("singularity_reactor", "7x7x7", 7, 7, 7, new ItemStack(IndustryRegistry.REACTOR_CONTROLLER_ITEM.get()), v);
    }

    private MultiblockBlueprints() {}
}
