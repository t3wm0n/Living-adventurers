package dev.livingadventurers.compat.jei;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.machine.AtomicAssemblyRecipe;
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

/** Shows Blue-Blueprint 3D-Printing Assembly recipes with exact Carbon / Ferro / Aether polymer ml + catalysts + RF. */
public final class AtomicAssemblyCategory implements IRecipeCategory<AtomicAssemblyRecipe> {
    public static final RecipeType<AtomicAssemblyRecipe> TYPE =
            RecipeType.create(LivingAdventurers.MOD_ID, "atomic_assembly", AtomicAssemblyRecipe.class);
    private static final int W = 166, H = 74;

    private final IDrawable icon;

    public AtomicAssemblyCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(IndustryRegistry.ATOMIC_ASSEMBLER_ITEM.get()));
    }

    @Override public RecipeType<AtomicAssemblyRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.livingadventurers.atomic_assembly"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, AtomicAssemblyRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.CATALYST, 8, 12)
                .addItemStack(new ItemStack(IndustryRegistry.ASSEMBLY_BLUEPRINT.get()));
        List<AtomicAssemblyRecipe.Entry> cats = recipe.catalysts();
        for (int i = 0; i < Math.min(2, cats.size()); i++) {
            AtomicAssemblyRecipe.Entry entry = cats.get(i);
            List<ItemStack> stacks = Arrays.stream(entry.ingredient().getItems())
                    .map(s -> s.copyWithCount(entry.count())).toList();
            builder.addSlot(RecipeIngredientRole.INPUT, 34 + i * 22, 12).addItemStacks(stacks);
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, 134, 12).addItemStack(recipe.result());
    }

    @Override
    public void draw(AtomicAssemblyRecipe recipe, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        g.fill(0, 0, W, H, 0xFF141E2B);
        CoreSmeltingCategory.drawSlotBg(g, 7, 11);
        CoreSmeltingCategory.drawSlotBg(g, 33, 11);
        CoreSmeltingCategory.drawSlotBg(g, 55, 11);
        CoreSmeltingCategory.drawSlotBg(g, 133, 11);
        g.fill(82, 18, 124, 22, 0xFF5CE8FF);

        var font = Minecraft.getInstance().font;
        g.drawString(font, "C: " + recipe.carbonMl() + "ml", 8, 38, 0xFFB8C4D4, false);
        g.drawString(font, "F: " + recipe.ferroMl() + "ml", 62, 38, 0xFF5CE8FF, false);
        g.drawString(font, "A: " + recipe.aetherMl() + "ml", 116, 38, 0xFFDF8BFF, false);

        String rfStr = EnergyUtil.formatRf((long) recipe.ticks() * recipe.rfPerTick()) + " (" + recipe.rfPerTick() + " RF/t)";
        g.drawString(font, rfStr, 8, 56, 0xFF7BE8FF, false);
    }
}
