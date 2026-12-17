package dev.livingadventurers.compat.jei;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.RollingRecipe;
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

public final class RollingCategory implements IRecipeCategory<RollingRecipe> {
    public static final RecipeType<RollingRecipe> TYPE =
            RecipeType.create(LivingAdventurers.MOD_ID, "rolling", RollingRecipe.class);
    private static final int W = 148, H = 54;

    private final IDrawable icon;

    public RollingCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(IndustryRegistry.HAND_ROLLING_MILL_ITEM.get()));
    }

    @Override public RecipeType<RollingRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.livingadventurers.rolling"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RollingRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 18, 12).addIngredients(recipe.ingredient());
        builder.addSlot(RecipeIngredientRole.CATALYST, 50, 12).addItemStack(new ItemStack(IndustryRegistry.HAND_ROLLING_MILL_ITEM.get()));
        builder.addSlot(RecipeIngredientRole.OUTPUT, 110, 12).addItemStack(recipe.result());
    }

    @Override
    public void draw(RollingRecipe recipe, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        g.fill(0, 0, W, H, 0xFF1C2026);
        CoreSmeltingCategory.drawSlotBg(g, 17, 11);
        CoreSmeltingCategory.drawSlotBg(g, 49, 11);
        CoreSmeltingCategory.drawSlotBg(g, 109, 11);
        g.fill(74, 18, 100, 22, 0xFF8CE0FF);
        var font = Minecraft.getInstance().font;
        String sec = String.format("%.1f", recipe.ticks() / 20.0F);
        g.drawString(font, Component.translatable("jei.livingadventurers.rolling_hold", sec), 8, 38, 0xFFB8D8F0, false);
    }
}
