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
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * Red-Blueprint IC2-style Replication recipe for the 4x4x4 Atomic Assembler:
 * requires scanning & consuming 1 sample at the Blueprint Workbench, then prints copies purely from polymers + huge RF.
 */
public record ReplicationRecipe(ItemStack target, int carbonMl, int ferroMl, int aetherMl, int ticks, int rfPerTick)
        implements Recipe<SingleRecipeInput> {

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return !input.item().isEmpty() && ItemStack.isSameItem(input.item(), target);
    }

    @Override public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) { return target.copy(); }
    @Override public boolean canCraftInDimensions(int w, int h) { return true; }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return target; }
    @Override public boolean isSpecial() { return true; }
    @Override public RecipeSerializer<?> getSerializer() { return IndustryRegistry.REPLICATION_SERIALIZER.get(); }
    @Override public RecipeType<?> getType() { return IndustryRegistry.REPLICATION.get(); }

    public static class Serializer implements RecipeSerializer<ReplicationRecipe> {
        private static final MapCodec<ReplicationRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                ItemStack.STRICT_CODEC.fieldOf("target").forGetter(ReplicationRecipe::target),
                Codec.INT.optionalFieldOf("carbon_ml", 20).forGetter(ReplicationRecipe::carbonMl),
                Codec.INT.optionalFieldOf("ferro_ml", 20).forGetter(ReplicationRecipe::ferroMl),
                Codec.INT.optionalFieldOf("aether_ml", 0).forGetter(ReplicationRecipe::aetherMl),
                Codec.INT.optionalFieldOf("ticks", 200).forGetter(ReplicationRecipe::ticks),
                Codec.INT.optionalFieldOf("rf_per_tick", 500).forGetter(ReplicationRecipe::rfPerTick)
        ).apply(i, ReplicationRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, ReplicationRecipe> STREAM =
                ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

        @Override public MapCodec<ReplicationRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, ReplicationRecipe> streamCodec() { return STREAM; }
    }
}
