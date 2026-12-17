package dev.livingadventurers.compat.jei;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyUtil;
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

/** JEI fuel reference for the Abyssal Generator: shows every valid fuel, RF/t output, duration, and total RF. */
public final class AbyssalGeneratorCategory implements IRecipeCategory<AbyssalGeneratorCategory.FuelEntry> {
    public record FuelEntry(ItemStack fuel, int rfPerTick, int durationTicks) {
        public int totalRf() { return rfPerTick * durationTicks; }
    }

    public static final RecipeType<FuelEntry> TYPE =
            RecipeType.create(LivingAdventurers.MOD_ID, "abyssal_generator_fuel", FuelEntry.class);
    private static final int W = 156, H = 48;

    private final IDrawable icon;

    public AbyssalGeneratorCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(IndustryRegistry.ABYSSAL_GENERATOR_ITEM.get()));
    }

    public static List<FuelEntry> createEntries() {
        return List.of(
                new FuelEntry(new ItemStack(ModRegistry.MAGESTONE.get()), 128, 200),
                new FuelEntry(new ItemStack(ModRegistry.PURE_MAGESTONE.get()), 192, 400),
                new FuelEntry(new ItemStack(ModRegistry.ABYSSAL_SHARD.get()), 192, 400),
                new FuelEntry(new ItemStack(ModRegistry.TRUE_MAGESTONE.get()), 256, 800),
                new FuelEntry(new ItemStack(AbyssRegistry.ICHOR.get()), 256, 800),
                new FuelEntry(new ItemStack(ModRegistry.BLACK_MAGESTONE.get()), 256, 1200),
                new FuelEntry(new ItemStack(AbyssRegistry.POWER_CELL.get()), 256, 2400)
        );
    }

    @Override public RecipeType<FuelEntry> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.livingadventurers.abyssal_generator"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, FuelEntry entry, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 12, 15).addItemStack(entry.fuel());
    }

    @Override
    public void draw(FuelEntry entry, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        g.fill(0, 0, W, H, 0xFF142124);
        CoreSmeltingCategory.drawSlotBg(g, 11, 14);
        g.fill(36, 20, 56, 24, 0xFF39F0A0);

        var font = Minecraft.getInstance().font;
        g.drawString(font, "+" + entry.rfPerTick() + " RF/t", 62, 8, 0xFF55FFBE, false);
        String secs = String.format("%.0f", entry.durationTicks() / 20.0F);
        g.drawString(font, Component.translatable("jei.livingadventurers.fuel_duration", secs), 62, 20, 0xFF8BB8AE, false);
        g.drawString(font, EnergyUtil.formatRf(entry.totalRf()), 62, 32, 0xFF7BE8FF, false);
    }
}
