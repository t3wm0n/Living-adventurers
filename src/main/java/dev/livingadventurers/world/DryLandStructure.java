package dev.livingadventurers.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.livingadventurers.ModRegistry;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

public class DryLandStructure extends Structure {
    public static final MapCodec<DryLandStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Structure.DIRECT_CODEC.fieldOf("inner").forGetter(s -> s.inner)
    ).apply(i, DryLandStructure::new));

    private final Structure inner;

    public DryLandStructure(StructureSettings settings, Structure inner) {
        super(settings);
        this.inner = inner;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return inner.findValidGenerationPoint(context);
    }

    @Override
    public StructureType<?> type() {
        return ModRegistry.DRY_LAND.get();
    }
}
