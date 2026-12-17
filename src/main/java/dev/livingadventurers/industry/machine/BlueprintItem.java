package dev.livingadventurers.industry.machine;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;

/** Encoded Blueprint: Blue (Assembly mode) or Red (Replication mode), showing exact required polymer ml in tooltip. */
public class BlueprintItem extends Item {
    private final boolean replication;

    public BlueprintItem(boolean replication, Properties properties) {
        super(properties.stacksTo(1));
        this.replication = replication;
    }

    public boolean isReplication() {
        return replication;
    }

    @Nullable
    public static ResourceLocation getRecipeId(ItemStack stack) {
        return stack.get(IndustryRegistry.BLUEPRINT_RECIPE.get());
    }

    public static ItemStack createAssembly(ResourceLocation recipeId, String outputName) {
        ItemStack stack = new ItemStack(IndustryRegistry.ASSEMBLY_BLUEPRINT.get());
        stack.set(IndustryRegistry.BLUEPRINT_RECIPE.get(), recipeId);
        if (outputName != null && !outputName.isEmpty()) stack.set(IndustryRegistry.BLUEPRINT_LABEL.get(), outputName);
        return stack;
    }

    public static ItemStack createReplication(ResourceLocation recipeId, String outputName) {
        ItemStack stack = new ItemStack(IndustryRegistry.REPLICATION_BLUEPRINT.get());
        stack.set(IndustryRegistry.BLUEPRINT_RECIPE.get(), recipeId);
        if (outputName != null && !outputName.isEmpty()) stack.set(IndustryRegistry.BLUEPRINT_LABEL.get(), outputName);
        return stack;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return getRecipeId(stack) != null;
    }

    private static void appendPolymerLines(List<Component> tooltip, int carbonMl, int ferroMl, int aetherMl, long totalRf) {
        tooltip.add(Component.translatable("tooltip.livingadventurers.blueprint.polymers_header")
                .withStyle(ChatFormatting.GOLD));
        if (carbonMl > 0) {
            tooltip.add(Component.literal("  • ")
                    .append(Component.translatable("polymer.livingadventurers.carbon_polymer"))
                    .append(": " + carbonMl + " ml")
                    .withStyle(ChatFormatting.GRAY));
        }
        if (ferroMl > 0) {
            tooltip.add(Component.literal("  • ")
                    .append(Component.translatable("polymer.livingadventurers.ferro_gel"))
                    .append(": " + ferroMl + " ml")
                    .withStyle(ChatFormatting.AQUA));
        }
        if (aetherMl > 0) {
            tooltip.add(Component.literal("  • ")
                    .append(Component.translatable("polymer.livingadventurers.aether_resin"))
                    .append(": " + aetherMl + " ml")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        tooltip.add(Component.translatable("tooltip.livingadventurers.blueprint.energy", EnergyUtil.formatRf(totalRf))
                .withStyle(ChatFormatting.YELLOW));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ResourceLocation id = getRecipeId(stack);
        String label = stack.get(IndustryRegistry.BLUEPRINT_LABEL.get());
        tooltip.add(Component.translatable(replication
                ? "tooltip.livingadventurers.blueprint.mode_replication"
                : "tooltip.livingadventurers.blueprint.mode_assembly")
                .withStyle(replication ? ChatFormatting.RED : ChatFormatting.AQUA));

        if (id != null) {
            String shown = (label != null && !label.isEmpty()) ? label : id.getPath();
            tooltip.add(Component.translatable("tooltip.livingadventurers.blueprint.encoded", shown)
                    .withStyle(ChatFormatting.WHITE));

            Level level = context.level();
            if (level != null) {
                Optional<RecipeHolder<?>> opt = level.getRecipeManager().byKey(id);
                if (opt.isPresent()) {
                    Object val = opt.get().value();
                    if (val instanceof AtomicAssemblyRecipe asm) {
                        appendPolymerLines(tooltip, asm.carbonMl(), asm.ferroMl(), asm.aetherMl(),
                                (long) asm.ticks() * asm.rfPerTick());
                        for (AtomicAssemblyRecipe.Entry cat : asm.catalysts()) {
                            ItemStack[] items = cat.ingredient().getItems();
                            Component name = items.length > 0 ? items[0].getHoverName() : Component.literal("?");
                            tooltip.add(Component.literal("  + " + cat.count() + "x ").append(name)
                                    .withStyle(ChatFormatting.GREEN));
                        }
                    } else if (val instanceof ReplicationRecipe rep) {
                        appendPolymerLines(tooltip, rep.carbonMl(), rep.ferroMl(), rep.aetherMl(),
                                (long) rep.ticks() * rep.rfPerTick());
                    }
                }
            }
            tooltip.add(Component.translatable("tooltip.livingadventurers.blueprint.use")
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.livingadventurers.blueprint.empty")
                    .withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
