package dev.livingadventurers.world;

import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public class SurfacePiece extends TemplateStructurePiece {
    private static final int PORCH_STEPS = 12;
    private static final int PORCH_X0 = 7;
    private static final int PORCH_X1 = 9;
    private static final int PORCH_Z = 21;

    private final boolean porch;
    private final boolean master;

    static StructurePlaceSettings settings(Rotation rotation) {
        return new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE).setRotationPivot(BlockPos.ZERO);
    }

    public SurfacePiece(StructureTemplateManager manager, ResourceLocation id, BlockPos pos, Rotation rotation, boolean porch, boolean master) {
        super(ModRegistry.SURFACE_PIECE.get(), 0, manager, id, id.toString(), settings(rotation), pos);
        this.porch = porch;
        this.master = master;
        extendBox();
    }

    public SurfacePiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(ModRegistry.SURFACE_PIECE.get(), tag, context.structureTemplateManager(),
                id -> settings(Rotation.valueOf(tag.getString("Rot"))));
        this.porch = tag.getBoolean("Porch");
        this.master = tag.getBoolean("Master");
        extendBox();
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rot", placeSettings.getRotation().name());
        tag.putBoolean("Porch", porch);
        tag.putBoolean("Master", master);
    }

    private BlockPos world(int x, int y, int z) {
        return templatePosition.offset(StructureTemplate.transform(new BlockPos(x, y, z), Mirror.NONE,
                placeSettings.getRotation(), BlockPos.ZERO));
    }

    private void extendBox() {
        if (!porch) return;
        for (int x : new int[]{PORCH_X0, PORCH_X1}) {
            boundingBox.encapsulate(world(x, 0, PORCH_Z + PORCH_STEPS));
            boundingBox.encapsulate(world(x, 0, PORCH_Z));
        }
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        prepareTerrain(level, box);
        super.postProcess(level, structures, generator, random, box, chunk, pivot);
        if (porch) buildPorch(level, box);
        if (master) spawnMaster(level, box);
        if (templateName.contains("dungeon_ruins")) seedDungeonOres(level, random, box);
    }

    /** Puts the guildmaster beside the quest board; the spot is chosen from template data so every chunk agrees on it. */
    private void spawnMaster(WorldGenLevel level, BoundingBox box) {
        var boards = template.filterBlocks(templatePosition, placeSettings, ModRegistry.QUEST_BOARD.get());
        if (boards.isEmpty()) return;
        java.util.Set<BlockPos> air = new java.util.HashSet<>();
        for (var info : template.filterBlocks(templatePosition, placeSettings, net.minecraft.world.level.block.Blocks.AIR)) air.add(info.pos());
        BlockPos spot = null;
        for (var info : boards) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos c = info.pos().relative(d);
                if (spot == null && air.contains(c) && air.contains(c.above())) spot = c;
            }
        }
        if (spot == null) {
            var size = template.getSize();
            BlockPos mid = world(size.getX() / 2, 0, size.getZ() / 2);
            for (int y = 1; spot == null && y < size.getY() - 2; y++) {
                BlockPos c = mid.atY(templatePosition.getY() + y);
                if (air.contains(c) && air.contains(c.above())) spot = c;
            }
        }
        if (spot == null || !box.isInside(spot)) return;
        var master = ModRegistry.GUILDMASTER.get().create(level.getLevel());
        if (master == null) return;
        master.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.0F, 0.0F);
        master.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), net.minecraft.world.entity.MobSpawnType.STRUCTURE, null);
        master.setPersistenceRequired();
        level.addFreshEntity(master);
    }

    private static boolean free(WorldGenLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && level.getBlockState(pos).getFluidState().isEmpty();
    }

    private void prepareTerrain(WorldGenLevel level, BoundingBox box) {
        var size = template.getSize();
        int top = templatePosition.getY() + 1;
        for (int x = 0; x < size.getX(); x++) {
            for (int z = 0; z < size.getZ(); z++) {
                BlockPos column = world(x, 0, z);
                if (!box.isInside(column)) continue;
                for (int y = top; y > top - 14 && y > level.getMinBuildHeight(); y--) {
                    BlockPos pos = column.atY(y);
                    if (level.getBlockState(pos).isSolid() && !level.getBlockState(pos).is(net.minecraft.tags.BlockTags.LEAVES)) break;
                    level.setBlock(pos, y == top ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
                }
                for (int y = top + 1; y < templatePosition.getY() + size.getY(); y++) {
                    BlockPos pos = column.atY(y);
                    if (!level.isEmptyBlock(pos)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    private void buildPorch(WorldGenLevel level, BoundingBox box) {
        Direction out = placeSettings.getRotation().rotate(Direction.SOUTH);
        BlockState stairs = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, out.getOpposite());
        int floor = templatePosition.getY() + 1;
        for (int x = PORCH_X0; x <= PORCH_X1; x++) {
            for (int k = 1; k <= PORCH_STEPS; k++) {
                int y = floor - k;
                BlockPos pos = world(x, 0, PORCH_Z + k).atY(y);
                if (!box.isInside(pos)) continue;
                int ground = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, pos.getX(), pos.getZ()) - 1;
                for (int up = 1; up <= 3; up++) {
                    if (!level.isEmptyBlock(pos.above(up)) && !level.getBlockState(pos.above(up)).isSolid()) level.setBlock(pos.above(up), Blocks.AIR.defaultBlockState(), 2);
                }
                if (ground >= y) {
                    for (int up = 0; up <= 3; up++) level.setBlock(pos.above(up), Blocks.AIR.defaultBlockState(), 2);
                    break;
                }
                level.setBlock(pos, stairs, 2);
                for (int down = 1; down <= 14; down++) {
                    BlockPos under = pos.below(down);
                    if (level.getBlockState(under).isSolid()) break;
                    level.setBlock(under, Blocks.COBBLESTONE.defaultBlockState(), 2);
                }
                for (int up = 1; up <= 3; up++) level.setBlock(pos.above(up), Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

        /** Enriched deep pockets of cobalt, tungsten and chromite beneath dungeon ruins. */
    private void seedDungeonOres(WorldGenLevel level, RandomSource random, BoundingBox box) {
        var size = template.getSize();
        BlockPos center = world(size.getX() / 2, 0, size.getZ() / 2);
        BlockState[] ores = {
                IndustryRegistry.DEEPSLATE_ORES.get("cobalt").get().defaultBlockState(),
                IndustryRegistry.DEEPSLATE_ORES.get("tungsten").get().defaultBlockState(),
                AbyssRegistry.DEEPSLATE_CHROMITE_ORE.get().defaultBlockState()
        };
        for (int vein = 0; vein < 6; vein++) {
            int ox = center.getX() + random.nextInt(19) - 9;
            int oz = center.getZ() + random.nextInt(19) - 9;
            int oy = -56 + random.nextInt(32);
            BlockState ore = ores[vein % ores.length];
            int count = 3 + random.nextInt(3);
            BlockPos cur = new BlockPos(ox, oy, oz);
            for (int k = 0; k < count; k++) {
                if (box.isInside(cur.getX(), templatePosition.getY(), cur.getZ())) {
                    BlockState existing = level.getBlockState(cur);
                    if (existing.is(Blocks.DEEPSLATE) || existing.is(Blocks.STONE) || existing.is(Blocks.TUFF)) {
                        level.setBlock(cur, ore, 2);
                    }
                }
                cur = cur.relative(Direction.values()[random.nextInt(6)]);
            }
        }
    }

    @Override
    protected void handleDataMarker(String marker, BlockPos pos, net.minecraft.world.level.ServerLevelAccessor level, RandomSource random, BoundingBox box) {}
}

