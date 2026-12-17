package dev.livingadventurers.compat.jei;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.HammerCrushingRecipe;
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

public final class HammerCrushingCategory implements IRecipeCategory<HammerCrushingRecipe> {
    public static final RecipeType<HammerCrushingRecipe> TYPE =
            RecipeType.create(LivingAdventurers.MOD_ID, "hammer_crushing", HammerCrushingRecipe.class);
    private static final int W = 148, H = 54;

    private final IDrawable icon;

    public HammerCrushingCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(IndustryRegistry.SMITHING_HAMMER.get()));
    }

    @Override public RecipeType<HammerCrushingRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.livingadventurers.hammer_crushing"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, HammerCrushingRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 18, 12).addIngredients(recipe.ingredient());
        builder.addSlot(RecipeIngredientRole.CATALYST, 50, 12).addItemStack(new ItemStack(IndustryRegistry.SMITHING_HAMMER.get()));
        builder.addSlot(RecipeIngredientRole.OUTPUT, 110, 12).addItemStack(recipe.result());
    }

    @Override
    public void draw(HammerCrushingRecipe recipe, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        g.fill(0, 0, W, H, 0xFF1F1E22);
        CoreSmeltingCategory.drawSlotBg(g, 17, 11);
        CoreSmeltingCategory.drawSlotBg(g, 49, 11);
        CoreSmeltingCategory.drawSlotBg(g, 109, 11);
        g.fill(74, 18, 100, 22, 0xFFE8C050);
        var font = Minecraft.getInstance().font;
        String sec = String.format("%.1f", recipe.ticks() / 20.0F);
        Component line = recipe.bonusChance() > 0.0F
                ? Component.translatable("jei.livingadventurers.hammer_bonus", sec, Math.round(recipe.bonusChance() * 100))
                : Component.translatable("jei.livingadventurers.hammer_hold", sec);
        g.drawString(font, line, 8, 38, 0xFF9ED8FF, false);
    }
}
