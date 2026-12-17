package dev.livingadventurers.compat.jei;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.abyss.AbyssRegistry;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/** JEI Reference for Thermal Turbine heat sources & the 3 swappable Turbine Rotors. */
public final class ThermalTurbineCategory implements IRecipeCategory<ThermalTurbineCategory.Entry> {
    public record Entry(ItemStack stack, String key, int color) {}

    public static final RecipeType<Entry> TYPE =
            RecipeType.create(LivingAdventurers.MOD_ID, "thermal_turbine_sources", Entry.class);
    private static final int W = 166, H = 48;

    private final IDrawable icon;

    public ThermalTurbineCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(IndustryRegistry.THERMAL_TURBINE_ITEM.get()));
    }

    public static List<Entry> createEntries() {
        return List.of(
                new Entry(new ItemStack(ModRegistry.FURNACE_HEAT_VENT_ITEM.get()), "furnace", 0xFFFFB84A),
                new Entry(new ItemStack(ModRegistry.FLAME_CORE_BLOCK_ITEM.get()), "flame_core", 0xFFFF6E40),
                new Entry(new ItemStack(AbyssRegistry.FLUX_BUCKET.get()), "flux", 0xFF55FFBE),
                new Entry(new ItemStack(Items.LAVA_BUCKET), "lava", 0xFFFF8C32),
                new Entry(new ItemStack(Blocks.MAGMA_BLOCK), "magma", 0xFFE86A38),
                new Entry(new ItemStack(Blocks.SOUL_CAMPFIRE), "campfire", 0xFF5CE8FF),
                new Entry(new ItemStack(IndustryRegistry.STEEL_TURBINE_ROTOR.get()), "rotor_steel", 0xFFD0DAE8),
                new Entry(new ItemStack(IndustryRegistry.CHROMENICKEL_TURBINE_ROTOR.get()), "rotor_chrome", 0xFF7BE8FF),
                new Entry(new ItemStack(IndustryRegistry.TUNGSTEN_COBALT_TURBINE_ROTOR.get()), "rotor_tungsten", 0xFF9EB4FF)
        );
    }

    @Override public RecipeType<Entry> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.livingadventurers.thermal_turbine"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Entry entry, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 10, 15).addItemStack(entry.stack());
    }

    @Override
    public void draw(Entry entry, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        g.fill(0, 0, W, H, 0xFF1E1D26);
        CoreSmeltingCategory.drawSlotBg(g, 9, 14);
        var font = Minecraft.getInstance().font;
        g.drawString(font, entry.stack().getHoverName(), 34, 7, entry.color(), false);
        g.drawWordWrap(font, Component.translatable("jei.livingadventurers.turbine." + entry.key()), 34, 19, W - 40, 0xFFD0DCE8);
    }
}
