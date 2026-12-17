package dev.livingadventurers.compat.jei;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.industry.IndustryRegistry;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/** JEI Reference for all interior 5x5x5 modules & coolants of the 7x7x7 Singularity Reactor. */
public final class ReactorCoolingCategory implements IRecipeCategory<ReactorCoolingCategory.ModuleEntry> {
    public record ModuleEntry(ItemStack stack, String key, int color) {}

    public static final RecipeType<ModuleEntry> TYPE =
            RecipeType.create(LivingAdventurers.MOD_ID, "reactor_modules", ModuleEntry.class);
    private static final int W = 164, H = 48;

    private final IDrawable icon;

    public ReactorCoolingCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(IndustryRegistry.REACTOR_CONTROLLER_ITEM.get()));
    }

    public static List<ModuleEntry> createEntries() {
        return List.of(
                new ModuleEntry(new ItemStack(IndustryRegistry.SINGULARITY_STABILIZER_ITEM.get()), "stabilizer", 0xFFDF8BFF),
                new ModuleEntry(new ItemStack(AbyssRegistry.FLUX_BUCKET.get()), "flux", 0xFF55FFBE),
                new ModuleEntry(new ItemStack(IndustryRegistry.GRAPHITE_BLOCK_ITEM.get()), "graphite", 0xFFB8C4D8),
                new ModuleEntry(new ItemStack(Blocks.BLUE_ICE), "blue_ice", 0xFF7BE8FF),
                new ModuleEntry(new ItemStack(Blocks.GOLD_BLOCK), "gold", 0xFFFFD86A),
                new ModuleEntry(new ItemStack(IndustryRegistry.METAL_BLOCKS.get("silver").asItem()), "silver", 0xFFE2EEFF),
                new ModuleEntry(new ItemStack(Blocks.DIAMOND_BLOCK), "diamond", 0xFF5CE8FF),
                new ModuleEntry(new ItemStack(IndustryRegistry.GRAPHENE_BLOCK_ITEM.get()), "graphene", 0xFF9E7BFF)
        );
    }

    @Override public RecipeType<ModuleEntry> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.livingadventurers.reactor_modules"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ModuleEntry entry, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 10, 15).addItemStack(entry.stack());
    }

    @Override
    public void draw(ModuleEntry entry, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        g.fill(0, 0, W, H, 0xFF15192B);
        CoreSmeltingCategory.drawSlotBg(g, 9, 14);
        var font = Minecraft.getInstance().font;
        g.drawString(font, entry.stack().getHoverName(), 34, 7, entry.color(), false);
        g.drawWordWrap(font, Component.translatable("jei.livingadventurers.reactor." + entry.key()), 34, 19, W - 40, 0xFFD0DCE8);
    }
}
