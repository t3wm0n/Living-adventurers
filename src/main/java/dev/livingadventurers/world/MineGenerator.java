package dev.livingadventurers.world;

import dev.livingadventurers.LivingAdventurers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A walkable square spiral down to a random depth, a tunnel, and a cave with ore left in its walls.
 * Which ores appear depends on how deep the cave is.
 */
final class MineGenerator {
    private static final int SHAFT_X = 4;
    private static final int SHAFT_Z = 5;
    private static final int MIN_DEPTH = 16;
    private static final int MAX_DEPTH = 46;
    private static final int TUNNEL_LENGTH = 7;
    /** Clockwise around the central pillar. Odd indexes are edge cells, even ones corners. */
    private static final int[][] RING = {{-1, -1}, {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}};

    private final CampBuilder b;
    private final RandomSource random;
    private final BlockPos top;
    /** Every air cell of the mine; the shell around them is sealed against fluids and gravel. */
    private final Set<BlockPos> open = new LinkedHashSet<>();

    private MineGenerator(CampBuilder b, RandomSource random) {
        this.b = b;
        this.random = random;
        this.top = b.pos(SHAFT_X, 0, SHAFT_Z);
    }

    static void dig(CampBuilder builder, RandomSource random) {
        MineGenerator mine = new MineGenerator(builder, random);
        // Even depth makes the last step an edge cell, so the tunnel leaves in a straight line.
        int depth = (MIN_DEPTH + random.nextInt(MAX_DEPTH - MIN_DEPTH + 1)) & ~1;
        int limit = (builder.origin.getY() - builder.level.getMinBuildHeight() - 14) & ~1;
        depth = Math.min(depth, limit);
        // Shallower than this, the cave dome would break through the surface.
        if (depth < 14) return;
        mine.shaft(depth);
        mine.headframe();
        mine.tunnelAndCave(depth);
        builder.finishShapes();
    }

    private void shaft(int depth) {
        for (int y = -(depth + 1); y <= -1; y++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos pos = top.offset(dx, y, dz);
                    boolean border = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    if (border || y == -(depth + 1)) {
                        seal(pos);
                    } else if (dx == 0 && dz == 0) {
                        place(pos, Blocks.STONE_BRICKS.defaultBlockState());
                    } else {
                        carve(pos);
                    }
                }
            }
        }
        for (int i = 0; i < depth; i++) {
            BlockPos step = stepPos(i);
            BlockPos previous = stepPos(i - 1);
            Direction uphill = direction(previous.getX() - step.getX(), previous.getZ() - step.getZ());
            open.remove(step);
            place(step, Blocks.COBBLESTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, uphill));
            // A torch on the outer wall every few steps.
            if (i % 6 == 3) {
                int[] cell = RING[Math.floorMod(i, RING.length)];
                if (cell[0] == 0 || cell[1] == 0) {
                    BlockPos torch = step.above(2);
                    seal(torch.relative(direction(cell[0], cell[1])));
                    place(torch, Blocks.WALL_TORCH.defaultBlockState()
                            .setValue(WallTorchBlock.FACING, direction(cell[0], cell[1]).getOpposite()));
                }
            }
        }
    }

    private BlockPos stepPos(int i) {
        int[] cell = RING[Math.floorMod(i, RING.length)];
        return top.offset(cell[0], -(i + 1), cell[1]);
    }

    private static Direction direction(int dx, int dz) {
        if (dx > 0) return Direction.EAST;
        if (dx < 0) return Direction.WEST;
        return dz > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    /** Posts, roof and a railing with the entrance on the camp side, above the first step. */
    private void headframe() {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) != 2 && Math.abs(dz) != 2) continue;
                boolean post = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                boolean entrance = dz == -2 && dx == -1;
                int x = SHAFT_X + dx;
                int z = SHAFT_Z + dz;
                if (post) b.fill(x, 0, z, x, 2, z, Blocks.SPRUCE_LOG);
                else if (!entrance) b.connect(x, 0, z, Blocks.SPRUCE_FENCE);
            }
        }
        b.fill(SHAFT_X - 2, 3, SHAFT_Z - 2, SHAFT_X + 2, 3, SHAFT_Z + 2, Blocks.SPRUCE_SLAB);
        b.set(SHAFT_X - 2, 4, SHAFT_Z - 2, Blocks.LANTERN);
    }

    private void tunnelAndCave(int depth) {
        BlockPos last = stepPos(depth - 1);
        int[] cell = RING[Math.floorMod(depth - 1, RING.length)];
        Direction out = direction(cell[0], cell[1]);
        Direction side = out.getClockWise();

        List<BlockPos> tunnel = new ArrayList<>();
        for (int k = 1; k <= TUNNEL_LENGTH; k++) {
            BlockPos floor = last.relative(out, k);
            seal(floor);
            for (int y = 1; y <= 3; y++) {
                carve(floor.above(y));
                tunnel.add(floor.above(y));
            }
        }

        int radius = 6 + random.nextInt(3);
        int height = 5 + random.nextInt(3);
        BlockPos center = last.relative(out, TUNNEL_LENGTH + radius - 1);
        Set<BlockPos> cave = new LinkedHashSet<>();
        blob(cave, center, radius, height, last.getY());
        for (int pocket = 0; pocket < 2; pocket++) {
            int sign = pocket == 0 ? 1 : -1;
            blob(cave, center.relative(side, sign * (radius - 2)).relative(out, random.nextInt(4)),
                    3 + random.nextInt(2), 3 + random.nextInt(2), last.getY());
        }
        cave.forEach(this::carve);
        cave.removeIf(pos -> !open.contains(pos));

        List<BlockPos> shell = new ArrayList<>();
        Set<BlockPos> seen = new LinkedHashSet<>();
        for (BlockPos pos : List.copyOf(open)) {
            if (pos.getY() > last.getY() + height + 4) continue;
            for (Direction d : Direction.values()) {
                BlockPos next = pos.relative(d);
                if (open.contains(next) || !seen.add(next)) continue;
                seal(next);
                if (cave.contains(pos) && isRock(next)) shell.add(next);
            }
        }
        placeOres(shell, depth);
        furnish(last, out, cave);
    }

    /** An irregular dome with a flat floor at floorY. */
    private void blob(Set<BlockPos> cells, BlockPos center, int radius, int height, int floorY) {
        double phaseX = random.nextDouble() * 6.0;
        double phaseZ = random.nextDouble() * 6.0;
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                for (int dy = 0; dy <= height; dy++) {
                    double nx = dx / (double) radius;
                    double nz = dz / (double) radius;
                    double ny = dy / (double) height;
                    double wobble = 0.18 * Math.sin(dx * 0.9 + phaseX + dy * 0.5) * Math.cos(dz * 0.8 + phaseZ);
                    if (nx * nx + ny * ny + nz * nz + wobble < 1.0) {
                        cells.add(new BlockPos(center.getX() + dx, floorY + 1 + dy, center.getZ() + dz));
                    }
                }
            }
        }
    }

    /** Leftover veins: more of them the deeper the cave is. */
    private void placeOres(List<BlockPos> shell, int depth) {
        if (shell.isEmpty()) return;
        Set<BlockPos> available = new LinkedHashSet<>(shell);
        int veins = 10 + depth / 4;
        for (int vein = 0; vein < veins; vein++) {
            MineOres.Entry ore = MineOres.roll(depth, random);
            if (ore == null) return;
            BlockPos current = shell.get(random.nextInt(shell.size()));
            int size = ore.minVein() + random.nextInt(ore.maxVein() - ore.minVein() + 1);
            // Random walk over neighbouring wall blocks keeps each vein connected.
            for (int tries = 0; size > 0 && tries < 24; tries++) {
                if (available.remove(current)) {
                    boolean deep = current.getY() < 0 || b.level.getBlockState(current).is(Blocks.DEEPSLATE);
                    place(current, (deep ? ore.deepslate() : ore.block()).defaultBlockState());
                    size--;
                }
                BlockPos next = current.relative(Direction.values()[random.nextInt(6)]);
                if (available.contains(next)) current = next;
            }
        }
    }

    private void furnish(BlockPos last, Direction out, Set<BlockPos> cave) {
        // Rails and timber supports along the tunnel.
        RailShape shape = out.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
        Direction side = out.getClockWise();
        for (int k = 1; k <= TUNNEL_LENGTH; k++) {
            BlockPos floor = last.relative(out, k);
            if (random.nextInt(5) > 0) {
                place(floor.above(), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape));
            }
            if (k == 2 || k == 6) {
                // Beam across the ceiling, held by a lantern-lit post in the side wall.
                place(floor.above(3), Blocks.OAK_PLANKS.defaultBlockState());
                for (int s : new int[]{-1, 1}) {
                    BlockPos wall = floor.relative(side, s);
                    for (int y = 1; y <= 3; y++) place(wall.above(y), Blocks.OAK_LOG.defaultBlockState());
                }
            }
        }
        List<BlockPos> floorCells = cave.stream()
                .filter(p -> p.getY() == last.getY() + 1 && p.distManhattan(last) > TUNNEL_LENGTH + 2)
                .toList();
        if (floorCells.isEmpty()) return;
        for (int i = 0; i < 6; i++) {
            BlockPos pos = floorCells.get(random.nextInt(floorCells.size()));
            if (b.level.getBlockState(pos).isAir()) place(pos, Blocks.TORCH.defaultBlockState());
        }
        for (int i = 0; i < 8; i++) {
            BlockPos pos = floorCells.get(random.nextInt(floorCells.size()));
            if (b.level.getBlockState(pos).isAir()) {
                place(pos, (random.nextBoolean() ? Blocks.COBBLESTONE_SLAB : Blocks.COBWEB).defaultBlockState());
            }
        }
        BlockPos barrel = floorCells.get(random.nextInt(floorCells.size()));
        if (b.level.getBlockState(barrel).isAir()) {
            b.level.setBlock(barrel, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
            RandomizableContainer.setBlockEntityLootTable(b.level, b.level.random, barrel,
                    ResourceKey.create(Registries.LOOT_TABLE, LivingAdventurers.id("chests/mine")));
        }
    }

    // ---- safe block access ----

    /** Block entities, bedrock and anything that looks built by a player are left alone. */
    private boolean isProtected(BlockPos pos) {
        BlockState state = b.level.getBlockState(pos);
        return b.level.getBlockEntity(pos) != null || (!state.isAir() && state.getDestroySpeed(b.level, pos) < 0)
                || state.is(BlockTags.PLANKS) || state.is(BlockTags.DOORS) || state.is(BlockTags.WOOL)
                || state.is(BlockTags.BEDS) || state.is(Blocks.OBSIDIAN);
    }

    private boolean isRock(BlockPos pos) {
        BlockState state = b.level.getBlockState(pos);
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.COBBLED_DEEPSLATE);
    }

    private void place(BlockPos pos, BlockState state) {
        if (!isProtected(pos)) b.level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private void carve(BlockPos pos) {
        if (isProtected(pos)) return;
        b.level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        open.add(pos.immutable());
    }

    /** Turns air, fluids, loose blocks and soil into rock so nothing floods or caves in. */
    private void seal(BlockPos pos) {
        if (isProtected(pos)) return;
        BlockState state = b.level.getBlockState(pos);
        boolean loose = state.isAir() || !state.getFluidState().isEmpty() || state.getBlock() instanceof FallingBlock
                || state.canBeReplaced();
        // Soil next to the shaft becomes stone too, but the surface layer stays.
        boolean soil = state.is(BlockTags.DIRT) && pos.getY() < b.origin.getY() - 1;
        if (!loose && !soil) return;
        Block rock = pos.getY() < 0 ? Blocks.DEEPSLATE : Blocks.STONE;
        b.level.setBlock(pos, rock.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
