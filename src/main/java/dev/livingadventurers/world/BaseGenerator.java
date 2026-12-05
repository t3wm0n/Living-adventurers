package dev.livingadventurers.world;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.core.AdventurerRank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Places a whole camp stage at once, which is far cheaper than NPCs building block by block.
 * Every camp derives its look from a fixed seed, so each one differs and stays consistent between stages.
 * Layout: house in the north-west, field in the north-east, mine in the south-east, decorations in the south-west.
 */
public final class BaseGenerator {
    private static final int RADIUS = 8;
    private static final int MINE_REACH = 32;

    private final CampBuilder b;
    private final RandomSource random;
    private final CampPalette palette;
    private final CampThemes.Theme theme;

    private BaseGenerator(ServerLevel level, BlockPos origin, long seed) {
        this.b = new CampBuilder(level, origin);
        this.random = RandomSource.create(seed);
        this.palette = CampPalette.choose(b, random);
        this.theme = CampThemes.Theme.at(level, origin);
    }

    /** Stage 3 also digs a cave well beyond the fence, so more chunks must be present. */
    public static boolean isAreaLoaded(ServerLevel level, BlockPos pos, int stage) {
        int reach = stage >= 3 ? MINE_REACH : RADIUS + 1;
        return level.hasChunksAt(pos.offset(-reach, 0, -reach), pos.offset(reach, 0, reach));
    }

    /** Natural ground with nothing that looks player-built; hillsides are fine for mountain caves. */
    public static boolean isSuitable(ServerLevel level, BlockPos pos) {
        if (!isAreaLoaded(level, pos, 1) || level.getChunkAt(pos).getInhabitedTime() > 36000L) return false;
        CampThemes.Theme theme = CampThemes.Theme.at(level, pos);
        int slope = theme == CampThemes.Theme.MOUNTAIN ? 5 : 3;
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                BlockPos column = pos.offset(x, 0, z);
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                BlockState ground = level.getBlockState(top.below());
                boolean treeTrunk = ground.is(BlockTags.LOGS);
                if (!treeTrunk && Math.abs(top.getY() - pos.getY()) > slope) return false;
                if (!level.getFluidState(top.below()).isEmpty()) return false;
                if (!treeTrunk && !(ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(BlockTags.TERRACOTTA)
                        || ground.is(BlockTags.BASE_STONE_OVERWORLD) || ground.is(Blocks.SNOW_BLOCK) || ground.is(Blocks.GRAVEL))) return false;
                for (int y = -2; y <= 10; y++) {
                    BlockPos p = column.above(y);
                    BlockState state = level.getBlockState(p);
                    if (level.getBlockEntity(p) != null || state.is(BlockTags.PLANKS) || state.is(BlockTags.DOORS)
                            || state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS)) return false;
                }
            }
        }
        if (theme == CampThemes.Theme.MOUNTAIN) {
            for (int x = -8; x <= 0; x++) {
                for (int z = -8; z <= 0; z++) {
                    for (int y = -8; y <= -1; y += 1) {
                        BlockState state = level.getBlockState(pos.offset(x, y, z));
                        if (!state.getFluidState().isEmpty() || state.isAir() && y < -2) return false;
                    }
                }
            }
        }
        return true;
    }

    /** Returns the position of the camp chest. */
    public static BlockPos build(ServerLevel level, BlockPos origin, int stage, long seed, AdventurerRank rank) {
        BaseGenerator g = new BaseGenerator(level, origin, seed);
        // Drawn up front so a stage's variant does not depend on how much randomness earlier code used.
        int variant = g.random.nextInt(3);
        g.b.rotation = g.random.nextInt(4);
        g.b.mirror = g.random.nextBoolean();
        int lift = g.random.nextInt(3);
        g.prepareGround();
        if (g.theme != CampThemes.Theme.MOUNTAIN) g.bumps(RandomSource.create(seed ^ 0xB0B5L));
        g.campfire();
        int raised = lift > 0 && CampThemes.liftable(g.theme, stage, variant) ? lift : 0;
        if (raised > 0) g.raise(raised);
        BlockPos chest = CampThemes.DEFAULT_CHEST;
        if (g.theme == CampThemes.Theme.TEMPERATE) {
            switch (stage) {
                case 1 -> g.stageOne(variant);
                case 2 -> g.stageTwo(variant);
                default -> g.stageThree(variant);
            }
        } else {
            chest = CampThemes.build(g.theme, Math.max(1, Math.min(3, stage)), variant, g.b, g.random, g.palette);
        }
        g.b.lift = raised;
        BlockPos chestPos = g.b.pos(chest.getX(), chest.getY(), chest.getZ());
        g.b.lift = 0;
        if (g.theme == CampThemes.Theme.DESERT && stage >= 2) g.perimeter(Blocks.SANDSTONE_WALL);
        if (g.theme == CampThemes.Theme.SNOW && stage >= 2) g.perimeter(g.palette.fence());
        if (g.theme == CampThemes.Theme.DESERT || g.theme == CampThemes.Theme.SNOW) {
            if (stage >= 2) g.annex(2, -6, 6, -2);
        }
        if (g.theme != CampThemes.Theme.MOUNTAIN) g.decorate(stage);
        g.lootChest(chestPos, rank);
        g.b.finishShapes();
        if (stage >= 3 && g.theme != CampThemes.Theme.MOUNTAIN) MineGenerator.dig(g.b, RandomSource.create(seed ^ 0x5EEDL));
        return chestPos;
    }

    /** Small mounds on the rim, away from the house and the fire. */
    private void bumps(RandomSource r) {
        Block top = switch (theme) {
            case DESERT -> Blocks.SAND;
            case SNOW -> Blocks.SNOW_BLOCK;
            default -> Blocks.GRASS_BLOCK;
        };
        int count = 2 + r.nextInt(4);
        for (int i = 0; i < count; i++) {
            int x = r.nextInt(13) - 6;
            int z = r.nextInt(13) - 6;
            if (x <= 1 && z <= 1 || Math.max(Math.abs(x), Math.abs(z)) < 4) continue;
            b.set(x, 0, z, top);
            if (r.nextBoolean()) b.set(x + 1, 0, z, top);
            if (r.nextBoolean()) b.set(x, 1, z, top);
        }
    }

    /** Lifts the house onto a stone base with steps at the door. */
    private void raise(int height) {
        b.fill(-7, 0, -7, -1, height - 1, 1, Blocks.COBBLESTONE);
        for (int x = -7; x <= -1; x++) {
            for (int z = -7; z <= 1; z++) {
                if (x == -7 || x == -1 || z == -7 || z == 1) b.set(x, height - 1, z, Blocks.STONE_BRICKS);
            }
        }
        BlockState step = Blocks.COBBLESTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
        for (int m = 0; m < height; m++) {
            b.set(-3, height - 1 - m, 2 + m, step);
            if (m > 0) b.fill(-3, 0, 2 + m, -3, height - 2 - m, 2 + m, Blocks.COBBLESTONE);
        }
        b.lift = height;
    }

    /** The north-east plot: a field or one of several camp corners. */
    private void annex(int x1, int z1, int x2, int z2) {
        switch (random.nextInt(5)) {
            case 0 -> farm(x1, z1, x2, z2);
            case 1 -> sleepTent(x1 + 1, z1 + 1);
            case 2 -> practiceYard(x1 + 1, z1 + 1);
            case 3 -> smithy(x1 + 1, z1 + 1);
            default -> kitchen(x1 + 1, z1 + 1);
        }
    }

    private void sleepTent(int x, int z) {
        Block[] cloth = {Blocks.RED_WOOL, Blocks.BLUE_WOOL, Blocks.GREEN_WOOL, Blocks.YELLOW_WOOL};
        Block wool = cloth[random.nextInt(cloth.length)];
        for (int dz = 0; dz < 4; dz++) {
            b.set(x, 0, z + dz, wool);
            b.set(x + 1, 1, z + dz, wool);
            b.set(x + 2, 0, z + dz, wool);
        }
        b.set(x + 1, 0, z, Blocks.AIR);
        b.bed(x + 1, 0, z + 1, Direction.SOUTH, CampBuilder.randomBed(random));
        b.set(x + 1, 0, z + 3, Blocks.BARREL);
    }

    private void practiceYard(int x, int z) {
        b.set(x, 0, z, palette.fence());
        b.set(x, 1, z, Blocks.CARVED_PUMPKIN);
        b.set(x + 3, 0, z + 2, Blocks.TARGET);
        b.set(x + 3, 0, z + 3, Blocks.HAY_BLOCK);
        b.set(x + 1, 0, z + 3, palette.fence());
        b.set(x + 1, 1, z + 3, Blocks.CARVED_PUMPKIN);
        b.set(x, 0, z + 1, Blocks.COARSE_DIRT);
        b.set(x + 1, 0, z + 1, Blocks.COARSE_DIRT);
    }

    private void smithy(int x, int z) {
        b.set(x, 0, z, palette.log());
        b.set(x + 3, 0, z, palette.log());
        b.fill(x, 1, z, x + 3, 1, z, palette.slab());
        b.set(x + 1, 0, z, Blocks.ANVIL);
        b.set(x + 2, 0, z, Blocks.BLAST_FURNACE);
        b.set(x + 1, 0, z + 1, Blocks.CAULDRON);
        b.set(x + 3, 0, z + 2, Blocks.GRINDSTONE);
    }

    private void kitchen(int x, int z) {
        b.set(x + 1, 0, z + 1, Blocks.CAMPFIRE);
        b.set(x + 1, 1, z + 1, Blocks.AIR);
        BlockState bench = palette.stairs().defaultBlockState();
        b.set(x, 0, z + 1, bench.setValue(StairBlock.FACING, Direction.EAST));
        b.set(x + 2, 0, z + 1, bench.setValue(StairBlock.FACING, Direction.WEST));
        b.set(x + 1, 0, z + 3, Blocks.SMOKER);
        b.set(x + 3, 0, z + 3, Blocks.BARREL);
    }

    private void prepareGround() {
        int clear = theme == CampThemes.Theme.JUNGLE ? 22 : 12;
        Block top = switch (theme) {
            case DESERT -> Blocks.SAND;
            case SNOW -> Blocks.SNOW_BLOCK;
            case MOUNTAIN -> Blocks.STONE;
            default -> Blocks.GRASS_BLOCK;
        };
        Block under = theme == CampThemes.Theme.DESERT ? Blocks.SANDSTONE : theme == CampThemes.Theme.MOUNTAIN ? Blocks.STONE : Blocks.DIRT;
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                for (int y = clear; y >= 0; y--) {
                    if (!b.level.getBlockState(b.origin.offset(x, y, z)).isAir()) b.set(x, y, z, Blocks.AIR);
                }
                for (int y = -3; y <= -2; y++) {
                    if (b.level.getBlockState(b.origin.offset(x, y, z)).canBeReplaced()) b.set(x, y, z, under);
                }
                if (theme != CampThemes.Theme.MOUNTAIN || b.level.getBlockState(b.origin.offset(x, -1, z)).canBeReplaced()) {
                    b.set(x, -1, z, top);
                }
            }
        }
    }

    private void lootChest(BlockPos pos, AdventurerRank rank) {
        ResourceKey<net.minecraft.world.level.storage.loot.LootTable> table = ResourceKey.create(Registries.LOOT_TABLE,
                LivingAdventurers.id("chests/camp_t" + CampChest.tier(rank)));
        if (b.level.getBlockEntity(pos) instanceof RandomizableContainer existing) {
            // A chest nobody has opened yet is upgraded with the camp.
            if (existing.getLootTable() != null) existing.setLootTable(table);
            return;
        }
        b.level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        RandomizableContainer.setBlockEntityLootTable(b.level, b.level.random, pos, table);
    }

    private void campfire() {
        b.set(0, 0, 0, Blocks.CAMPFIRE);
        BlockState seatX = palette.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        BlockState seatZ = palette.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        b.set(2, 0, 0, seatX);
        b.set(0, 0, 2, seatZ);
        if (random.nextBoolean()) b.set(-2, 0, 0, seatX);
    }

    // ---- stage 1 ----

    private void stageOne(int variant) {
        switch (variant) {
            case 0 -> tent();
            case 1 -> leanTo();
            default -> dugout();
        }
    }

    private void tent() {
        Block[] cloth = {Blocks.BROWN_WOOL, Blocks.GREEN_WOOL, Blocks.RED_WOOL, Blocks.GRAY_WOOL, Blocks.CYAN_WOOL};
        Block main = cloth[random.nextInt(cloth.length)];
        for (int z = -6; z <= -2; z++) {
            Block stripe = z % 2 == 0 ? main : Blocks.WHITE_WOOL;
            b.set(-5, 0, z, stripe);
            b.set(-4, 1, z, stripe);
            b.set(-3, 2, z, stripe);
            b.set(-2, 1, z, stripe);
            b.set(-1, 0, z, stripe);
        }
        b.fill(-4, 0, -6, -2, 0, -6, main);
        b.set(-3, 1, -6, main);
    }

    private void leanTo() {
        b.fill(-5, 0, -6, -1, 2, -6, palette.log());
        for (int x : new int[]{-5, -1}) {
            b.fill(x, 0, -3, x, 1, -3, palette.fence());
            b.set(x, 0, -5, palette.log());
        }
        b.fill(-5, 3, -6, -1, 3, -5, palette.slab());
        b.fill(-5, 2, -4, -1, 2, -3, palette.slab());
        b.set(-5, 0, -4, Blocks.HAY_BLOCK);
        b.set(-1, 0, -4, Blocks.BARREL);
    }

    /** A half-buried earth hut. */
    private void dugout() {
        for (int x = -6; x <= 0; x++) {
            for (int z = -7; z <= -2; z++) {
                boolean edge = x == -5 || x == -1 || z == -6 || z == -2;
                boolean outside = x == -6 || x == 0 || z == -7;
                if (outside) {
                    b.set(x, 0, z, Blocks.COARSE_DIRT);
                } else if (edge) {
                    b.fill(x, 0, z, x, 1, z, random.nextInt(3) == 0 ? Blocks.ROOTED_DIRT : Blocks.COARSE_DIRT);
                }
                if (!outside) b.set(x, 2, z, Blocks.GRASS_BLOCK);
            }
        }
        for (int x : new int[]{-4, -2}) b.fill(x, 0, -2, x, 1, -2, palette.log());
        b.fill(-3, 0, -2, -3, 1, -2, Blocks.AIR);
        b.fill(-4, -1, -5, -2, -1, -3, palette.planks());
        b.set(-4, 0, -5, Blocks.CRAFTING_TABLE);
        b.set(-2, 0, -5, Blocks.TORCH);
        for (int i = 0; i < 5; i++) b.set(-5 + random.nextInt(5), 3, -6 + random.nextInt(5), Blocks.SHORT_GRASS);
    }

    // ---- shared house parts ----

    private void walls(int west, int top, BlockState lower, BlockState upper, Block corner, int splitAt) {
        for (int y = 0; y <= top; y++) {
            BlockState wall = y < splitAt ? lower : upper;
            for (int x = west; x <= -1; x++) {
                b.set(x, y, -6, wall);
                b.set(x, y, -1, wall);
            }
            for (int z = -6; z <= -1; z++) {
                b.set(west, y, z, wall);
                b.set(-1, y, z, wall);
            }
            for (int x : new int[]{west, -1})
                for (int z : new int[]{-6, -1}) b.set(x, y, z, corner);
        }
    }

    private void windows(int west, int y) {
        for (int z : new int[]{-4, -3}) {
            b.connect(west, y, z, Blocks.GLASS_PANE);
            b.connect(-1, y, z, Blocks.GLASS_PANE);
        }
        b.connect(-4, y, -6, Blocks.GLASS_PANE);
    }

    private void door(Block door) {
        BlockState state = door.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        b.set(-3, 0, -1, state.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        b.set(-3, 1, -1, state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private void stair(int x, int y, int z, Block stairs, Direction uphill) {
        b.connect(x, y, z, stairs.defaultBlockState().setValue(StairBlock.FACING, uphill));
    }

    /** Ridge runs north to south; gables are filled in. Spans x -7..0. */
    private void gableRoof(int base, Block stairs, Block gable) {
        for (int step = 0; step < 4; step++) {
            for (int z = -7; z <= 0; z++) {
                stair(-7 + step, base + step, z, stairs, Direction.EAST);
                stair(-step, base + step, z, stairs, Direction.WEST);
            }
            for (int z : new int[]{-6, -1})
                for (int x = -6 + step; x <= -1 - step; x++) b.set(x, base + step, z, gable);
        }
    }

    /** Four-sided roof over x -7..0, z -7..0. */
    private void hipRoof(int base, Block stairs, Block cap) {
        for (int step = 0; step < 4; step++) {
            int min = -7 + step;
            int max = -step;
            for (int i = min; i <= max; i++) {
                stair(i, base + step, min, stairs, Direction.SOUTH);
                stair(i, base + step, max, stairs, Direction.NORTH);
            }
            for (int i = min + 1; i < max; i++) {
                stair(min, base + step, i, stairs, Direction.EAST);
                stair(max, base + step, i, stairs, Direction.WEST);
            }
        }
        b.fill(-4, base + 3, -4, -3, base + 3, -3, cap);
    }

    private void hangingLantern(int x, int y, int z) {
        b.set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private void furnishHouse() {
        b.set(-4, 0, -5, Blocks.CRAFTING_TABLE);
        b.set(-2, 0, -5, random.nextBoolean() ? Blocks.FURNACE : Blocks.SMOKER);
        b.set(-5, 0, -2, Blocks.BARREL);
        b.set(-5, 0, -3, random.nextBoolean() ? Blocks.BOOKSHELF : Blocks.CARTOGRAPHY_TABLE);
        b.set(-2, 0, -2, Blocks.FLOWER_POT);
    }

    // ---- stage 2: gable cottage, log cabin or stone-footed house ----

    private void stageTwo(int variant) {
        b.fill(-6, -1, -6, -1, -1, -1, palette.planks());
        switch (variant) {
            case 0 -> {
                walls(-6, 2, palette.planks().defaultBlockState(), palette.planks().defaultBlockState(), palette.log(), 0);
                gableRoof(3, palette.stairs(), palette.planks());
                b.fill(-5, 3, -3, -2, 3, -3, palette.log());
                hangingLantern(-4, 2, -3);
            }
            case 1 -> {
                BlockState eastWest = palette.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
                walls(-6, 2, eastWest, eastWest, palette.log(), 0);
                b.fill(-6, 3, -6, -1, 3, -1, palette.planks());
                for (int i = -6; i <= -1; i++) {
                    b.connect(i, 4, -6, palette.fence());
                    b.connect(i, 4, -1, palette.fence());
                    b.connect(-6, 4, i, palette.fence());
                    b.connect(-1, 4, i, palette.fence());
                }
                // Porch.
                for (int x : new int[]{-6, -1}) b.fill(x, 0, 1, x, 1, 1, palette.fence());
                b.fill(-6, 2, 0, -1, 2, 1, palette.slab());
                hangingLantern(-4, 2, -3);
            }
            default -> {
                walls(-6, 3, Blocks.COBBLESTONE.defaultBlockState(), palette.planks().defaultBlockState(), palette.log(), 1);
                hipRoof(4, random.nextBoolean() ? Blocks.BRICK_STAIRS : Blocks.SPRUCE_STAIRS, palette.planks());
                b.fill(-5, 4, -3, -2, 4, -3, palette.log());
                hangingLantern(-4, 3, -3);
            }
        }
        windows(-6, 1);
        door(palette.door());
        furnishHouse();
        b.lift = 0;
        annex(2, -6, 6, -2);
        perimeter(palette.fence());
    }

    // ---- stage 3: tower, manor or keep ----

    private void stageThree(int variant) {
        Block[][] masonry = {
                {Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS},
                {Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_BRICKS},
                {Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.STONE}};
        Block[] stone = masonry[random.nextInt(masonry.length)];
        b.fill(-6, -1, -6, -1, -1, -1, Blocks.POLISHED_ANDESITE);
        switch (variant) {
            case 0 -> {
                walls(-6, 8, stone[0].defaultBlockState(), stone[0].defaultBlockState(), palette.log(), 0);
                weather(stone, 8);
                upperFloor(3);
                upperFloor(8);
                battlements(9, stone[0]);
                windows(-6, 5);
            }
            case 1 -> {
                walls(-6, 6, stone[0].defaultBlockState(), palette.planks().defaultBlockState(), palette.log(), 3);
                weather(stone, 2);
                upperFloor(3);
                hipRoof(7, random.nextBoolean() ? Blocks.DEEPSLATE_TILE_STAIRS : Blocks.DARK_OAK_STAIRS, palette.planks());
                b.fill(-5, 7, -3, -2, 7, -3, palette.log());
                windows(-6, 5);
            }
            default -> {
                walls(-6, 5, stone[0].defaultBlockState(), stone[0].defaultBlockState(), stone[1], 0);
                weather(stone, 5);
                upperFloor(5);
                battlements(6, stone[0]);
                // Corner turrets.
                for (int x : new int[]{-6, -1}) {
                    for (int z : new int[]{-6, -1}) {
                        b.fill(x, 6, z, x, 8, z, stone[1]);
                        b.set(x, 9, z, Blocks.TORCH);
                    }
                }
                windows(-6, 3);
            }
        }
        windows(-6, 1);
        door(variant == 2 ? Blocks.SPRUCE_DOOR : palette.door());
        furnishHouse();
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST);
        int ladderTop = variant == 0 ? 8 : variant == 1 ? 3 : 5;
        // z -5 keeps the ladder on solid wall; z -4 and -3 have windows.
        for (int y = 0; y <= ladderTop; y++) b.set(-5, y, -5, ladder);
        int firstFloor = variant == 2 ? 5 : 3;
        hangingLantern(-3, firstFloor - 1, -3);
        b.set(-2, firstFloor + 1, -2, Blocks.ENCHANTING_TABLE);
        b.set(-2, firstFloor + 1, -5, Blocks.BREWING_STAND);
        b.set(-4, 0, -2, Blocks.ANVIL);
        b.lift = 0;
        annex(1, -7, 7, -2);
        perimeter(variant == 2 ? Blocks.STONE_BRICK_WALL : Blocks.COBBLESTONE_WALL);
    }

    private void weather(Block[] stone, int top) {
        for (int i = 0; i < 24; i++) {
            int y = random.nextInt(top + 1);
            int along = -5 + random.nextInt(4);
            Block patch = stone[1 + random.nextInt(2)];
            switch (random.nextInt(3)) {
                case 0 -> b.set(along, y, -6, patch);
                case 1 -> b.set(-6, y, along, patch);
                default -> b.set(-1, y, along, patch);
            }
        }
    }

    private void upperFloor(int y) {
        b.fill(-5, y, -5, -2, y, -2, palette.planks());
    }

    private void battlements(int y, Block block) {
        for (int i = -6; i <= -1; i++) {
            if (Math.floorMod(i, 2) != 0) continue;
            b.set(i, y, -6, block);
            b.set(i, y, -1, block);
            b.set(-6, y, i, block);
            b.set(-1, y, i, block);
        }
    }

    // ---- surroundings ----

    private void farm(int x1, int z1, int x2, int z2) {
        Block[] crops = {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.WHEAT};
        int offset = random.nextInt(crops.length);
        for (int x = x1; x <= x2; x++) {
            Block crop = crops[Math.floorMod(x + offset, crops.length)];
            for (int z = z1; z <= z2; z++) {
                if ((x - x1) % 5 == 2) {
                    b.set(x, -1, z, Blocks.WATER);
                } else {
                    b.set(x, -1, z, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
                    CropBlock plant = (CropBlock) crop;
                    b.set(x, 0, z, plant.getStateForAge(random.nextInt(plant.getMaxAge() + 1)));
                }
            }
        }
    }

    /** Fills a few of the free spots in the south-west with small props. */
    private void decorate(int stage) {
        int[][] spots = {{-6, 3}, {-2, 3}, {-6, 6}, {-2, 6}};
        int first = random.nextInt(5);
        int count = Math.min(spots.length, stage + 1);
        for (int i = 0; i < count; i++) {
            int x = spots[i][0];
            int z = spots[i][1];
            switch ((first + i) % 5) {
                case 0 -> woodpile(x, z);
                case 1 -> lampPost(x, z);
                case 2 -> hayStack(x, z);
                case 3 -> supplies(x, z);
                default -> {
                    if (stage >= 2) well(x, z);
                    else b.set(x, 0, z, Blocks.COMPOSTER);
                }
            }
        }
    }

    private void woodpile(int x, int z) {
        BlockState log = palette.log().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        b.set(x, 0, z, log);
        b.set(x + 1, 0, z, log);
        b.set(x, 1, z, log);
    }

    private void lampPost(int x, int z) {
        b.connect(x, 0, z, palette.fence());
        b.connect(x, 1, z, palette.fence());
        b.set(x, 2, z, Blocks.LANTERN);
    }

    private void hayStack(int x, int z) {
        b.set(x, 0, z, Blocks.HAY_BLOCK);
        b.set(x + 1, 0, z, Blocks.HAY_BLOCK);
        b.set(x, 1, z, Blocks.HAY_BLOCK);
    }

    private void supplies(int x, int z) {
        b.set(x, 0, z, Blocks.BARREL);
        b.set(x + 1, 0, z, Blocks.CRAFTING_TABLE);
        b.set(x, 0, z + 1, Blocks.CAULDRON);
    }

    private void well(int x, int z) {
        b.fill(x - 1, 0, z - 1, x + 1, 0, z + 1, Blocks.COBBLESTONE);
        b.set(x, 0, z, Blocks.WATER);
        b.set(x, -1, z, Blocks.WATER);
        b.set(x, -2, z, Blocks.COBBLESTONE);
        for (int dx : new int[]{-1, 1}) b.connect(x + dx, 1, z, palette.fence());
        b.fill(x - 1, 2, z, x + 1, 2, z, palette.slab());
    }

    private void perimeter(Block block) {
        for (int i = -RADIUS; i <= RADIUS; i++) {
            b.connect(i, 0, -RADIUS, block);
            b.connect(-RADIUS, 0, i, block);
            b.connect(RADIUS, 0, i, block);
            if (Math.abs(i) > 1) b.connect(i, 0, RADIUS, block);
        }
        for (int x : new int[]{-2, 2}) {
            b.connect(x, 1, RADIUS, block);
            b.set(x, 2, RADIUS, Blocks.TORCH);
        }
    }
}
