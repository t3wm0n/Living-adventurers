package dev.livingadventurers.industry.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Blue-Blueprint 3D-Printing Assembly recipe for the 4x4x4 Atomic Assembler:
 * consumes exact volumes (ml) of Carbon Polymer, Ferro-Gel, and Aether Resin + 0..2 catalyst items + RF.
 */
public record AtomicAssemblyRecipe(
        int carbonMl, int ferroMl, int aetherMl,
        List<Entry> catalysts, ItemStack result, int ticks, int rfPerTick
) implements Recipe<AtomicAssemblyInput> {

    public record Entry(Ingredient ingredient, int count) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(Entry::ingredient),
                Codec.INT.optionalFieldOf("count", 1).forGetter(Entry::count)
        ).apply(i, Entry::new));
    }

    @Override
    public boolean matches(AtomicAssemblyInput input, Level level) {
        if (catalysts.isEmpty()) return true;
        int[] avail = {input.getItem(0).getCount(), input.getItem(1).getCount()};
        for (Entry e : catalysts) {
            int need = e.count();
            for (int i = 0; i < 2 && need > 0; i++) {
                if (avail[i] <= 0) continue;
                if (e.ingredient().test(input.getItem(i))) {
                    int take = Math.min(avail[i], need);
                    avail[i] -= take;
                    need -= take;
                }
            }
            if (need > 0) return false;
        }
        return true;
    }

    public void consumeCatalysts(Container inv, int offset) {
        for (Entry e : catalysts) {
            int need = e.count();
            for (int i = 0; i < 2 && need > 0; i++) {
                ItemStack s = inv.getItem(offset + i);
                if (s.isEmpty() || !e.ingredient().test(s)) continue;
                int take = Math.min(s.getCount(), need);
                s.shrink(take);
                need -= take;
            }
        }
    }

    @Override public ItemStack assemble(AtomicAssemblyInput input, HolderLookup.Provider registries) { return result.copy(); }
    @Override public boolean canCraftInDimensions(int w, int h) { return true; }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return result; }
    @Override public boolean isSpecial() { return true; }
    @Override public RecipeSerializer<?> getSerializer() { return IndustryRegistry.ATOMIC_ASSEMBLY_SERIALIZER.get(); }
    @Override public RecipeType<?> getType() { return IndustryRegistry.ATOMIC_ASSEMBLY.get(); }

    public static class Serializer implements RecipeSerializer<AtomicAssemblyRecipe> {
        private static final MapCodec<AtomicAssemblyRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.INT.optionalFieldOf("carbon_ml", 0).forGetter(AtomicAssemblyRecipe::carbonMl),
                Codec.INT.optionalFieldOf("ferro_ml", 0).forGetter(AtomicAssemblyRecipe::ferroMl),
                Codec.INT.optionalFieldOf("aether_ml", 0).forGetter(AtomicAssemblyRecipe::aetherMl),
                Entry.CODEC.listOf().optionalFieldOf("catalysts", List.of()).forGetter(AtomicAssemblyRecipe::catalysts),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(AtomicAssemblyRecipe::result),
                Codec.INT.optionalFieldOf("ticks", 140).forGetter(AtomicAssemblyRecipe::ticks),
                Codec.INT.optionalFieldOf("rf_per_tick", 250).forGetter(AtomicAssemblyRecipe::rfPerTick)
        ).apply(i, AtomicAssemblyRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, AtomicAssemblyRecipe> STREAM =
                ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

        @Override public MapCodec<AtomicAssemblyRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, AtomicAssemblyRecipe> streamCodec() { return STREAM; }
    }
}
