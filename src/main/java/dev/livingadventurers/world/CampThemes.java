package dev.livingadventurers.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.Tags;

/** Camp buildings for non-temperate biomes. Coordinates are relative to the camp fire; the main building stands north-west. */
final class CampThemes {
    enum Theme {
        TEMPERATE, DESERT, SNOW, JUNGLE, MOUNTAIN;

        static Theme at(ServerLevel level, BlockPos pos) {
            Holder<Biome> biome = level.getBiome(pos);
            if (biome.is(BiomeTags.IS_JUNGLE)) return JUNGLE;
            if (biome.is(Tags.Biomes.IS_DESERT) || biome.is(BiomeTags.IS_BADLANDS)) return DESERT;
            if (biome.is(BiomeTags.IS_MOUNTAIN)) return MOUNTAIN;
            if (biome.is(Tags.Biomes.IS_SNOWY) || biome.value().coldEnoughToSnow(pos)) return SNOW;
            return TEMPERATE;
        }
    }

    /** Whether the main building of this variant is a box that can stand on a raised base. */
    static boolean liftable(Theme theme, int stage, int variant) {
        return switch (theme) {
            case TEMPERATE -> stage >= 2;
            case DESERT -> stage == 2 || stage >= 3 && variant % 2 == 0;
            case SNOW -> stage >= 2 && variant % 2 == 1;
            default -> false;
        };
    }

    static final BlockPos DEFAULT_CHEST = new BlockPos(-3, 0, -4);
    private static final int FLOOR = -7;

    private final CampBuilder b;
    private final RandomSource r;
    private final CampPalette p;

    private CampThemes(CampBuilder b, RandomSource r, CampPalette p) {
        this.b = b;
        this.r = r;
        this.p = p;
    }

    /** Returns where the camp chest goes. */
    static BlockPos build(Theme theme, int stage, int variant, CampBuilder b, RandomSource r, CampPalette p) {
        CampThemes t = new CampThemes(b, r, p);
        return switch (theme) {
            case DESERT -> t.desert(stage, variant);
            case SNOW -> t.snow(stage, variant);
            case JUNGLE -> t.jungle(stage, variant);
            case MOUNTAIN -> t.mountain(stage, variant);
            default -> DEFAULT_CHEST;
        };
    }

    // ---- shared pieces ----

    private BlockState stairs(Block block, Direction facing) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing);
    }

    private void door(int x, int z, Block door, Direction facing) {
        BlockState state = door.defaultBlockState().setValue(DoorBlock.FACING, facing);
        b.set(x, 0, z, state.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        b.set(x, 1, z, state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private void ladder(int x, int z, int y1, int y2, Direction facing) {
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing);
        for (int y = y1; y <= y2; y++) b.set(x, y, z, ladder);
    }

    private void lantern(int x, int y, int z, boolean hanging) {
        b.set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, hanging));
    }

    private BlockState log(Block log, Direction.Axis axis) {
        return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    /** Hollow walls from y 0 to h-1, floor at y -1, door in the south wall. */
    private void box(int x1, int z1, int x2, int z2, int h, Block wall, Block corner, Block floor, Block door) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                boolean edgeX = x == x1 || x == x2;
                boolean edgeZ = z == z1 || z == z2;
                b.set(x, -1, z, floor);
                for (int y = 0; y < h; y++) b.set(x, y, z, edgeX && edgeZ ? corner : edgeX || edgeZ ? wall : Blocks.AIR);
            }
        }
        door((x1 + x2) / 2, z2, door, Direction.NORTH);
        int mx = (x1 + x2) / 2;
        int mz = (z1 + z2) / 2;
        b.connect(x1, 1, mz, Blocks.GLASS_PANE);
        b.connect(x2, 1, mz, Blocks.GLASS_PANE);
        b.connect(mx, 1, z1, Blocks.GLASS_PANE);
    }

    private static boolean inDisk(int dx, int dz, double radius) {
        return dx * dx + dz * dz <= radius * radius + 0.5;
    }

    private static boolean onRing(int dx, int dz, double radius) {
        double d = Math.sqrt(dx * dx + dz * dz);
        return d <= radius + 0.3 && d > radius - 0.7;
    }

    /** Round wall with a door gap to the south; the top row uses the accent block. */
    private void round(int cx, int cz, int radius, int h, Block wall, Block accent, Block floor) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (inDisk(dx, dz, radius)) b.set(cx + dx, -1, cz + dz, floor);
                for (int y = 0; y < h; y++) {
                    if (onRing(dx, dz, radius)) b.set(cx + dx, y, cz + dz, y == h - 1 ? accent : wall);
                    else if (inDisk(dx, dz, radius - 1)) b.set(cx + dx, y, cz + dz, Blocks.AIR);
                }
            }
        }
        b.set(cx, 0, cz + radius, Blocks.AIR);
        b.set(cx, 1, cz + radius, Blocks.AIR);
    }

    private void cone(int cx, int cz, int radius, int y0, Block roof, Block cap) {
        for (int k = 0; k <= radius; k++) {
            for (int dx = -radius; dx <= radius; dx++)
                for (int dz = -radius; dz <= radius; dz++)
                    if (inDisk(dx, dz, radius - k)) b.set(cx + dx, y0 + k, cz + dz, k % 2 == 0 ? roof : cap);
        }
        b.connect(cx, y0 + radius + 1, cz, p.fence());
        b.set(cx, y0 + radius + 2, cz, Blocks.LANTERN);
    }

    private void dome(int cx, int cz, int radius, int y0, Block roof) {
        for (int k = 0; k <= radius; k++) {
            double outer = Math.sqrt(radius * radius - k * k);
            double inner = radius - 1 > k ? Math.sqrt((radius - 1) * (radius - 1) - k * k) : -1;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d <= outer + 0.3 && d > inner) b.set(cx + dx, y0 + k, cz + dz, roof);
                }
            }
        }
    }

    /** Gable roof, ridge north to south, over x1-1..x2+1. */
    private void gable(int x1, int x2, int z1, int z2, int base, Block stairs, Block fill, Block ridge) {
        int steps = (x2 - x1 + 3) / 2;
        for (int step = 0; step < steps; step++) {
            for (int z = z1 - 1; z <= z2 + 1; z++) {
                b.connect(x1 - 1 + step, base + step, z, stairs(stairs, Direction.EAST));
                b.connect(x2 + 1 - step, base + step, z, stairs(stairs, Direction.WEST));
            }
            for (int z : new int[]{z1, z2})
                for (int x = x1 + step; x <= x2 - step; x++) b.set(x, base + step, z, fill);
        }
        if (ridge != null) b.fill(x1 + steps - 1, base + steps, z1 - 1, x2 - steps + 1, base + steps, z2 + 1, ridge);
    }

    private void flatRoof(int x1, int z1, int x2, int z2, int y, Block roof, Block rim) {
        b.fill(x1, y, z1, x2, y, z2, roof);
        for (int x = x1; x <= x2; x++) {
            b.set(x, y + 1, z1, rim);
            b.set(x, y + 1, z2, rim);
        }
        for (int z = z1; z <= z2; z++) {
            b.set(x1, y + 1, z, rim);
            b.set(x2, y + 1, z, rim);
        }
    }

    private void interior(int x, int z, int level) {
        b.set(x, 0, z, Blocks.CRAFTING_TABLE);
        b.set(x + 2, 0, z, r.nextBoolean() ? Blocks.FURNACE : Blocks.SMOKER);
        b.set(x, 0, z + 2, Blocks.BARREL);
        b.bed(x + 3, 0, z + 2, Direction.NORTH, CampBuilder.randomBed(r));
        if (level > 1) b.set(x + 2, 0, z + 2, Blocks.BOOKSHELF);
    }

    // ---- desert ----

    private BlockPos desert(int stage, int variant) {
        Block sand = Blocks.SMOOTH_SANDSTONE;
        Block cut = Blocks.CUT_SANDSTONE;
        Block[] cloth = {Blocks.ORANGE_TERRACOTTA, Blocks.YELLOW_TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.WHITE_TERRACOTTA};
        switch (stage) {
            case 1 -> {
                if (variant % 2 == 0) {
                    for (int x : new int[]{-6, -2}) for (int z : new int[]{-6, -2}) b.connect(x, 0, z, p.fence());
                    for (int x : new int[]{-6, -2}) for (int z : new int[]{-6, -2}) b.connect(x, 1, z, p.fence());
                    for (int x = -6; x <= -2; x++)
                        for (int z = -6; z <= -2; z++) b.set(x, 2, z, cloth[(x + z + 12) % 2 == 0 ? 0 : 3]);
                    b.set(-5, 0, -5, Blocks.HAY_BLOCK);
                    b.set(-3, 0, -5, Blocks.BARREL);
                    b.bedroll(-5, 0, -4, true, Blocks.ORANGE_WOOL);
                } else {
                    box(-6, -6, -2, -2, 3, sand, cut, sand, p.door());
                    flatRoof(-6, -6, -2, -2, 3, cut, Blocks.SANDSTONE_SLAB);
                    b.set(-5, 0, -5, Blocks.CRAFTING_TABLE);
                    b.bedroll(-5, 0, -4, true, Blocks.ORANGE_WOOL);
                }
                b.set(-1, 0, 2, Blocks.CACTUS);
                b.set(1, 0, 3, Blocks.DEAD_BUSH);
            }
            case 2 -> {
                box(-6, -6, -1, -1, 4, sand, cut, Blocks.SMOOTH_SANDSTONE, p.door());
                for (int x = -6; x <= -1; x++) {
                    for (int z : new int[]{-6, -1}) b.set(x, 3, z, cloth[x % 2 == 0 ? 0 : 2]);
                }
                if (variant % 2 == 0) {
                    flatRoof(-6, -6, -1, -1, 4, cut, Blocks.SANDSTONE_WALL);
                    ladder(-5, -2, 0, 5, Direction.NORTH);
                    b.set(-5, 4, -2, Blocks.AIR);
                } else {
                    b.fill(-6, 4, -6, -1, 4, -1, Blocks.RED_SANDSTONE);
                    for (int i = 0; i < 4; i++) {
                        for (int z = -7; z <= 0; z++) {
                            b.connect(-7 + i, 4 + i, z, stairs(Blocks.RED_SANDSTONE_STAIRS, Direction.EAST));
                            b.connect(-i, 4 + i, z, stairs(Blocks.RED_SANDSTONE_STAIRS, Direction.WEST));
                        }
                    }
                }
                interior(-5, -5, 1);
                lantern(-3, 3, -3, true);
            }
            default -> {
                if (variant % 2 == 0) {
                    box(-6, -6, -1, -1, 8, sand, Blocks.CHISELED_SANDSTONE, Blocks.POLISHED_ANDESITE, p.door());
                    b.fill(-5, 4, -5, -2, 4, -2, Blocks.CUT_SANDSTONE);
                    b.set(-5, 4, -4, Blocks.AIR);
                    for (int x = -6; x <= -1; x += 2) {
                        b.set(x, 8, -6, cut);
                        b.set(x, 8, -1, cut);
                    }
                    for (int z = -6; z <= -1; z += 2) {
                        b.set(-6, 8, z, cut);
                        b.set(-1, 8, z, cut);
                    }
                    b.fill(-5, 8, -5, -2, 8, -2, Blocks.AIR);
                    b.fill(-5, 7, -5, -2, 7, -2, Blocks.CUT_SANDSTONE);
                    b.set(-5, 7, -4, Blocks.AIR);
                    ladder(-5, -4, 0, 8, Direction.EAST);
                    interior(-5, -5, 2);
                    b.set(-2, 5, -2, Blocks.ENCHANTING_TABLE);
                } else {
                    round(-4, -4, 4, 5, sand, Blocks.CHISELED_SANDSTONE, Blocks.POLISHED_ANDESITE);
                    dome(-4, -4, 4, 5, Blocks.CUT_SANDSTONE);
                    b.set(-4, 9, -4, Blocks.LANTERN);
                    lantern(-4, 8, -4, true);
                    b.set(-6, 0, -4, Blocks.ANVIL);
                    b.set(-4, 0, -6, Blocks.ENCHANTING_TABLE);
                    b.set(-3, 0, -6, Blocks.BREWING_STAND);
                    b.set(-4, 0, -2, Blocks.BARREL);
                    b.connect(-6, 1, -4, Blocks.GLASS_PANE);
                    b.connect(-2, 1, -4, Blocks.GLASS_PANE);
                }
            }
        }
        return DEFAULT_CHEST;
    }

    // ---- snow ----

    private BlockPos snow(int stage, int variant) {
        Block[] cloth = {Blocks.WHITE_WOOL, Blocks.RED_WOOL, Blocks.GRAY_WOOL, Blocks.BROWN_WOOL};
        Block main = cloth[1 + r.nextInt(3)];
        switch (stage) {
            case 1 -> {
                if (variant % 2 == 0) {
                    round(-4, -4, 2, 3, Blocks.WHITE_WOOL, main, p.planks());
                    cone(-4, -4, 2, 3, main, Blocks.WHITE_WOOL);
                    b.set(-4, 0, -5, Blocks.HAY_BLOCK);
                    b.bedroll(-5, 0, -4, false, Blocks.RED_WOOL);
                } else {
                    // A-frame of spruce with a snow ridge.
                    for (int z = -6; z <= -2; z++) {
                        b.connect(-6, 0, z, stairs(p.stairs(), Direction.EAST));
                        b.connect(-5, 1, z, stairs(p.stairs(), Direction.EAST));
                        b.connect(-3, 1, z, stairs(p.stairs(), Direction.WEST));
                        b.connect(-2, 0, z, stairs(p.stairs(), Direction.WEST));
                        b.set(-4, 2, z, Blocks.SNOW_BLOCK);
                    }
                    b.fill(-5, 0, -6, -3, 0, -6, p.planks());
                    b.set(-4, 0, -5, Blocks.HAY_BLOCK);
                    b.bedroll(-4, 0, -4, true, Blocks.WHITE_WOOL);
                }
            }
            case 2 -> {
                if (variant % 2 == 0) {
                    round(-4, -4, 3, 4, Blocks.WHITE_WOOL, main, p.planks());
                    cone(-4, -4, 3, 4, main, Blocks.WHITE_WOOL);
                    b.set(-6, 0, -4, Blocks.BARREL);
                    b.set(-4, 0, -6, Blocks.CRAFTING_TABLE);
                    b.set(-2, 0, -4, Blocks.FURNACE);
                    b.bed(-5, 0, -3, Direction.NORTH, CampBuilder.randomBed(r));
                } else {
                    box(-6, -6, -1, -1, 3, p.planks(), p.log(), p.planks(), p.door());
                    gable(-6, -1, -6, -1, 3, p.stairs(), p.planks(), Blocks.SNOW_BLOCK);
                    interior(-5, -5, 1);
                    lantern(-3, 2, -3, true);
                }
            }
            default -> {
                if (variant % 2 == 0) {
                    round(-4, -4, 4, 5, Blocks.WHITE_WOOL, main, p.planks());
                    cone(-4, -4, 4, 5, main, Blocks.WHITE_WOOL);
                    round(3, -4, 2, 3, Blocks.WHITE_WOOL, main, p.planks());
                    cone(3, -4, 2, 3, main, Blocks.WHITE_WOOL);
                    b.set(3, 0, -5, Blocks.BARREL);
                    b.set(-6, 0, -4, Blocks.ANVIL);
                    b.set(-4, 0, -6, Blocks.ENCHANTING_TABLE);
                    b.set(-2, 0, -6, Blocks.BREWING_STAND);
                    b.bed(-5, 0, -2, Direction.NORTH, CampBuilder.randomBed(r));
                    b.bedroll(2, 0, -4, true, Blocks.RED_WOOL);
                } else {
                    box(-6, -6, -1, -1, 7, Blocks.STONE_BRICKS, p.log(), Blocks.POLISHED_ANDESITE, p.door());
                    for (int x = -6; x <= -1; x++) {
                        for (int z = -6; z <= -1; z++) {
                            if (x != -6 && x != -1 && z != -6 && z != -1) continue;
                            boolean corner = (x == -6 || x == -1) && (z == -6 || z == -1);
                            for (int y = 3; y < 7; y++) b.set(x, y, z, corner ? p.log() : p.planks());
                        }
                    }
                    b.fill(-5, 3, -5, -2, 3, -2, p.planks());
                    b.set(-5, 3, -4, Blocks.AIR);
                    ladder(-5, -4, 0, 4, Direction.EAST);
                    gable(-6, -1, -6, -1, 7, p.stairs(), p.planks(), Blocks.SNOW_BLOCK);
                    interior(-5, -5, 2);
                    b.set(-2, 4, -5, Blocks.BREWING_STAND);
                    b.set(-2, 4, -2, Blocks.ENCHANTING_TABLE);
                    lantern(-3, 2, -3, true);
                }
            }
        }
        return DEFAULT_CHEST;
    }

    // ---- jungle treehouse ----

    private void trunk(int x, int z, int height, Block log) {
        for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) b.fill(x + dx, 0, z + dz, x + dx, height, z + dz, log);
    }

    private void canopy(int cx, int cy, int cz, int rx, int ry) {
        BlockState leaves = Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int dx = -rx; dx <= rx; dx++) {
            for (int dy = -ry; dy <= ry; dy++) {
                for (int dz = -rx; dz <= rx; dz++) {
                    double d = (double) dx * dx / (rx * rx) + (double) dy * dy / (ry * ry) + (double) dz * dz / (rx * rx);
                    if (d > 1.0D || (d < 0.3D && Math.abs(dx) + Math.abs(dz) < 2)) continue;
                    BlockPos pos = b.pos(cx + dx, cy + dy, cz + dz);
                    if (b.level.getBlockState(pos).isAir() || b.level.getBlockState(pos).canBeReplaced()) b.set(cx + dx, cy + dy, cz + dz, leaves);
                }
            }
        }
    }

    private void deck(int x1, int z1, int x2, int z2, int y, boolean railing) {
        b.fill(x1, y, z1, x2, y, z2, p.planks());
        if (!railing) return;
        for (int x = x1; x <= x2; x++) {
            b.connect(x, y + 1, z1, p.fence());
            b.connect(x, y + 1, z2, p.fence());
        }
        for (int z = z1; z <= z2; z++) {
            b.connect(x1, y + 1, z, p.fence());
            b.connect(x2, y + 1, z, p.fence());
        }
    }

    private void bridgePlatform(int px, int pz, int deckY) {
        b.fill(px, 0, pz, px, deckY - 1, pz, p.log());
        deck(px - 1, pz - 1, px + 1, pz + 1, deckY, true);
        b.set(px, deckY + 1, pz, Blocks.LANTERN);
        for (int x = 0; x < px - 1; x++) {
            b.set(x, deckY, pz, p.planks());
            b.connect(x, deckY + 1, pz - 1, p.fence());
            b.connect(x, deckY + 1, pz + 1, p.fence());
        }
        // Doorway through the hut wall.
        b.set(-1, deckY + 1, pz, Blocks.AIR);
        b.set(-1, deckY + 2, pz, Blocks.AIR);
    }

    private void hutWalls(int h, int fromY, int toY) {
        for (int x = -6; x <= -1; x++) {
            for (int z = -6; z <= -1; z++) {
                boolean edge = x == -6 || x == -1 || z == -6 || z == -1;
                boolean corner = (x == -6 || x == -1) && (z == -6 || z == -1);
                for (int y = fromY; y <= toY; y++) b.set(x, h + y, z, corner ? p.log() : edge ? p.planks() : Blocks.AIR);
            }
        }
    }

    private BlockPos jungle(int stage, int variant) {
        int h = 4 + stage + r.nextInt(4);
        trunk(-4, -4, h + (stage == 1 ? 2 : stage == 2 ? 5 : 9), p.log());
        deck(-6, -6, -1, -1, h - 1, stage == 1);
        b.set(-2, h - 1, -4, Blocks.AIR);
        if (stage == 1) {
            b.set(-2, h, -4, Blocks.AIR);
            ladder(-2, -4, 0, h, Direction.EAST);
            BlockState leaves = Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            b.set(-5, h, -2, Blocks.BARREL);
            b.bedroll(-5, h, -5, true, Blocks.GREEN_WOOL);
            if (variant % 2 == 0) {
                b.set(-2, h, -2, Blocks.CRAFTING_TABLE);
                canopy(-3, h + 3, -3, 3, 1);
            } else {
                for (int x : new int[]{-6, -1}) for (int z : new int[]{-6, -1}) b.fill(x, h, z, x, h + 2, z, p.fence());
                for (int x = -6; x <= -1; x++) for (int z = -6; z <= -1; z++) b.set(x, h + 3, z, leaves);
            }
            lantern(-1, h + 1, -6, false);
            return new BlockPos(-2, h, -5);
        }
        hutWalls(h, 0, 2);
        b.connect(-6, h + 1, -4, Blocks.GLASS_PANE);
        b.connect(-1, h + 1, -4, Blocks.GLASS_PANE);
        b.set(-3, h, -1, Blocks.AIR);
        b.set(-3, h + 1, -1, Blocks.AIR);
        b.fill(-4, h - 1, 0, -2, h - 1, 0, p.planks());
        for (int x = -4; x <= -2; x += 2) b.connect(x, h, 0, p.fence());
        interiorAt(h);
        if (stage == 2) {
            b.fill(-6, h + 3, -6, -1, h + 3, -1, p.slab());
            ladder(-2, -4, 0, h + 1, Direction.EAST);
            canopy(-3, h + 5, -3, 4, 2);
            if (variant % 2 == 1) bridgePlatform(4, -4, h - 1);
        } else {
            b.fill(-6, h + 3, -6, -1, h + 3, -1, p.planks());
            b.set(-2, h + 3, -4, Blocks.AIR);
            hutWalls(h, 4, 6);
            b.connect(-6, h + 5, -4, Blocks.GLASS_PANE);
            b.connect(-1, h + 5, -4, Blocks.GLASS_PANE);
            b.fill(-6, h + 7, -6, -1, h + 7, -1, p.slab());
            ladder(-2, -4, 0, h + 4, Direction.EAST);
            b.set(-2, h + 4, -2, Blocks.ENCHANTING_TABLE);
            b.set(-5, h + 4, -5, Blocks.BREWING_STAND);
            lantern(-3, h + 6, -3, true);
            canopy(-3, h + 9, -3, 5, 3);
            bridgePlatform(4, -4, h - 1);
        }
        return new BlockPos(-2, h, -2);
    }

    private void interiorAt(int h) {
        b.set(-5, h, -5, Blocks.CRAFTING_TABLE);
        b.set(-2, h, -3, Blocks.BARREL);
        b.set(-2, h, -5, r.nextBoolean() ? Blocks.FURNACE : Blocks.SMOKER);
        b.bed(-5, h, -2, Direction.NORTH, CampBuilder.randomBed(r));
        lantern(-3, h + 2, -4, true);
    }

    // ---- mountain cave ----

    private void carve(int x1, int z1, int x2, int z2, int y1, int y2) {
        b.fill(x1, y1, z1, x2, y2, z2, Blocks.AIR);
    }

    private void pillar(int x, int z) {
        for (int y = FLOOR + 1; y <= -3; y++) b.set(x, y, z, y == -3 ? Blocks.STRIPPED_SPRUCE_LOG : p.log());
    }

    private BlockPos mountain(int stage, int variant) {
        b.fill(-8, FLOOR, -8, -1, -2, -2, Blocks.STONE);
        Block floor = p.planks();
        BlockPos chest;
        switch (stage) {
            case 1 -> {
                if (variant % 3 == 0) {
                    carve(-6, -6, -2, -2, FLOOR + 1, -3);
                    b.fill(-6, FLOOR, -6, -2, FLOOR, -2, floor);
                    chest = new BlockPos(-6, FLOOR + 1, -6);
                } else if (variant % 3 == 1) {
                    carve(-8, -4, -2, -2, FLOOR + 1, -3);
                    b.fill(-8, FLOOR, -4, -2, FLOOR, -2, floor);
                    chest = new BlockPos(-8, FLOOR + 1, -4);
                } else {
                    for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                        if (!inDisk(dx, dz, 3)) continue;
                        for (int y = FLOOR + 1; y <= -3; y++) b.set(-4 + dx, y, -5 + dz, Blocks.AIR);
                        b.set(-4 + dx, FLOOR, -5 + dz, floor);
                    }
                    chest = new BlockPos(-4, FLOOR + 1, -7);
                }
                b.set(chest.getX() + 1, FLOOR + 1, chest.getZ(), Blocks.BARREL);
                b.bed(-4, FLOOR + 1, -4, Direction.WEST, CampBuilder.randomBed(r));
                lantern(-3, FLOOR + 1, -3, false);
            }
            case 2 -> {
                carve(-8, -8, -2, -2, FLOOR + 1, -3);
                b.fill(-8, FLOOR, -8, -2, FLOOR, -2, floor);
                if (variant % 2 == 0) {
                    pillar(-6, -6);
                    pillar(-4, -6);
                    pillar(-6, -4);
                    pillar(-4, -4);
                } else {
                    b.fill(-8, FLOOR + 1, -8, -6, FLOOR + 1, -6, Blocks.STONE_BRICKS);
                    b.set(-5, FLOOR + 1, -7, stairs(Blocks.STONE_BRICK_STAIRS, Direction.WEST));
                    b.set(-5, FLOOR + 1, -6, stairs(Blocks.STONE_BRICK_STAIRS, Direction.WEST));
                    for (int z = -8; z <= -6; z++) b.set(-8, FLOOR + 2, z, Blocks.BOOKSHELF);
                }
                b.set(-3, FLOOR + 1, -7, Blocks.CRAFTING_TABLE);
                b.set(-2, FLOOR + 1, -7, Blocks.FURNACE);
                b.set(-2, FLOOR + 1, -6, Blocks.BARREL);
                b.bed(-7, FLOOR + 1, -3, Direction.WEST, CampBuilder.randomBed(r));
                lantern(-4, -3, -5, true);
                lantern(-6, -3, -3, true);
                chest = new BlockPos(-7, FLOOR + 1, -7);
                if (variant % 2 == 1) chest = new BlockPos(-4, FLOOR + 1, -7);
            }
            default -> {
                carve(-8, -8, -1, -2, FLOOR + 1, -3);
                b.fill(-8, FLOOR, -8, -1, FLOOR, -2, Blocks.STONE_BRICKS);
                for (int x = -7; x <= -2; x += 3) {
                    for (int z = -8; z <= -2; z++) b.set(x, -3, z, log(p.log(), Direction.Axis.Z));
                }
                pillar(-5, -5);
                pillar(-5, -3);
                if (variant % 2 == 0) {
                    for (int x = -8; x <= -1; x++) b.set(x, FLOOR + 1, -8, Blocks.BOOKSHELF);
                    b.set(-4, FLOOR + 1, -6, Blocks.ENCHANTING_TABLE);
                    b.set(-6, FLOOR + 1, -4, Blocks.ANVIL);
                    b.set(-2, FLOOR + 1, -7, Blocks.BREWING_STAND);
                } else {
                    // Underground spring.
                    for (int x = -7; x <= -5; x++) for (int z = -7; z <= -5; z++) b.set(x, FLOOR, z, Blocks.WATER);
                    b.set(-3, FLOOR + 1, -7, Blocks.ENCHANTING_TABLE);
                    b.set(-2, FLOOR + 1, -4, Blocks.ANVIL);
                }
                b.set(-2, FLOOR + 1, -6, Blocks.FURNACE);
                b.set(-1, FLOOR + 1, -6, Blocks.BARREL);
                lantern(-3, FLOOR + 1, -4, false);
                lantern(-6, -3, -3, true);
                lantern(-3, -3, -6, true);
                chest = new BlockPos(-1, FLOOR + 1, -8);
            }
        }
        // Ladder shaft and the entrance arch.
        for (int y = FLOOR + 1; y <= -1; y++) {
            b.set(-4, y, 0, Blocks.STONE);
            b.set(-5, y, -1, Blocks.STONE);
            b.set(-3, y, -1, Blocks.STONE);
            b.set(-4, y, -1, Blocks.AIR);
        }
        ladder(-4, -1, FLOOR + 1, -1, Direction.NORTH);
        for (int x : new int[]{-5, -3}) b.fill(x, 0, -1, x, 1, -1, p.log());
        b.fill(-5, 2, -1, -3, 2, -1, p.log());
        lantern(-4, 1, -1, true);
        b.set(-4, 0, -1, Blocks.AIR);
        return chest;
    }
}
