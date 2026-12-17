package dev.livingadventurers.industry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/** High-temperature single-slot smelting recipe exclusively for the Core Furnace. */
public record CoreSmeltingRecipe(Ingredient ingredient, ItemStack result, int minTemp, int cookTime, float experience)
        implements Recipe<SingleRecipeInput> {

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return !input.item().isEmpty() && ingredient.test(input.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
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
        return IndustryRegistry.CORE_SMELTING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return IndustryRegistry.CORE_SMELTING.get();
    }

    public static class Serializer implements RecipeSerializer<CoreSmeltingRecipe> {
        private static final MapCodec<CoreSmeltingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(CoreSmeltingRecipe::ingredient),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(CoreSmeltingRecipe::result),
                Codec.INT.optionalFieldOf("min_temp", 1000).forGetter(CoreSmeltingRecipe::minTemp),
                Codec.INT.optionalFieldOf("cook_time", 80).forGetter(CoreSmeltingRecipe::cookTime),
                Codec.FLOAT.optionalFieldOf("experience", 1.0F).forGetter(CoreSmeltingRecipe::experience)
        ).apply(i, CoreSmeltingRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, CoreSmeltingRecipe> STREAM =
                ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

        @Override
        public MapCodec<CoreSmeltingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, CoreSmeltingRecipe> streamCodec() {
            return STREAM;
        }
    }
}
