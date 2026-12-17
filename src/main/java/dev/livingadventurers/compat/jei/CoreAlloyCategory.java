package dev.livingadventurers.compat.jei;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.CoreAlloyRecipe;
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

import java.util.Arrays;
import java.util.List;

public final class CoreAlloyCategory implements IRecipeCategory<CoreAlloyRecipe> {
    public static final RecipeType<CoreAlloyRecipe> TYPE =
            RecipeType.create(LivingAdventurers.MOD_ID, "core_alloy", CoreAlloyRecipe.class);
    private static final int W = 154, H = 68;

    private final IDrawable icon;

    public CoreAlloyCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(IndustryRegistry.FURNACE_CRUCIBLE_ITEM.get()));
    }

    @Override public RecipeType<CoreAlloyRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.livingadventurers.core_alloy"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, CoreAlloyRecipe recipe, IFocusGroup focuses) {
        int[][] pos = {{16, 10}, {36, 10}, {16, 30}, {36, 30}};
        List<CoreAlloyRecipe.Entry> entries = recipe.ingredients();
        for (int i = 0; i < Math.min(4, entries.size()); i++) {
            CoreAlloyRecipe.Entry entry = entries.get(i);
            List<ItemStack> stacks = Arrays.stream(entry.ingredient().getItems())
                    .map(s -> s.copyWithCount(entry.count())).toList();
            builder.addSlot(RecipeIngredientRole.INPUT, pos[i][0], pos[i][1]).addItemStacks(stacks);
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, 114, 20).addItemStack(recipe.result());
    }

    @Override
    public void draw(CoreAlloyRecipe recipe, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        g.fill(0, 0, W, H, 0xFF231D1B);
        CoreSmeltingCategory.drawSlotBg(g, 15, 9);
        CoreSmeltingCategory.drawSlotBg(g, 35, 9);
        CoreSmeltingCategory.drawSlotBg(g, 15, 29);
        CoreSmeltingCategory.drawSlotBg(g, 35, 29);
        CoreSmeltingCategory.drawSlotBg(g, 113, 19);
        g.fill(64, 26, 102, 30, 0xFFE8A030);
        var font = Minecraft.getInstance().font;
        int col = recipe.minTemp() >= 2500 ? 0xFFFF6644 : 0xFFFFCC44;
        g.drawString(font, Component.translatable("jei.livingadventurers.min_temp", recipe.minTemp()), 10, 54, col, false);
    }
}
