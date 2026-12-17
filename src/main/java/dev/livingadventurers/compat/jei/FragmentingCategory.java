package dev.livingadventurers.compat.jei;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.machine.FragmentingRecipe;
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

import java.util.List;

public final class FragmentingCategory implements IRecipeCategory<FragmentingRecipe> {
    public static final RecipeType<FragmentingRecipe> TYPE =
            RecipeType.create(LivingAdventurers.MOD_ID, "fragmenting", FragmentingRecipe.class);
    private static final int W = 160, H = 68;

    private final IDrawable icon;

    public FragmentingCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(IndustryRegistry.FRAGMENTATOR_ITEM.get()));
    }

    @Override public RecipeType<FragmentingRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.livingadventurers.fragmenting"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, FragmentingRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 14, 18).addIngredients(recipe.ingredient());
        int[][] outPos = {{92, 8}, {126, 8}, {92, 32}, {126, 32}};
        builder.addSlot(RecipeIngredientRole.OUTPUT, outPos[0][0], outPos[0][1]).addItemStack(recipe.primary());
        List<FragmentingRecipe.BonusOutput> secs = recipe.secondaries();
        for (int i = 0; i < Math.min(3, secs.size()); i++) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, outPos[i + 1][0], outPos[i + 1][1]).addItemStack(secs.get(i).stack());
        }
    }

    @Override
    public void draw(FragmentingRecipe recipe, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        g.fill(0, 0, W, H, 0xFF1B1E26);
        CoreSmeltingCategory.drawSlotBg(g, 13, 17);
        int[][] outPos = {{91, 7}, {125, 7}, {91, 31}, {125, 31}};
        for (int[] p : outPos) CoreSmeltingCategory.drawSlotBg(g, p[0], p[1]);
        g.fill(42, 24, 80, 28, 0xFFFFB84A);

        var font = Minecraft.getInstance().font;
        List<FragmentingRecipe.BonusOutput> secs = recipe.secondaries();
        for (int i = 0; i < Math.min(3, secs.size()); i++) {
            int pct = Math.round(secs.get(i).chance() * 100);
            g.drawString(font, pct + "%", outPos[i + 1][0], outPos[i + 1][1] + 18, 0xFFFFD86A, false);
        }
        g.drawString(font, recipe.rfPerTick() + " RF/t", 8, 54, 0xFF7BE8FF, false);
    }
}
