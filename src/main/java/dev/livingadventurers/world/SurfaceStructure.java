package dev.livingadventurers.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.livingadventurers.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.Optional;

/** Places a template flush with the average terrain height: no deep foundation, any terrain, no water. */
public class SurfaceStructure extends Structure {
    public static final MapCodec<SurfaceStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            ResourceLocation.CODEC.fieldOf("template").forGetter(s -> s.template),
            Codec.BOOL.optionalFieldOf("porch", false).forGetter(s -> s.porch),
            Codec.BOOL.optionalFieldOf("master", false).forGetter(s -> s.master)
    ).apply(i, SurfaceStructure::new));

    private final ResourceLocation template;
    private final boolean porch;
    private final boolean master;

    public SurfaceStructure(StructureSettings settings, ResourceLocation template, boolean porch, boolean master) {
        super(settings);
        this.master = master;
        this.template = template;
        this.porch = porch;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        StructureTemplate tpl = context.structureTemplateManager().getOrCreate(template);
        Rotation rotation = Rotation.getRandom(context.random());
        StructurePlaceSettings settings = SurfacePiece.settings(rotation);
        BoundingBox box = tpl.getBoundingBox(settings, BlockPos.ZERO);
        ChunkPos chunk = context.chunkPos();
        int cx = chunk.getMiddleBlockX();
        int cz = chunk.getMiddleBlockZ();
        int px = cx - (box.minX() + box.maxX()) / 2;
        int pz = cz - (box.minZ() + box.maxZ()) / 2;
        int[][] samples = {{box.minX(), box.minZ()}, {box.maxX(), box.minZ()}, {box.minX(), box.maxZ()},
                {box.maxX(), box.maxZ()}, {(box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2}};
        int sum = 0;
        for (int[] s : samples) {
            int h = context.chunkGenerator().getFirstOccupiedHeight(px + s[0], pz + s[1],
                    Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
            if (h <= context.chunkGenerator().getSeaLevel()) return Optional.empty();
            sum += h;
        }
        int height = Math.round(sum / (float) samples.length);
        BlockPos origin = new BlockPos(px, height - 2, pz);
        return Optional.of(new GenerationStub(new BlockPos(cx, height, cz), builder ->
                builder.addPiece(new SurfacePiece(context.structureTemplateManager(), template, origin, rotation, porch, master))));
    }

    @Override
    public StructureType<?> type() {
        return ModRegistry.SURFACE.get();
    }
}
