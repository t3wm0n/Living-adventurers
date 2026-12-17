package dev.livingadventurers.industry.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.livingadventurers.industry.IndustryRegistry;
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

import java.util.List;

/** Fragmentator recipe: 1 input -> 1 primary output + up to 3 chance-based secondary outputs. */
public record FragmentingRecipe(Ingredient ingredient, ItemStack primary, List<BonusOutput> secondaries, int ticks, int rfPerTick)
        implements Recipe<SingleRecipeInput> {

    public record BonusOutput(ItemStack stack, float chance) {
        public static final Codec<BonusOutput> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStack.STRICT_CODEC.fieldOf("item").forGetter(BonusOutput::stack),
                Codec.FLOAT.optionalFieldOf("chance", 0.25F).forGetter(BonusOutput::chance)
        ).apply(i, BonusOutput::new));
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return !input.item().isEmpty() && ingredient.test(input.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
        return primary.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return primary;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return IndustryRegistry.FRAGMENTING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return IndustryRegistry.FRAGMENTING.get();
    }

    public static class Serializer implements RecipeSerializer<FragmentingRecipe> {
        private static final MapCodec<FragmentingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(FragmentingRecipe::ingredient),
                ItemStack.STRICT_CODEC.fieldOf("primary").forGetter(FragmentingRecipe::primary),
                BonusOutput.CODEC.listOf().optionalFieldOf("secondaries", List.of()).forGetter(FragmentingRecipe::secondaries),
                Codec.INT.optionalFieldOf("ticks", 60).forGetter(FragmentingRecipe::ticks),
                Codec.INT.optionalFieldOf("rf_per_tick", 40).forGetter(FragmentingRecipe::rfPerTick)
        ).apply(i, FragmentingRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, FragmentingRecipe> STREAM =
                ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

        @Override public MapCodec<FragmentingRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, FragmentingRecipe> streamCodec() { return STREAM; }
    }
}
