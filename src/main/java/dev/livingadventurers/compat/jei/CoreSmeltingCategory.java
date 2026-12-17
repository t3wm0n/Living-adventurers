package dev.livingadventurers.compat.jei;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.industry.CoreSmeltingRecipe;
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

public final class CoreSmeltingCategory implements IRecipeCategory<CoreSmeltingRecipe> {
    public static final RecipeType<CoreSmeltingRecipe> TYPE =
            RecipeType.create(LivingAdventurers.MOD_ID, "core_smelting", CoreSmeltingRecipe.class);
    private static final int W = 148, H = 54;

    private final IDrawable icon;

    public CoreSmeltingCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(ModRegistry.CORE_FURNACE_ITEM.get()));
    }

    @Override public RecipeType<CoreSmeltingRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.livingadventurers.core_smelting"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, CoreSmeltingRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 22, 12).addIngredients(recipe.ingredient());
        builder.addSlot(RecipeIngredientRole.OUTPUT, 106, 12).addItemStack(recipe.result());
    }

    @Override
    public void draw(CoreSmeltingRecipe recipe, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        g.fill(0, 0, W, H, 0xFF231D1B);
        drawSlotBg(g, 21, 11);
        drawSlotBg(g, 105, 11);
        g.fill(52, 18, 92, 22, 0xFFE8892A);
        var font = Minecraft.getInstance().font;
        int col = recipe.minTemp() >= 2500 ? 0xFFFF6644 : 0xFFFFCC44;
        g.drawString(font, Component.translatable("jei.livingadventurers.min_temp", recipe.minTemp()), 10, 38, col, false);
    }

    static void drawSlotBg(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF0E0B0B);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF4A3E39);
    }
}
