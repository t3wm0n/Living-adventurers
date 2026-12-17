package dev.livingadventurers.compat.jei;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.abyss.VacuumPressRecipe;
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
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

public final class VacuumPressCategory implements IRecipeCategory<VacuumPressRecipe> {
    public static final RecipeType<VacuumPressRecipe> TYPE =
            RecipeType.create(LivingAdventurers.MOD_ID, "vacuum_press", VacuumPressRecipe.class);
    private static final int W = 162, H = 76;

    private final IDrawable icon;

    public VacuumPressCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(AbyssRegistry.PRESS_CONTROLLER_ITEM.get()));
    }

    @Override public RecipeType<VacuumPressRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.livingadventurers.vacuum_press"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, VacuumPressRecipe recipe, IFocusGroup focuses) {
        if (recipe.center() != Blocks.AIR) {
            builder.addSlot(RecipeIngredientRole.INPUT, 34, 24).addItemStack(new ItemStack(recipe.center()));
        }
        int[][] fluxPos = {{34, 4}, {34, 44}, {14, 24}, {54, 24}};
        List<Ingredient> reagents = recipe.reagents();
        for (int i = 0; i < Math.min(4, reagents.size()); i++) {
            builder.addSlot(RecipeIngredientRole.INPUT, fluxPos[i][0], fluxPos[i][1]).addIngredients(reagents.get(i));
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, 128, 24).addItemStack(recipe.result());
    }

    @Override
    public void draw(VacuumPressRecipe recipe, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        g.fill(0, 0, W, H, 0xFF141E22);
        CoreSmeltingCategory.drawSlotBg(g, 33, 3);
        CoreSmeltingCategory.drawSlotBg(g, 33, 43);
        CoreSmeltingCategory.drawSlotBg(g, 13, 23);
        CoreSmeltingCategory.drawSlotBg(g, 53, 23);
        // Center pedestal highlight
        g.fill(32, 22, 52, 42, recipe.center() == Blocks.AIR ? 0xFF234038 : 0xFF39A078);
        CoreSmeltingCategory.drawSlotBg(g, 33, 23);
        CoreSmeltingCategory.drawSlotBg(g, 127, 23);
        g.fill(80, 30, 118, 34, 0xFF39E8A0);

        var font = Minecraft.getInstance().font;
        g.drawString(font, Component.translatable("jei.livingadventurers.press_energy", recipe.energy()), 8, 63, 0xFF55FFBE, false);
        if (recipe.center() == Blocks.AIR) {
            g.drawString(font, Component.translatable("jei.livingadventurers.press_no_center"), 78, 44, 0xFF8BD8C8, false);
        }
    }
}
