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

/** Manual Smithing Hammer crushing recipe (hold RMB with material in offhand; no crafting table recipes). */
public record HammerCrushingRecipe(Ingredient ingredient, ItemStack result, int ticks, float bonusChance)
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
        return IndustryRegistry.HAMMER_CRUSHING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return IndustryRegistry.HAMMER_CRUSHING.get();
    }

    public static class Serializer implements RecipeSerializer<HammerCrushingRecipe> {
        private static final MapCodec<HammerCrushingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(HammerCrushingRecipe::ingredient),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(HammerCrushingRecipe::result),
                Codec.INT.optionalFieldOf("ticks", 60).forGetter(HammerCrushingRecipe::ticks),
                Codec.FLOAT.optionalFieldOf("bonus_chance", 0.0F).forGetter(HammerCrushingRecipe::bonusChance)
        ).apply(i, HammerCrushingRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, HammerCrushingRecipe> STREAM =
                ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

        @Override
        public MapCodec<HammerCrushingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, HammerCrushingRecipe> streamCodec() {
            return STREAM;
        }
    }
}
