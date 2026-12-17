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

/** High-RF chemical synthesis recipe for the Polymerizer (2 counted inputs -> Polymer Cartridge). */
public record PolymerizingRecipe(List<Entry> ingredients, ItemStack result, int ticks, int rfPerTick)
        implements Recipe<PolymerizingInput> {

    public record Entry(Ingredient ingredient, int count) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(Entry::ingredient),
                Codec.INT.optionalFieldOf("count", 1).forGetter(Entry::count)
        ).apply(i, Entry::new));
    }

    @Override
    public boolean matches(PolymerizingInput input, Level level) {
        if (input.isEmpty() || ingredients.isEmpty()) return false;
        int[] avail = {input.getItem(0).getCount(), input.getItem(1).getCount()};
        for (Entry e : ingredients) {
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

    public void consumeFrom(Container inv) {
        for (Entry e : ingredients) {
            int need = e.count();
            for (int i = 0; i < 2 && need > 0; i++) {
                ItemStack s = inv.getItem(i);
                if (s.isEmpty() || !e.ingredient().test(s)) continue;
                int take = Math.min(s.getCount(), need);
                s.shrink(take);
                need -= take;
            }
        }
    }

    @Override public ItemStack assemble(PolymerizingInput input, HolderLookup.Provider registries) { return result.copy(); }
    @Override public boolean canCraftInDimensions(int w, int h) { return true; }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return result; }
    @Override public boolean isSpecial() { return true; }
    @Override public RecipeSerializer<?> getSerializer() { return IndustryRegistry.POLYMERIZING_SERIALIZER.get(); }
    @Override public RecipeType<?> getType() { return IndustryRegistry.POLYMERIZING.get(); }

    public static class Serializer implements RecipeSerializer<PolymerizingRecipe> {
        private static final MapCodec<PolymerizingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Entry.CODEC.listOf().fieldOf("ingredients").forGetter(PolymerizingRecipe::ingredients),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(PolymerizingRecipe::result),
                Codec.INT.optionalFieldOf("ticks", 100).forGetter(PolymerizingRecipe::ticks),
                Codec.INT.optionalFieldOf("rf_per_tick", 400).forGetter(PolymerizingRecipe::rfPerTick)
        ).apply(i, PolymerizingRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, PolymerizingRecipe> STREAM =
                ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

        @Override public MapCodec<PolymerizingRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, PolymerizingRecipe> streamCodec() { return STREAM; }
    }
}
