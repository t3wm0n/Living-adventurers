package dev.livingadventurers.industry.reactor;

import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Validates the 7x7x7 Singularity Reactor shell and calculates full thermal, stability,
 * graphite wear-reduction, and RF/t metrics for the 5x5x5 customizable interior chamber.
 */
public final class ReactorStructure {
    public static final int SIZE = 7;
    public static final int BASE_RF_PER_CORE = 512;
    public static final int BASE_HEAT_PER_CORE = 100;
    public static final int NEIGHBOR_HEAT_BONUS = 25;

    public record StabilizerMetric(BlockPos pos, boolean hasCore, boolean balanced,
                                   int rfPerTick, int heatPerTick, double wearMultiplier) {}

    public record Layout(
            BlockPos minCorner,
            BlockPos center,
            List<BlockPos> powerPorts,
            List<BlockPos> stabilizers,
            List<BlockPos> fluxes,
            int coolingPower,
            int totalHeat,
            int fullOutputRf,
            int activeCores,
            int balancedCores,
            int unbalancedCores,
            int avgWearReductionPct,
            List<StabilizerMetric> metrics
    ) {}

    private ReactorStructure() {}

    /** Returns the base cooling value of a coolant block inside the 5x5x5 chamber (0 if not a coolant). */
    public static int coolantValue(BlockState state) {
        if (state.is(IndustryRegistry.GRAPHENE_BLOCK.get())) return 140;
        if (state.is(Blocks.DIAMOND_BLOCK)) return 85;
        if (state.is(IndustryRegistry.METAL_BLOCKS.get("silver").get())) return 65;
        if (state.is(Blocks.GOLD_BLOCK)) return 50;
        if (state.is(Blocks.BLUE_ICE)) return 35;
        return 0;
    }

    public static boolean isCoolant(Block block) {
        return coolantValue(block.defaultBlockState()) > 0;
    }

    /**
     * Scans up to 25 candidate anchor offsets behind the outward-facing controller so the controller
     * can be placed anywhere inside the 5x5 front face (y = 1..5, horizontal = 1..5).
     */
    @Nullable
    public static Layout find(Level level, BlockPos controllerPos, Direction front) {
        Direction back = front.getOpposite();
        Direction right = front.getCounterClockWise();

        for (int dy = 1; dy <= 5; dy++) {
            for (int dx = 1; dx <= 5; dx++) {
                // Local (0, 0, 0) corresponds to left-bottom-front corner relative to facing
                BlockPos c000 = controllerPos.relative(right, -dx).below(dy);
                BlockPos c666 = c000.relative(right, 6).relative(back, 6).above(6);
                BlockPos minCorner = new BlockPos(
                        Math.min(c000.getX(), c666.getX()),
                        Math.min(c000.getY(), c666.getY()),
                        Math.min(c000.getZ(), c666.getZ())
                );
                Layout layout = validateFromMin(level, minCorner, controllerPos);
                if (layout != null) return layout;
            }
        }
        return null;
    }

    @Nullable
    private static Layout validateFromMin(Level level, BlockPos min, BlockPos expectedController) {
        // Quick 8-corner check before scanning 343 blocks
        for (int cx : new int[]{0, 6}) {
            for (int cy : new int[]{0, 6}) {
                for (int cz : new int[]{0, 6}) {
                    BlockPos p = min.offset(cx, cy, cz);
                    if (!level.isLoaded(p) || !level.getBlockState(p).is(IndustryRegistry.REACTOR_CASING.get())) {
                        return null;
                    }
                }
            }
        }

        List<BlockPos> powerPorts = new ArrayList<>();
        List<BlockPos> stabilizers = new ArrayList<>();
        List<BlockPos> fluxes = new ArrayList<>();
        Set<BlockPos> stabilizerSet = new HashSet<>();
        Set<BlockPos> fluxSet = new HashSet<>();
        Set<BlockPos> graphiteSet = new HashSet<>();
        List<BlockPos> coolantPositions = new ArrayList<>();

        int controllersFound = 0;

        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                for (int z = 0; z < SIZE; z++) {
                    BlockPos p = min.offset(x, y, z);
                    BlockState s = level.getBlockState(p);
                    boolean bx = (x == 0 || x == 6);
                    boolean by = (y == 0 || y == 6);
                    boolean bz = (z == 0 || z == 6);
                    int boundaryAxes = (bx ? 1 : 0) + (by ? 1 : 0) + (bz ? 1 : 0);

                    if (boundaryAxes >= 2) {
                        // All 12 outer frame edges and 8 corners must be Reactor Casing
                        if (!s.is(IndustryRegistry.REACTOR_CASING.get())) return null;
                    } else if (boundaryAxes == 1) {
                        // Outer 5x5 faces
                        if (s.is(IndustryRegistry.REACTOR_CASING.get())) {
                            // ok
                        } else if (s.is(IndustryRegistry.REACTOR_POWER_PORT.get())) {
                            powerPorts.add(p.immutable());
                        } else if (!by && s.is(IndustryRegistry.TUNGSTEN_GLASS.get())) {
                            // Panoramic tungsten glass allowed on the 4 vertical 5x5 walls
                        } else if (!by && s.is(IndustryRegistry.REACTOR_CONTROLLER.get())) {
                            if (!p.equals(expectedController)) return null;
                            controllersFound++;
                        } else {
                            return null;
                        }
                    } else {
                        // Interior 5x5x5 active chamber
                        if (s.is(IndustryRegistry.SINGULARITY_STABILIZER.get())) {
                            BlockPos imm = p.immutable();
                            stabilizers.add(imm);
                            stabilizerSet.add(imm);
                        } else if (s.is(AbyssRegistry.ABYSSAL_FLUX.get())) {
                            BlockPos imm = p.immutable();
                            fluxes.add(imm);
                            fluxSet.add(imm);
                        } else if (s.is(IndustryRegistry.GRAPHITE_BLOCK.get())) {
                            graphiteSet.add(p.immutable());
                        } else if (coolantValue(s) > 0) {
                            coolantPositions.add(p.immutable());
                        }
                    }
                }
            }
        }

        if (controllersFound != 1 || powerPorts.isEmpty() || powerPorts.size() > 4) {
            return null;
        }

        // Compute active stabilizers, resonance, Abyssal Flux balancing, and graphite wear slowing
        Set<BlockPos> activeStabilizers = new HashSet<>();
        for (BlockPos sp : stabilizers) {
            if (level.getBlockEntity(sp) instanceof SingularityStabilizerBlockEntity sbe && sbe.hasCore()) {
                activeStabilizers.add(sp);
            }
        }

        List<StabilizerMetric> metrics = new ArrayList<>(stabilizers.size());
        int fullOutputRf = 0;
        int totalHeat = 0;
        int balancedCores = 0;
        int unbalancedCores = 0;
        double wearRedSum = 0.0;

        for (BlockPos sp : stabilizers) {
            boolean hasCore = activeStabilizers.contains(sp);
            int adjActive = 0;
            int adjFlux = 0;
            int adjGraphite = 0;
            for (Direction d : Direction.values()) {
                BlockPos n = sp.relative(d);
                if (activeStabilizers.contains(n)) adjActive++;
                if (fluxSet.contains(n)) adjFlux++;
                if (graphiteSet.contains(n)) adjGraphite++;
            }
            boolean balanced = adjFlux > 0;
            double wearRed = Math.min(0.75, 0.20 * adjGraphite);
            double wearMul = 1.0 - wearRed;

            int rf = 0;
            int heat = 0;
            if (hasCore) {
                double mul = 1.0 + 0.15 * adjActive + (balanced ? 0.25 : 0.0);
                rf = (int) Math.round(BASE_RF_PER_CORE * mul);
                heat = BASE_HEAT_PER_CORE + NEIGHBOR_HEAT_BONUS * adjActive;
                fullOutputRf += rf;
                totalHeat += heat;
                wearRedSum += wearRed;
                if (balanced) balancedCores++;
                else unbalancedCores++;
            }
            metrics.add(new StabilizerMetric(sp, hasCore, balanced, rf, heat, wearMul));
        }

        // Compute total cooling (+50% bonus when touching any Stabilizer or Abyssal Flux)
        int coolingPower = 0;
        for (BlockPos cp : coolantPositions) {
            int base = coolantValue(level.getBlockState(cp));
            boolean adjacentCoreOrFlux = false;
            for (Direction d : Direction.values()) {
                BlockPos n = cp.relative(d);
                if (stabilizerSet.contains(n) || fluxSet.contains(n)) {
                    adjacentCoreOrFlux = true;
                    break;
                }
            }
            coolingPower += adjacentCoreOrFlux ? (int) Math.round(base * 1.5) : base;
        }

        int activeCores = activeStabilizers.size();
        int avgWearRedPct = activeCores > 0 ? (int) Math.round(100.0 * wearRedSum / activeCores) : 0;

        return new Layout(
                min.immutable(),
                min.offset(3, 3, 3),
                List.copyOf(powerPorts),
                List.copyOf(stabilizers),
                List.copyOf(fluxes),
                coolingPower,
                totalHeat,
                fullOutputRf,
                activeCores,
                balancedCores,
                unbalancedCores,
                avgWearRedPct,
                List.copyOf(metrics)
        );
    }
}
