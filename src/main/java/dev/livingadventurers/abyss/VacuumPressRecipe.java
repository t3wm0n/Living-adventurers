package dev.livingadventurers.abyss;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;

/** Shapeless: one centre block and one to four reagents. */
public record VacuumPressRecipe(Block center, List<Ingredient> reagents, ItemStack result, int ticks) implements Recipe<PressInput> {
    public static final int ENERGY_PER_REAGENT = 100;

    public int energy() {
        return ENERGY_PER_REAGENT * reagents.size();
    }

    @Override
    public boolean matches(PressInput input, Level level) {
        if (input.center() != center || input.size() != reagents.size()) return false;
        List<ItemStack> pool = new ArrayList<>(input.items());
        for (Ingredient ingredient : reagents) {
            boolean found = false;
            for (int i = 0; i < pool.size(); i++) {
                if (ingredient.test(pool.get(i))) {
                    pool.remove(i);
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    @Override
    public ItemStack assemble(PressInput input, HolderLookup.Provider registries) {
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
        return AbyssRegistry.VACUUM_PRESS_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return AbyssRegistry.VACUUM_PRESS.get();
    }

    public static class Serializer implements RecipeSerializer<VacuumPressRecipe> {
        private static final MapCodec<VacuumPressRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("center_block").forGetter(VacuumPressRecipe::center),
                Ingredient.CODEC_NONEMPTY.listOf().fieldOf("reagents").forGetter(VacuumPressRecipe::reagents),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(VacuumPressRecipe::result),
                Codec.INT.optionalFieldOf("processing_ticks", 100).forGetter(VacuumPressRecipe::ticks)
        ).apply(i, VacuumPressRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, VacuumPressRecipe> STREAM = ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

        @Override
        public MapCodec<VacuumPressRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, VacuumPressRecipe> streamCodec() {
            return STREAM;
        }
    }
}
