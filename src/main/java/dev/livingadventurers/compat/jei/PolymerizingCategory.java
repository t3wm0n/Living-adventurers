package dev.livingadventurers.compat.jei;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.machine.PolymerizingRecipe;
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

public final class PolymerizingCategory implements IRecipeCategory<PolymerizingRecipe> {
    public static final RecipeType<PolymerizingRecipe> TYPE =
            RecipeType.create(LivingAdventurers.MOD_ID, "polymerizing", PolymerizingRecipe.class);
    private static final int W = 156, H = 56;

    private final IDrawable icon;

    public PolymerizingCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(IndustryRegistry.POLYMERIZER_ITEM.get()));
    }

    @Override public RecipeType<PolymerizingRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.livingadventurers.polymerizing"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, PolymerizingRecipe recipe, IFocusGroup focuses) {
        List<PolymerizingRecipe.Entry> entries = recipe.ingredients();
        for (int i = 0; i < Math.min(2, entries.size()); i++) {
            PolymerizingRecipe.Entry e = entries.get(i);
            List<ItemStack> stacks = Arrays.stream(e.ingredient().getItems())
                    .map(s -> s.copyWithCount(e.count())).toList();
            builder.addSlot(RecipeIngredientRole.INPUT, 14 + i * 22, 12).addItemStacks(stacks);
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, 122, 12).addItemStack(recipe.result());
    }

    @Override
    public void draw(PolymerizingRecipe recipe, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        g.fill(0, 0, W, H, 0xFF1B1628);
        CoreSmeltingCategory.drawSlotBg(g, 13, 11);
        CoreSmeltingCategory.drawSlotBg(g, 35, 11);
        CoreSmeltingCategory.drawSlotBg(g, 121, 11);
        g.fill(64, 18, 110, 22, 0xFFCC7BFF);

        var font = Minecraft.getInstance().font;
        String totalRf = EnergyUtil.formatRf(recipe.ticks() * recipe.rfPerTick());
        g.drawString(font, totalRf + " (" + recipe.rfPerTick() + " RF/t)", 10, 40, 0xFFD8A8FF, false);
    }
}
