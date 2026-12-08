package dev.livingadventurers.dungeon;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/** Builds a fresh labyrinth and its arena in a plot, replacing whatever was there. */
final class DungeonGenerator {
    private static final int N = DungeonLayout.N;
    private static final int P = DungeonLayout.PITCH;
    private static final int FLOOR = DungeonLayout.FLOOR;
    private static final int HEIGHT = 4;
    private static final int MAX_Y = 125;
    private static final int[] DX = {0, 1, 0, -1};
    private static final int[] DZ = {-1, 0, 1, 0};
    private static final Direction[] DIRS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private final ServerLevel level;
    private final Player owner;
    private final DungeonData.Plot plot;
    private final RandomSource random;
    private final int ox;
    private final int oz;
    private final int L;
    private final int tier;
    private final int[][][] doors;
    private final int[][][] depth;
    private final boolean[][][] blocked;
    private final int[][] ramp;

    private DungeonGenerator(ServerLevel level, DungeonData.Plot plot, Player owner) {
        this.level = level;
        this.owner = owner;
        this.plot = plot;
        this.random = RandomSource.create(plot.seed);
        this.ox = plot.ox();
        this.oz = plot.oz();
        this.L = plot.levels();
        this.tier = DungeonRank.index(plot.rank);
        this.doors = new int[L][N][N];
        this.depth = new int[L][N][N];
        this.blocked = new boolean[L][N][N];
        this.ramp = new int[L - 1][4];
    }

    static void generate(ServerLevel level, DungeonData.Plot plot, @javax.annotation.Nullable Player owner) {
        plot.seed = level.random.nextLong();
        plot.cleared = false;
        new DungeonGenerator(level, plot, owner).build();
    }

    private void build() {
        clear();
        plan();
        walls();
        ramps();
        arena();
        loot();
        traps();
        mobs();
        BlockPos portal = DungeonLayout.portal(plot).below();
        set(portal.below(), Blocks.OBSIDIAN.defaultBlockState());
        set(portal, ModRegistry.DUNGEON_PORTAL.get().defaultBlockState().setValue(DungeonBlocks.Portal.RANK, tier));
        BlockState frame = ModRegistry.PORTAL_FRAME.get().defaultBlockState()
                .setValue(DungeonBlocks.PortalFrame.STONE, DungeonBlocks.FrameStone.values()[Math.min(3, 1 + tier / 2)]);
        set(portal.west(), frame);
        set(portal.north(), frame);
        spawnBoss();
    }

    // ---- helpers ----

    private void set(BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private void set(int x, int y, int z, BlockState state) {
        set(new BlockPos(x, y, z), state);
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
        for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) set(x, y, z, state);
    }

    private BlockState arenaBrick() {
        float r = random.nextFloat();
        return (r < 0.12F ? Blocks.MOSSY_STONE_BRICKS : r < 0.24F ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
    }

    /** Wall block of the maze, by dungeon rank: mine, stone, obsidian/nether, blackstone, end. */
    private BlockState brick() {
        float r = random.nextFloat();
        Block block = switch (tier) {
            case 0 -> r < 0.40F ? Blocks.OAK_PLANKS : r < 0.65F ? Blocks.SPRUCE_PLANKS : r < 0.85F ? Blocks.DARK_OAK_PLANKS : Blocks.STRIPPED_OAK_LOG;
            case 2 -> r < 0.40F ? Blocks.OBSIDIAN : r < 0.55F ? Blocks.CRYING_OBSIDIAN : r < 0.75F ? Blocks.WARPED_STEM
                    : r < 0.90F ? Blocks.WARPED_HYPHAE : Blocks.STRIPPED_WARPED_STEM;
            case 3 -> r < 0.20F ? Blocks.BLACKSTONE : r < 0.55F ? Blocks.POLISHED_BLACKSTONE_BRICKS : r < 0.70F ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS
                    : r < 0.85F ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.GILDED_BLACKSTONE;
            case 4 -> r < 0.35F ? Blocks.END_STONE_BRICKS : r < 0.50F ? Blocks.END_STONE : r < 0.80F ? Blocks.PURPUR_BLOCK : Blocks.PURPUR_PILLAR;
            default -> r < 0.12F ? Blocks.MOSSY_STONE_BRICKS : r < 0.24F ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS;
        };
        return block.defaultBlockState();
    }

    private BlockState rampStairs() {
        return (switch (tier) {
            case 0 -> Blocks.SPRUCE_STAIRS;
            case 2 -> Blocks.WARPED_STAIRS;
            case 3 -> Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS;
            case 4 -> Blocks.PURPUR_STAIRS;
            default -> Blocks.STONE_BRICK_STAIRS;
        }).defaultBlockState();
    }

    private void clear() {
        AABB box = new AABB(ox - 2, FLOOR - 4, oz - 2, ox + DungeonLayout.WIDTH + 2, MAX_Y + 1, oz + DungeonLayout.DEPTH + 2);
        for (Entity entity : level.getEntitiesOfClass(Entity.class, box,
                e -> !(e instanceof Player) && !(e instanceof net.minecraft.world.entity.item.ItemEntity))) entity.discard();
        int x0 = ox - 1, x1 = ox + DungeonLayout.WIDTH, z0 = oz - 1, z1 = oz + DungeonLayout.DEPTH;
        // Block entities go first, otherwise breaking chests drops their contents on the floor.
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                for (BlockPos pos : new ArrayList<>(level.getChunk(cx, cz).getBlockEntitiesPos())) {
                    if (pos.getX() >= x0 && pos.getX() <= x1 && pos.getZ() >= z0 && pos.getZ() <= z1 && pos.getY() >= FLOOR - 1) level.removeBlockEntity(pos);
                }
            }
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = FLOOR - 1; y <= MAX_Y; y++) {
                    cursor.set(x, y, z);
                    if (!level.getBlockState(cursor).isAir()) set(cursor.immutable(), air);
                }
            }
        }
    }

    // ---- maze ----

    private int[] start(int level) {
        return level == 0 ? new int[] {0, 0} : new int[] {ramp[level - 1][2], ramp[level - 1][3]};
    }

    private boolean bad(int x, int z) {
        return x == 4 && z == N - 1 || x == 0 && z == 0;
    }

    /** Picks the ramps and grows one maze per level; retries until every open cell is reachable. */
    private void plan() {
        for (int attempt = 0; attempt < 200; attempt++) {
            for (int l = 0; l < L; l++) {
                for (int x = 0; x < N; x++) {
                    java.util.Arrays.fill(doors[l][x], 0);
                    java.util.Arrays.fill(depth[l][x], 0);
                    java.util.Arrays.fill(blocked[l][x], false);
                }
            }
            boolean ok = true;
            for (int k = 0; k < L - 1 && ok; k++) {
                int ax = random.nextInt(N - 1);
                int az = random.nextInt(N);
                if (bad(ax, az) || bad(ax + 1, az)) ok = false;
                if (k > 0) {
                    int[] prev = ramp[k - 1];
                    for (int x = ax; x <= ax + 1; x++) {
                        for (int px = prev[0]; px <= prev[0] + 1; px++) if (x == px && az == prev[1]) ok = false;
                    }
                }
                ramp[k] = new int[] {ax, az, ax + 1, az};
            }
            if (!ok) continue;
            for (int k = 0; k < L - 1; k++) {
                blocked[k][ramp[k][2]][ramp[k][3]] = true;
                blocked[k + 1][ramp[k][0]][ramp[k][1]] = true;
            }
            for (int l = 0; l < L && ok; l++) {
                int open = 0;
                for (int x = 0; x < N; x++) for (int z = 0; z < N; z++) if (!blocked[l][x][z]) open++;
                int[] s = start(l);
                ok = !blocked[l][s[0]][s[1]] && carve(l, s[0], s[1]) == open;
            }
            if (ok) return;
        }
    }

    private int carve(int level, int sx, int sz) {
        boolean[][] seen = new boolean[N][N];
        for (int x = 0; x < N; x++) for (int z = 0; z < N; z++) seen[x][z] = blocked[level][x][z];
        List<int[]> stack = new ArrayList<>();
        stack.add(new int[] {sx, sz});
        seen[sx][sz] = true;
        int count = 1;
        while (!stack.isEmpty()) {
            int[] cell = stack.get(stack.size() - 1);
            List<Integer> options = new ArrayList<>();
            for (int d = 0; d < 4; d++) {
                int nx = cell[0] + DX[d];
                int nz = cell[1] + DZ[d];
                if (nx >= 0 && nz >= 0 && nx < N && nz < N && !seen[nx][nz]) options.add(d);
            }
            if (options.isEmpty()) {
                stack.remove(stack.size() - 1);
                continue;
            }
            int d = options.get(random.nextInt(options.size()));
            int nx = cell[0] + DX[d];
            int nz = cell[1] + DZ[d];
            doors[level][cell[0]][cell[1]] |= 1 << d;
            doors[level][nx][nz] |= 1 << ((d + 2) % 4);
            depth[level][nx][nz] = depth[level][cell[0]][cell[1]] + 1;
            seen[nx][nz] = true;
            count++;
            stack.add(new int[] {nx, nz});
        }
        return count;
    }

    private void walls() {
        int top = DungeonLayout.levelY(L - 1) + HEIGHT + 1;
        for (int x = 0; x < DungeonLayout.MAZE; x++) {
            for (int z = 0; z < DungeonLayout.MAZE; z++) {
                for (int y = FLOOR; y <= top; y++) set(ox + x, y, oz + z, brick());
            }
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int l = 0; l < L; l++) {
            int y0 = DungeonLayout.levelY(l);
            for (int cx = 0; cx < N; cx++) {
                for (int cz = 0; cz < N; cz++) {
                    if (blocked[l][cx][cz]) continue;
                    int x0 = ox + cx * P + 1;
                    int z0 = oz + cz * P + 1;
                    fill(x0, y0 + 1, z0, x0 + 2, y0 + HEIGHT, z0 + 2, air);
                    for (int d = 0; d < 4; d++) {
                        if ((doors[l][cx][cz] & (1 << d)) == 0) continue;
                        switch (d) {
                            case 0 -> fill(x0, y0 + 1, z0 - 1, x0 + 2, y0 + HEIGHT, z0 - 1, air);
                            case 1 -> fill(x0 + 3, y0 + 1, z0, x0 + 3, y0 + HEIGHT, z0 + 2, air);
                            case 2 -> fill(x0, y0 + 1, z0 + 3, x0 + 2, y0 + HEIGHT, z0 + 3, air);
                            default -> fill(x0 - 1, y0 + 1, z0, x0 - 1, y0 + HEIGHT, z0 + 2, air);
                        }
                    }
                    if (random.nextFloat() < 0.15F) set(x0, y0 + HEIGHT, z0, Blocks.COBWEB.defaultBlockState());
                }
            }
        }
        int top0 = DungeonLayout.arenaFloor(plot);
        fill(ox + 17, top0 + 1, oz + DungeonLayout.MAZE - 1, ox + 19, top0 + HEIGHT, oz + DungeonLayout.MAZE - 1, air);
    }

    /** Each ramp climbs five blocks east over two cells; the hole above it leaves room for the head. */
    private void ramps() {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState stairs = rampStairs().setValue(StairBlock.FACING, Direction.EAST);
        for (int k = 0; k < L - 1; k++) {
            int y0 = DungeonLayout.levelY(k);
            int x0 = ox + ramp[k][0] * P + 1;
            int z0 = oz + ramp[k][1] * P + 1;
            fill(x0 + 3, y0 + 1, z0, x0 + 3, y0 + HEIGHT, z0 + 2, air);
            fill(x0 + 2, y0 + 5, z0, x0 + 4, y0 + 5, z0 + 2, air);
            fill(x0 + 3, y0 + 6, z0, x0 + 3, y0 + 6, z0 + 2, air);
            for (int i = 0; i < 5; i++) {
                for (int z = z0; z <= z0 + 2; z++) {
                    for (int y = y0 + 1; y < y0 + 1 + i; y++) set(x0 + 1 + i, y, z, brick());
                    set(x0 + 1 + i, y0 + 1 + i, z, stairs);
                }
            }
        }
    }

    // ---- arena ----

    private void arena() {
        int ax = ox + DungeonLayout.ARENA_X;
        int az = oz + DungeonLayout.ARENA_Z;
        int size = DungeonLayout.ARENA_SIZE;
        int base = DungeonLayout.arenaFloor(plot);
        int top = base + DungeonLayout.ARENA_HEIGHT;
        for (int x = ax - 1; x <= ax + size; x++) {
            for (int z = az - 1; z <= az + size; z++) {
                for (int y = FLOOR; y <= top + 1; y++) set(x, y, z, arenaBrick());
            }
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        fill(ax, base + 1, az, ax + size - 1, top, az + size - 1, air);
        for (int x = ax; x < ax + size; x++) {
            for (int z = az; z < az + size; z++) {
                set(x, base, z, ((x + z) % 2 == 0 ? Blocks.DEEPSLATE_BRICKS : Blocks.DEEPSLATE_TILES).defaultBlockState());
            }
        }
        // doorway back into the maze
        fill(ox + 17, base + 1, az - 1, ox + 19, base + HEIGHT, az - 1, air);
        BlockPos c = DungeonLayout.arenaCenter(plot);
        for (int dx : new int[] {-6, 6}) {
            for (int dz : new int[] {-6, 6}) {
                for (int y = 1; y <= 8; y++) set(c.offset(dx, y, dz), (y == 8 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState());
            }
        }
        for (BlockPos top1 : DungeonLayout.pillars(plot)) {
            for (int y = c.getY() + 1; y < top1.getY(); y++) set(top1.getX(), y, top1.getZ(), Blocks.DEEPSLATE_BRICKS.defaultBlockState());
            set(top1, Blocks.CHISELED_DEEPSLATE.defaultBlockState());
        }
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4.0;
            set(c.offset((int) Math.round(Math.cos(angle) * 5), 0, (int) Math.round(Math.sin(angle) * 5)),
                    ModRegistry.TRAP_TILE.get().defaultBlockState());
        }
    }

    private static void scale(Mob mob, double health, double damage) {
        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.setBaseValue(hp.getBaseValue() * health);
            mob.setHealth(mob.getMaxHealth());
        }
        AttributeInstance dmg = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) dmg.setBaseValue(dmg.getBaseValue() * damage);
    }

    private void spawnBoss() {
        BlockPos c = DungeonLayout.arenaCenter(plot);
        Mob boss = (plot.boss() == 3 ? ModRegistry.ABYSSAL_CORE_SLIME.get() : plot.boss() == 2 ? ModRegistry.BONE_DEMON.get() : plot.boss() == 1 ? ModRegistry.BABA_YAGA_HUT.get() : ModRegistry.KEEPER.get()).create(level);
        if (boss == null) return;
        scale(boss, 1.0 + 0.35 * tier, 1.0 + 0.12 * tier);
        boss.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, 0.0F, 0.0F);
        DungeonManager.stamp(boss, plot);
        level.addFreshEntity(boss);
    }

    // ---- contents ----

    private boolean reserved(int level, int cx, int cz) {
        if (level == 0 && cx == 0 && cz == 0 || level == L - 1 && cx == 4 && cz == N - 1) return true;
        for (int[] r : ramp) {
            if (cx == r[0] && cz == r[1] || cx == r[2] && cz == r[3]) return true;
        }
        return false;
    }

    private void loot() {
        List<int[]> ends = new ArrayList<>();
        for (int l = 0; l < L; l++) {
            for (int cx = 0; cx < N; cx++) {
                for (int cz = 0; cz < N; cz++) {
                    if (!blocked[l][cx][cz] && !reserved(l, cx, cz) && Integer.bitCount(doors[l][cx][cz]) == 1) ends.add(new int[] {l, cx, cz});
                }
            }
        }
        ends.sort((a, b) -> (b[0] * 100 + depth[b[0]][b[1]][b[2]]) - (a[0] * 100 + depth[a[0]][a[1]][a[2]]));
        int n = Math.min(2 + 2 * L, ends.size());
        for (int i = 0; i < n; i++) {
            int[] cell = ends.get(i);
            int l = cell[0];
            int d = Integer.numberOfTrailingZeros(doors[l][cell[1]][cell[2]]);
            BlockPos center = DungeonLayout.cellCenter(plot, l, cell[1], cell[2]).above();
            Direction facing = DIRS[d];
            BlockPos chest = center.offset(-DX[d], 0, -DZ[d]);
            set(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
            DungeonLoot.fill(level, chest, tier, random, owner);
            if (i >= n / 2 && random.nextFloat() < 0.5F) {
                set(chest, Blocks.AIR.defaultBlockState());
                mimic(chest, facing);
            }
            if (i < n / 2) {
                for (int k = -1; k <= 1; k++) {
                    for (int y = 0; y < HEIGHT; y++) {
                        set(center.offset(DZ[d] != 0 ? k : 0, y, DX[d] != 0 ? k : 0), ModRegistry.SECRET_WALL.get().defaultBlockState());
                    }
                }
            }
        }
    }

    private void mimic(BlockPos pos, Direction facing) {
        dev.livingadventurers.mob.MimicEntity mimic = ModRegistry.MIMIC.get().create(level);
        if (mimic == null) return;
        mimic.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, facing.toYRot(), 0.0F);
        mimic.setDisguise(dev.livingadventurers.mob.MimicEntity.Disguise.CHEST);
        mimic.setPersistenceRequired();
        DungeonManager.stamp(mimic, plot);
        level.addFreshEntity(mimic);
    }

    private List<int[]> cells(int minDepth, int minDoors) {
        List<int[]> cells = new ArrayList<>();
        for (int l = 0; l < L; l++) {
            for (int cx = 0; cx < N; cx++) {
                for (int cz = 0; cz < N; cz++) {
                    if (!blocked[l][cx][cz] && !reserved(l, cx, cz) && depth[l][cx][cz] >= minDepth
                            && Integer.bitCount(doors[l][cx][cz]) >= minDoors) cells.add(new int[] {l, cx, cz});
                }
            }
        }
        return cells;
    }

    private void traps() {
        List<int[]> cells = cells(3, 2);
        for (int i = 0; i < 5 * L - 1 && !cells.isEmpty(); i++) {
            int[] cell = cells.remove(random.nextInt(cells.size()));
            set(DungeonLayout.cellCenter(plot, cell[0], cell[1], cell[2]), ModRegistry.TRAP_TILE.get().defaultBlockState());
        }
    }

    private void mobs() {
        EntityType<?>[] common = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.HUSK, EntityType.STRAY};
        EntityType<?>[] beasts = {ModRegistry.STORM_WOLF.get(), ModRegistry.FLAME_PHOENIX.get(), ModRegistry.FROST_BEAR.get(),
                ModRegistry.SOUL_STAG.get(), ModRegistry.ARCANE_FOX.get()};
        boolean magic = dev.livingadventurers.compat.spellengine.SpellEngineCompat.hasMagicMods();
        List<int[]> cells = cells(2, 1);
        for (int i = 0; i < (6 + 2 * tier) * L && !cells.isEmpty(); i++) {
            int[] cell = cells.remove(random.nextInt(cells.size()));
            BlockPos pos = DungeonLayout.cellCenter(plot, cell[0], cell[1], cell[2]).above();
            int upper = cell[0];
            EntityType<?> kind;
            if (tier >= 2 && upper >= 1 && random.nextFloat() < 0.12F + 0.05F * (tier - 2)) kind = beasts[random.nextInt(beasts.length)];
            else if (upper >= 1 && random.nextFloat() < 0.15F) kind = ModRegistry.MAD_ADVENTURER.get();
            else if (random.nextFloat() < 0.30F) kind = ModRegistry.SKELETON_WARRIOR.get();
            else if (upper >= 1 && magic && random.nextFloat() < 0.25F) kind = ModRegistry.SKELETON_MAGE.get();
            else if (tier >= 2 && random.nextFloat() < 0.25F) kind = EntityType.WITHER_SKELETON;
            else if (tier >= 1 && random.nextFloat() < 0.20F) kind = EntityType.VINDICATOR;
            else kind = common[random.nextInt(common.length)];
            Entity entity = kind.create(level);
            if (!(entity instanceof Mob mob)) continue;
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
            mob.setPersistenceRequired();
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
            scale(mob, 1.0 + 0.2 * tier, 1.0 + 0.1 * tier);
            DungeonManager.stamp(mob, plot);
            level.addFreshEntity(mob);
        }
    }
}
