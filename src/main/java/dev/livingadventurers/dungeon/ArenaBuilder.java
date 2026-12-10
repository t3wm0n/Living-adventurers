package dev.livingadventurers.dungeon;

import dev.livingadventurers.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.function.Supplier;

/** Builds the themed boss arena of a plot: keeper ruins, witch forest, hell, toxic crater. */
final class ArenaBuilder {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private final ServerLevel level;
    private final DungeonData.Plot plot;
    private final RandomSource random;
    private final int ox;
    private final int oz;
    private final int size;
    private final int base;
    private final int top;
    private final int ax;
    private final int az;
    private final BlockPos c;

    private ArenaBuilder(ServerLevel level, DungeonData.Plot plot, RandomSource random) {
        this.level = level;
        this.plot = plot;
        this.random = random;
        this.ox = plot.ox();
        this.oz = plot.oz();
        this.size = DungeonLayout.arenaSize(plot);
        this.base = DungeonLayout.arenaFloor(plot);
        this.top = base + DungeonLayout.arenaHeight(plot);
        this.c = DungeonLayout.arenaCenter(plot);
        this.ax = c.getX() - size / 2;
        this.az = oz + DungeonLayout.ARENA_Z;
    }

    static void build(ServerLevel level, DungeonData.Plot plot, RandomSource random) {
        ArenaBuilder b = new ArenaBuilder(level, plot, random);
        switch (plot.boss()) {
            case 1 -> b.hut();
            case 2 -> b.demon();
            case 3 -> b.slime();
            default -> b.keeper();
        }
    }

    // ---- helpers ----

    private void set(int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private void set(BlockPos pos, BlockState state) {
        set(pos.getX(), pos.getY(), pos.getZ(), state);
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
        for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) set(x, y, z, state);
    }

    private double dist(int x, int z) {
        return Math.hypot(x - c.getX(), z - c.getZ());
    }

    private boolean chance(float p) {
        return random.nextFloat() < p;
    }

    /** Solid shell, hollow interior and the doorway back into the maze. */
    private void shell(int lowY, Supplier<BlockState> wall) {
        for (int x = ax - 1; x <= ax + size; x++) {
            for (int z = az - 1; z <= az + size; z++) {
                for (int y = lowY; y <= top + 1; y++) set(x, y, z, wall.get());
            }
        }
        fill(ax, base + 1, az, ax + size - 1, top, az + size - 1, AIR);
        fill(ox + 17, base + 1, az - 1, ox + 19, base + 4, az - 1, AIR);
    }

    private void forEachFloor(java.util.function.BiConsumer<Integer, Integer> action) {
        for (int x = ax; x < ax + size; x++) for (int z = az; z < az + size; z++) action.accept(x, z);
    }

    private BlockState pick(Object... weighted) {
        float total = 0;
        for (int i = 1; i < weighted.length; i += 2) total += (Float) weighted[i];
        float roll = random.nextFloat() * total;
        for (int i = 0; i < weighted.length; i += 2) {
            roll -= (Float) weighted[i + 1];
            if (roll <= 0) return ((Block) weighted[i]).defaultBlockState();
        }
        return ((Block) weighted[0]).defaultBlockState();
    }

    private void hanging(int x, int z, int length, Block lantern) {
        for (int i = 0; i < length; i++) set(x, top - i, z, Blocks.CHAIN.defaultBlockState());
        set(x, top - length, z, lantern.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    // ---- keeper: ruined sanctum with a crumbling floor ----

    private void keeper() {
        int low = base - 6;
        shell(low, () -> pick(Blocks.DEEPSLATE_BRICKS, 0.55F, Blocks.POLISHED_DEEPSLATE, 0.2F, Blocks.CRACKED_DEEPSLATE_BRICKS, 0.15F, Blocks.CHISELED_DEEPSLATE, 0.1F));
        BlockState polished = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        fill(ax, base - 5, az, ax + size - 1, base - 1, az + size - 1, polished);
        forEachFloor((x, z) -> {
            double r = dist(x, z);
            if (r <= ArenaFx.PIT_R) {
                for (int y = base - 4; y <= base - 1; y++) set(x, y, z, AIR);
                set(x, base - 5, z, chance(0.4F) ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.BASALT.defaultBlockState());
                float roll = random.nextFloat();
                set(x, base, z, ((x + z) % 2 == 0 ? Blocks.DEEPSLATE_BRICKS : Blocks.DEEPSLATE_TILES).defaultBlockState());
                if (roll < 0.1F) set(x, base, z, Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState());
            } else {
                set(x, base, z, ((x + z) % 2 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState());
            }
        });
        Direction[] dirs = {Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH};
        for (Direction d : dirs) {
            Direction side = d.getClockWise();
            for (int i = 0; i < 5; i++) {
                int r = 9 + i;
                int y = base - 4 + i;
                for (int w = -1; w <= 1; w++) {
                    int x = c.getX() + d.getStepX() * r + side.getStepX() * w;
                    int z = c.getZ() + d.getStepZ() * r + side.getStepZ() * w;
                    for (int fy = base - 4; fy < y; fy++) set(x, fy, z, polished);
                    set(x, y, z, Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d));
                }
            }
        }
        for (BlockPos pillar : DungeonLayout.pillars(plot)) {
            int px = pillar.getX();
            int pz = pillar.getZ();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    set(px + dx, base, pz + dz, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                    if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) for (int y = base - 4; y < base; y++) set(px + dx, y, pz + dz, polished);
                }
            }
            for (int y = base - 4; y < pillar.getY(); y++) set(px, y, pz, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
            set(pillar, Blocks.CHISELED_DEEPSLATE.defaultBlockState());
        }
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4.0;
            set(c.offset((int) Math.round(Math.cos(angle) * 5), 0, (int) Math.round(Math.sin(angle) * 5)), ModRegistry.TRAP_TILE.get().defaultBlockState());
        }
        for (int sx : new int[] {-1, 1}) {
            for (int sz : new int[] {-1, 1}) {
                int x = c.getX() + sx * 16;
                int z = c.getZ() + sz * 16;
                for (int y = base + 1; y <= base + 6; y++) set(x, y, z, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                set(x, base + 7, z, Blocks.SOUL_LANTERN.defaultBlockState());
                hanging(c.getX() + sx * 8, c.getZ() + sz * 8, 3, Blocks.SOUL_LANTERN);
            }
        }
        for (Direction d : dirs) {
            for (int y = base + 1; y <= base + 3; y++) set(c.getX() + d.getStepX() * 16, y, c.getZ() + d.getStepZ() * 16, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
            set(c.getX() + d.getStepX() * 16, base + 4, c.getZ() + d.getStepZ() * 16, Blocks.SOUL_CAMPFIRE.defaultBlockState());
        }
    }

    // ---- hut: the witch forest ----

    private void hut() {
        shell(DungeonLayout.FLOOR, () -> pick(Blocks.DARK_OAK_LOG, 0.35F, Blocks.MOSS_BLOCK, 0.2F, Blocks.SPRUCE_LOG, 0.2F, Blocks.MUD_BRICKS, 0.1F, Blocks.MOSSY_COBBLESTONE, 0.15F));
        forEachFloor((x, z) -> {
            set(x, base, z, pick(Blocks.PODZOL, 0.35F, Blocks.COARSE_DIRT, 0.15F, Blocks.MOSS_BLOCK, 0.2F, Blocks.GRASS_BLOCK, 0.2F, Blocks.MUD, 0.1F));
            if (dist(x, z) > 5.0 && chance(0.12F)) {
                BlockState floor = level.getBlockState(new BlockPos(x, base, z));
                if (!floor.is(Blocks.MUD)) set(x, base + 1, z, pick(Blocks.FERN, 0.5F, Blocks.BROWN_MUSHROOM, 0.25F, Blocks.RED_MUSHROOM, 0.15F, Blocks.COBWEB, 0.1F));
            }
        });
        BlockState leaves = Blocks.DARK_OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int x = ax; x < ax + size; x++) {
            for (int z = az; z < az + size; z++) {
                if (chance(0.7F)) set(x, top, z, leaves);
                if (chance(0.3F)) set(x, top - 1, z, leaves);
                if (chance(0.04F)) set(x, top - 1, z, Blocks.SHROOMLIGHT.defaultBlockState());
                if (chance(0.05F) && level.getBlockState(new BlockPos(x, top - 1, z)).isAir()) set(x, top - 1, z, Blocks.HANGING_ROOTS.defaultBlockState());
            }
        }
        List<BlockPos> sites = ArenaFx.treeSites(plot);
        List<Integer> order = ArenaFx.wakeOrder(plot, sites.size());
        int awake = ArenaFx.awakeTrees(1, sites.size());
        for (int i = 0; i < sites.size(); i++) {
            BlockPos o = sites.get(i);
            for (int dy = 0; dy < 7; dy++) fill(o.getX(), o.getY() + dy, o.getZ(), o.getX() + 1, o.getY() + dy, o.getZ() + 1, Blocks.DARK_OAK_LOG.defaultBlockState());
            BlockPos crown = o.offset(0, 8, 0);
            for (int dx = -3; dx <= 4; dx++) {
                for (int dy = -2; dy <= 3; dy++) {
                    for (int dz = -3; dz <= 4; dz++) {
                        double cx = dx - 0.5;
                        double cz = dz - 0.5;
                        if (cx * cx + cz * cz + dy * dy * 1.6 > 11.0 || !level.getBlockState(crown.offset(dx, dy, dz)).isAir()) continue;
                        set(crown.offset(dx, dy, dz), leaves);
                    }
                }
            }
            for (int k = 0; k < 6; k++) {
                int rx = o.getX() + random.nextInt(6) - 2;
                int rz = o.getZ() + random.nextInt(6) - 2;
                if (rx >= o.getX() && rx <= o.getX() + 1 && rz >= o.getZ() && rz <= o.getZ() + 1) continue;
                set(rx, o.getY(), rz, chance(0.5F) ? Blocks.MANGROVE_ROOTS.defaultBlockState() : Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState());
            }
            if (order.indexOf(i) < awake) {
                for (BlockPos eye : ArenaFx.eyes(plot, o)) set(eye, Blocks.SHROOMLIGHT.defaultBlockState());
            }
        }
        for (int k = 0; k < 12; k++) {
            double a = k * Math.PI / 6.0 + random.nextDouble() * 0.3;
            int x = (int) Math.round(c.getX() + Math.cos(a) * (size / 2 - 1.5));
            int z = (int) Math.round(c.getZ() + Math.sin(a) * (size / 2 - 1.5));
            if (Math.abs(x - c.getX()) <= 3 && z < c.getZ()) continue;
            for (int y = base + 1; y < top; y++) set(x, y, z, Blocks.SPRUCE_LOG.defaultBlockState());
        }
        for (int[] p : new int[][] {{-5, 5}, {5, 5}, {-5, -5}, {5, -5}}) {
            set(c.offset(p[0], 1, p[1]), Blocks.JACK_O_LANTERN.defaultBlockState());
        }
        set(c.offset(-7, 1, 2), Blocks.CAULDRON.defaultBlockState());
        set(c.offset(7, 1, -2), Blocks.CAULDRON.defaultBlockState());
    }

    // ---- demon: hell with a lava moat ----

    private void demon() {
        shell(DungeonLayout.FLOOR, () -> pick(Blocks.NETHER_BRICKS, 0.3F, Blocks.BLACKSTONE, 0.25F, Blocks.CRACKED_NETHER_BRICKS, 0.15F,
                Blocks.POLISHED_BLACKSTONE_BRICKS, 0.15F, Blocks.BONE_BLOCK, 0.08F, Blocks.CRYING_OBSIDIAN, 0.07F));
        for (int x = ax; x < ax + size; x++) {
            for (int z = az; z < az + size; z++) {
                if (chance(0.06F)) set(x, top, z, Blocks.GLOWSTONE.defaultBlockState());
                else if (chance(0.03F)) set(x, top, z, Blocks.SHROOMLIGHT.defaultBlockState());
            }
        }
        forEachFloor((x, z) -> {
            double r = dist(x, z);
            int dx = Math.abs(x - c.getX());
            int dz = Math.abs(z - c.getZ());
            if (r < ArenaFx.DAIS_R) {
                BlockState floor = ((x + z) % 2 == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.BLACKSTONE).defaultBlockState();
                if (r >= 8.0 && r < 9.0 || dx == 0 || dz == 0 || r < 1.5) floor = Blocks.BONE_BLOCK.defaultBlockState();
                set(x, base, z, floor);
            } else if (r < ArenaFx.MOAT_OUT) {
                boolean bridge = dx <= 1 || dz <= 1;
                set(x, base, z, bridge ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : Blocks.LAVA.defaultBlockState());
                if (!bridge) set(x, base - 1, z, Blocks.OBSIDIAN.defaultBlockState());
            } else {
                BlockState floor = pick(Blocks.NETHERRACK, 0.4F, Blocks.BLACKSTONE, 0.25F, Blocks.SOUL_SOIL, 0.2F, Blocks.MAGMA_BLOCK, 0.05F, Blocks.NETHER_BRICKS, 0.1F);
                set(x, base, z, floor);
                if (floor.is(Blocks.SOUL_SOIL) && chance(0.1F) && r < size / 2 - 1) set(x, base + 1, z, Blocks.SOUL_FIRE.defaultBlockState());
                else if (floor.is(Blocks.NETHERRACK) && chance(0.03F)) set(x, base + 1, z, chance(0.5F) ? Blocks.SKELETON_SKULL.defaultBlockState() : Blocks.WITHER_SKELETON_SKULL.defaultBlockState());
                else if (floor.is(Blocks.BLACKSTONE) && chance(0.04F)) set(x, base + 1, z, Blocks.BONE_BLOCK.defaultBlockState());
            }
        });
        for (BlockPos coffin : ArenaFx.coffins(plot)) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    for (int dy = 0; dy <= 2; dy++) set(coffin.offset(dx, dy, dz), AIR);
                    set(coffin.offset(dx, -1, dz), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                }
            }
            for (int dx = -1; dx <= 1; dx++) {
                set(coffin.offset(dx, 0, 0), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                set(coffin.offset(dx, 1, 0), Blocks.DARK_OAK_SLAB.defaultBlockState());
            }
            set(coffin.offset(-1, 2, 0), Blocks.SKELETON_SKULL.defaultBlockState());
            set(coffin.offset(1, 2, 0), Blocks.WITHER_ROSE.defaultBlockState());
            set(coffin.offset(0, 0, 2), Blocks.SOUL_LANTERN.defaultBlockState());
        }
        for (BlockPos p : ArenaFx.bonePillars(plot)) {
            for (int dy = 0; dy < 4; dy++) set(p.above(dy), Blocks.BONE_BLOCK.defaultBlockState());
            set(p.above(4), Blocks.SKELETON_SKULL.defaultBlockState());
        }
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0 + Math.PI / 8.0;
            int x = (int) Math.round(c.getX() + Math.cos(a) * (size / 2 - 1));
            int z = (int) Math.round(c.getZ() + Math.sin(a) * (size / 2 - 1));
            for (int y = base + 1; y <= top - 2; y++) set(x, y, z, (y % 3 == 0 ? Blocks.BONE_BLOCK : Blocks.NETHER_BRICKS).defaultBlockState());
            set(x, base + 2, z, Blocks.BONE_BLOCK.defaultBlockState());
            hanging(c.getX() + (i % 2 == 0 ? 4 : -4), c.getZ() + (i < 4 ? 4 : -4), 3, Blocks.SOUL_LANTERN);
        }
    }

    // ---- slime: toxic crater ----

    private int terrace(int x, int z) {
        if (Math.abs(x - c.getX()) <= 1 && z < c.getZ()) return 0;
        double r = dist(x, z);
        return r < 10.0 ? 0 : r < 13.0 ? 1 : 2;
    }

    private void slime() {
        shell(DungeonLayout.FLOOR, () -> pick(Blocks.DEEPSLATE, 0.25F, Blocks.TUFF, 0.2F, Blocks.MOSS_BLOCK, 0.15F, Blocks.SCULK, 0.1F,
                Blocks.CRYING_OBSIDIAN, 0.05F, Blocks.AMETHYST_BLOCK, 0.08F, Blocks.CALCITE, 0.07F, Blocks.DEEPSLATE_BRICKS, 0.1F));
        for (int x = ax; x < ax + size; x++) {
            for (int z = az; z < az + size; z++) {
                float roll = random.nextFloat();
                if (roll < 0.05F) set(x, top, z, Blocks.VERDANT_FROGLIGHT.defaultBlockState());
                else if (roll < 0.08F) set(x, top, z, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
            }
        }
        forEachFloor((x, z) -> {
            int h = terrace(x, z);
            double r = dist(x, z);
            for (int y = base + 1; y < base + h; y++) set(x, y, z, Blocks.TUFF_BRICKS.defaultBlockState());
            BlockState floor = h == 0 ? pick(Blocks.DEEPSLATE_TILES, 0.45F, Blocks.TUFF_BRICKS, 0.3F, Blocks.MOSS_BLOCK, 0.15F, Blocks.SCULK, 0.1F)
                    : h == 1 ? pick(Blocks.TUFF_BRICKS, 0.6F, Blocks.MOSS_BLOCK, 0.25F, Blocks.CRACKED_DEEPSLATE_BRICKS, 0.15F)
                    : pick(Blocks.DEEPSLATE_BRICKS, 0.55F, Blocks.CRACKED_DEEPSLATE_BRICKS, 0.2F, Blocks.MOSS_BLOCK, 0.15F, Blocks.BUDDING_AMETHYST, 0.1F);
            set(x, base + h, z, floor);
            if (h == 2 && chance(0.1F)) set(x, base + 3, z, Blocks.AMETHYST_CLUSTER.defaultBlockState());
            else if (h == 0 && r > 3.0 && chance(0.04F)) set(x, base + 1, z, Blocks.MOSS_CARPET.defaultBlockState());
            else if (h == 1 && chance(0.05F)) set(x, base + 2, z, Blocks.SMALL_AMETHYST_BUD.defaultBlockState());
        });
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4.0 + i * Math.PI / 2.0;
            set((int) Math.round(c.getX() + Math.cos(a) * 9.0), base, (int) Math.round(c.getZ() + Math.sin(a) * 9.0), Blocks.SLIME_BLOCK.defaultBlockState());
            set((int) Math.round(c.getX() + Math.cos(a) * 8.0), base, (int) Math.round(c.getZ() + Math.sin(a) * 8.0), Blocks.SLIME_BLOCK.defaultBlockState());
        }
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3.0 + 0.4;
            int x = (int) Math.round(c.getX() + Math.cos(a) * 12.0);
            int z = (int) Math.round(c.getZ() + Math.sin(a) * 12.0);
            int h = terrace(x, z);
            for (int y = base + h + 1; y <= base + h + 4; y++) set(x, y, z, Blocks.AMETHYST_BLOCK.defaultBlockState());
            set(x, base + h + 5, z, Blocks.AMETHYST_CLUSTER.defaultBlockState());
        }
    }
}
