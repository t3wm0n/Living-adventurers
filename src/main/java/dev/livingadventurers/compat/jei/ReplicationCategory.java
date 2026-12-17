package dev.livingadventurers.compat.jei;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.machine.ReplicationRecipe;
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

/** Shows Red-Blueprint IC2-style Replication recipes (scan & consume 1 sample -> print from 3 polymers + high RF). */
public final class ReplicationCategory implements IRecipeCategory<ReplicationRecipe> {
    public static final RecipeType<ReplicationRecipe> TYPE =
            RecipeType.create(LivingAdventurers.MOD_ID, "replication", ReplicationRecipe.class);
    private static final int W = 166, H = 74;

    private final IDrawable icon;

    public ReplicationCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(IndustryRegistry.REPLICATION_BLUEPRINT.get()));
    }

    @Override public RecipeType<ReplicationRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.livingadventurers.replication"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ReplicationRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.CATALYST, 12, 12)
                .addItemStack(new ItemStack(IndustryRegistry.REPLICATION_BLUEPRINT.get()));
        builder.addSlot(RecipeIngredientRole.OUTPUT, 134, 12).addItemStack(recipe.target());
    }

    @Override
    public void draw(ReplicationRecipe recipe, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        g.fill(0, 0, W, H, 0xFF241319);
        CoreSmeltingCategory.drawSlotBg(g, 11, 11);
        CoreSmeltingCategory.drawSlotBg(g, 133, 11);
        g.fill(40, 18, 122, 22, 0xFFFF526B);

        var font = Minecraft.getInstance().font;
        g.drawString(font, "C: " + recipe.carbonMl() + "ml", 8, 38, 0xFFB8C4D4, false);
        g.drawString(font, "F: " + recipe.ferroMl() + "ml", 62, 38, 0xFF5CE8FF, false);
        g.drawString(font, "A: " + recipe.aetherMl() + "ml", 116, 38, 0xFFDF8BFF, false);

        String rfStr = EnergyUtil.formatRf((long) recipe.ticks() * recipe.rfPerTick()) + " (" + recipe.rfPerTick() + " RF/t)";
        g.drawString(font, rfStr, 8, 56, 0xFFFF8899, false);
    }
}
