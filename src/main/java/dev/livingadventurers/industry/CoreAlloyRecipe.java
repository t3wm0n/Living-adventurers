package dev.livingadventurers.industry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
 * Shapeless 2x2 alloy recipe brewed in the Core Furnace when the Furnace Crucible is installed.
 * Ingredients may be stacked in a single slot or spread across any of the 4 input slots.
 */
public record CoreAlloyRecipe(List<Entry> ingredients, ItemStack result, int minTemp, int cookTime, float experience)
        implements Recipe<CoreAlloyInput> {

    public record Entry(Ingredient ingredient, int count) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(Entry::ingredient),
                Codec.INT.optionalFieldOf("count", 1).forGetter(Entry::count)
        ).apply(i, Entry::new));
    }

    @Override
    public boolean matches(CoreAlloyInput input, Level level) {
        if (input.isEmpty() || ingredients.isEmpty()) return false;
        int[] avail = new int[4];
        for (int i = 0; i < 4; i++) avail[i] = input.getItem(i).getCount();
        // Greedy matching works cleanly because alloy ingredients are disjoint metals/reagents;
        // verify every required entry can be fulfilled from available counts.
        for (Entry entry : ingredients) {
            int need = entry.count();
            for (int i = 0; i < 4 && need > 0; i++) {
                if (avail[i] <= 0) continue;
                if (entry.ingredient().test(input.getItem(i))) {
                    int take = Math.min(avail[i], need);
                    avail[i] -= take;
                    need -= take;
                }
            }
            if (need > 0) return false;
        }
        return true;
    }

    /** Returns true if the given stack is used as any ingredient in this recipe. */
    public boolean acceptsIngredient(ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (Entry entry : ingredients) {
            if (entry.ingredient().test(stack)) return true;
        }
        return false;
    }

    /** Consumes the required counts from slots 0..3 of the furnace container. */
    public void consumeFrom(Container inv) {
        for (Entry entry : ingredients) {
            int need = entry.count();
            for (int i = 0; i < 4 && need > 0; i++) {
                ItemStack stack = inv.getItem(i);
                if (stack.isEmpty() || !entry.ingredient().test(stack)) continue;
                int take = Math.min(stack.getCount(), need);
                stack.shrink(take);
                need -= take;
            }
        }
    }

    @Override
    public ItemStack assemble(CoreAlloyInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return IndustryRegistry.CORE_ALLOY_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return IndustryRegistry.CORE_ALLOY.get();
    }

    public static class Serializer implements RecipeSerializer<CoreAlloyRecipe> {
        private static final MapCodec<CoreAlloyRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Entry.CODEC.listOf().fieldOf("ingredients").forGetter(CoreAlloyRecipe::ingredients),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(CoreAlloyRecipe::result),
                Codec.INT.optionalFieldOf("min_temp", 1100).forGetter(CoreAlloyRecipe::minTemp),
                Codec.INT.optionalFieldOf("cook_time", 100).forGetter(CoreAlloyRecipe::cookTime),
                Codec.FLOAT.optionalFieldOf("experience", 1.5F).forGetter(CoreAlloyRecipe::experience)
        ).apply(i, CoreAlloyRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, CoreAlloyRecipe> STREAM =
                ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

        @Override
        public MapCodec<CoreAlloyRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, CoreAlloyRecipe> streamCodec() {
            return STREAM;
        }
    }
}
