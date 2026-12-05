package dev.livingadventurers.world;

import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Wood set chosen to suit the biome. */
record CampPalette(Block planks, Block log, Block slab, Block stairs, Block door, Block fence) {
    private static final CampPalette OAK = new CampPalette(Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.OAK_SLAB,
            Blocks.OAK_STAIRS, Blocks.OAK_DOOR, Blocks.OAK_FENCE);
    private static final CampPalette SPRUCE = new CampPalette(Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, Blocks.SPRUCE_SLAB,
            Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_FENCE);
    private static final CampPalette BIRCH = new CampPalette(Blocks.BIRCH_PLANKS, Blocks.BIRCH_LOG, Blocks.BIRCH_SLAB,
            Blocks.BIRCH_STAIRS, Blocks.BIRCH_DOOR, Blocks.BIRCH_FENCE);
    private static final CampPalette DARK_OAK = new CampPalette(Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_LOG,
            Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_FENCE);
    private static final CampPalette ACACIA = new CampPalette(Blocks.ACACIA_PLANKS, Blocks.ACACIA_LOG, Blocks.ACACIA_SLAB,
            Blocks.ACACIA_STAIRS, Blocks.ACACIA_DOOR, Blocks.ACACIA_FENCE);

    private static final CampPalette JUNGLE = new CampPalette(Blocks.JUNGLE_PLANKS, Blocks.JUNGLE_LOG, Blocks.JUNGLE_SLAB,
            Blocks.JUNGLE_STAIRS, Blocks.JUNGLE_DOOR, Blocks.JUNGLE_FENCE);

    static CampPalette choose(CampBuilder builder, RandomSource random) {
        var biome = builder.level.getBiome(builder.origin);
        if (biome.is(BiomeTags.IS_JUNGLE)) return JUNGLE;
        if (biome.is(BiomeTags.IS_TAIGA) || biome.is(Biomes.SNOWY_PLAINS) || biome.value().coldEnoughToSnow(builder.origin)) return SPRUCE;
        if (biome.is(BiomeTags.IS_SAVANNA) || biome.is(BiomeTags.IS_BADLANDS) || biome.is(Biomes.DESERT)) return ACACIA;
        CampPalette[] temperate = {OAK, SPRUCE, BIRCH, DARK_OAK};
        return temperate[random.nextInt(temperate.length)];
    }
}
