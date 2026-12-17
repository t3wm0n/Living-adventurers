package dev.livingadventurers.compat.jei;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.abyss.client.PressControllerScreen;
import dev.livingadventurers.client.CoreFurnaceScreen;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.client.AbyssalGeneratorScreen;
import dev.livingadventurers.industry.client.AtomicAssemblerScreen;
import dev.livingadventurers.industry.client.FragmentatorScreen;
import dev.livingadventurers.industry.client.InductionMillScreen;
import dev.livingadventurers.industry.client.PolymerizerScreen;
import dev.livingadventurers.industry.client.ReactorControllerScreen;
import dev.livingadventurers.industry.client.ThermalTurbineScreen;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.Collection;
import java.util.List;

@JeiPlugin
public final class LivingAdventurersJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = LivingAdventurers.id("jei_plugin");

    @Override public ResourceLocation getPluginUid() { return UID; }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new CoreSmeltingCategory(gui),
                new CoreAlloyCategory(gui),
                new VacuumPressCategory(gui),
                new HammerCrushingCategory(gui),
                new RollingCategory(gui),
                new FragmentingCategory(gui),
                new PolymerizingCategory(gui),
                new AtomicAssemblyCategory(gui),
                new ReplicationCategory(gui),
                new AbyssalGeneratorCategory(gui),
                new ThermalTurbineCategory(gui),
                new ReactorCoolingCategory(gui),
                new MultiblockInfoCategory(gui)
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        RecipeManager rm = mc.level.getRecipeManager();

        registration.addRecipes(CoreSmeltingCategory.TYPE, rm.getAllRecipesFor(IndustryRegistry.CORE_SMELTING.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(CoreAlloyCategory.TYPE, rm.getAllRecipesFor(IndustryRegistry.CORE_ALLOY.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(VacuumPressCategory.TYPE, rm.getAllRecipesFor(AbyssRegistry.VACUUM_PRESS.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(HammerCrushingCategory.TYPE, rm.getAllRecipesFor(IndustryRegistry.HAMMER_CRUSHING.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(RollingCategory.TYPE, rm.getAllRecipesFor(IndustryRegistry.ROLLING.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(FragmentingCategory.TYPE, rm.getAllRecipesFor(IndustryRegistry.FRAGMENTING.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(PolymerizingCategory.TYPE, rm.getAllRecipesFor(IndustryRegistry.POLYMERIZING.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(AtomicAssemblyCategory.TYPE, rm.getAllRecipesFor(IndustryRegistry.ATOMIC_ASSEMBLY.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(ReplicationCategory.TYPE, rm.getAllRecipesFor(IndustryRegistry.REPLICATION.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(AbyssalGeneratorCategory.TYPE, AbyssalGeneratorCategory.createEntries());
        registration.addRecipes(ThermalTurbineCategory.TYPE, ThermalTurbineCategory.createEntries());
        registration.addRecipes(ReactorCoolingCategory.TYPE, ReactorCoolingCategory.createEntries());
        registration.addRecipes(MultiblockInfoCategory.TYPE, MultiblockInfoCategory.createEntries());

        registration.addIngredientInfo(List.of(new ItemStack(IndustryRegistry.FLUX_CONVEYOR_ITEM.get())),
                VanillaTypes.ITEM_STACK, Component.translatable("jei.livingadventurers.info.flux_conveyor"));
        registration.addIngredientInfo(List.of(new ItemStack(IndustryRegistry.FURNACE_CRUCIBLE_ITEM.get())),
                VanillaTypes.ITEM_STACK, Component.translatable("jei.livingadventurers.info.furnace_crucible"));
        registration.addIngredientInfo(List.of(new ItemStack(IndustryRegistry.THERMAL_TURBINE_ITEM.get())),
                VanillaTypes.ITEM_STACK, Component.translatable("jei.livingadventurers.info.thermal_turbine"));
        registration.addIngredientInfo(List.of(new ItemStack(IndustryRegistry.STORM_GENERATOR_ITEM.get())),
                VanillaTypes.ITEM_STACK, Component.translatable("jei.livingadventurers.info.storm_generator"));
        registration.addIngredientInfo(List.of(new ItemStack(IndustryRegistry.ABYSSAL_GENERATOR_ITEM.get())),
                VanillaTypes.ITEM_STACK, Component.translatable("jei.livingadventurers.info.abyssal_generator"));
        registration.addIngredientInfo(List.of(new ItemStack(IndustryRegistry.INDUSTRIAL_WRENCH.get())),
                VanillaTypes.ITEM_STACK, Component.translatable("jei.livingadventurers.info.industrial_wrench"));
        registration.addIngredientInfo(List.of(new ItemStack(IndustryRegistry.BLUEPRINT_WORKBENCH_ITEM.get())),
                VanillaTypes.ITEM_STACK, Component.translatable("jei.livingadventurers.info.blueprint_workbench"));
        registration.addIngredientInfo(List.of(
                        new ItemStack(IndustryRegistry.ADDON_SPEED_ITEM.get()),
                        new ItemStack(IndustryRegistry.ADDON_EFFICIENCY_ITEM.get()),
                        new ItemStack(IndustryRegistry.ADDON_CAPACITY_ITEM.get()),
                        new ItemStack(IndustryRegistry.ADDON_RESONANCE_ITEM.get())),
                VanillaTypes.ITEM_STACK, Component.translatable("jei.livingadventurers.info.addons"));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(ModRegistry.CORE_FURNACE_ITEM.get()), CoreSmeltingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModRegistry.FURNACE_VOLCANO_ITEM.get()), CoreSmeltingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModRegistry.CORE_FURNACE_ITEM.get()), CoreAlloyCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.FURNACE_CRUCIBLE_ITEM.get()), CoreAlloyCategory.TYPE);

        registration.addRecipeCatalyst(new ItemStack(AbyssRegistry.PRESS_CONTROLLER_ITEM.get()), VacuumPressCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(AbyssRegistry.PRESS_PEDESTAL_ITEM.get()), VacuumPressCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.FLUX_CONVEYOR_ITEM.get()), VacuumPressCategory.TYPE);

        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.SMITHING_HAMMER.get()), HammerCrushingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.HAND_ROLLING_MILL_ITEM.get()), RollingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.INDUCTION_ROLLING_MILL_ITEM.get()), RollingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.FRAGMENTATOR_ITEM.get()), FragmentingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.POLYMERIZER_ITEM.get()), PolymerizingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.ABYSSAL_GENERATOR_ITEM.get()), AbyssalGeneratorCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.THERMAL_TURBINE_ITEM.get()), ThermalTurbineCategory.TYPE);

        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.ATOMIC_ASSEMBLER_ITEM.get()), AtomicAssemblyCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.BLUEPRINT_WORKBENCH_ITEM.get()), AtomicAssemblyCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.ATOMIC_ASSEMBLER_ITEM.get()), ReplicationCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.BLUEPRINT_WORKBENCH_ITEM.get()), ReplicationCategory.TYPE);

        registration.addRecipeCatalyst(new ItemStack(ModRegistry.CORE_FURNACE_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(AbyssRegistry.PRESS_CONTROLLER_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.THERMAL_TURBINE_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.ATOMIC_ASSEMBLER_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.HEAVY_MACHINE_FRAME_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.TUNGSTEN_GLASS_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.REACTOR_CONTROLLER_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.REACTOR_CASING_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.INDUCTION_PAD_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.EXCAVATOR_CONTROLLER_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.EXCAVATOR_FLUID_PUMP_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.EXCAVATOR_ORE_FILTER_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.INDUSTRIAL_SOLAR_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.HELIO_CORE_ITEM.get()), MultiblockInfoCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.REACTOR_CONTROLLER_ITEM.get()), ReactorCoolingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(IndustryRegistry.SINGULARITY_STABILIZER_ITEM.get()), ReactorCoolingCategory.TYPE);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        // Clickable progress bars in EVERY machine GUI (just like vanilla furnace arrows!)
        registration.addRecipeClickArea(InductionMillScreen.class, 74, 36, 38, 12, RollingCategory.TYPE);
        registration.addRecipeClickArea(FragmentatorScreen.class, 66, 36, 40, 12, FragmentingCategory.TYPE);
        registration.addRecipeClickArea(PolymerizerScreen.class, 80, 36, 40, 12, PolymerizingCategory.TYPE);
        registration.addRecipeClickArea(AtomicAssemblerScreen.class, 108, 37, 36, 12,
                AtomicAssemblyCategory.TYPE, ReplicationCategory.TYPE);
        registration.addRecipeClickArea(AbyssalGeneratorScreen.class, 54, 53, 20, 10, AbyssalGeneratorCategory.TYPE);
        registration.addRecipeClickArea(PressControllerScreen.class, 96, 45, 72, 10, VacuumPressCategory.TYPE);
        registration.addRecipeClickArea(ThermalTurbineScreen.class, 134, 52, 36, 10, ThermalTurbineCategory.TYPE);
        registration.addRecipeClickArea(ReactorControllerScreen.class, 32, 57, 112, 12,
                ReactorCoolingCategory.TYPE, MultiblockInfoCategory.TYPE);

        // Dynamic click area for Core Furnace (Crucible mode -> CoreAlloy, Smelt mode -> CoreSmelting + Vanilla Smelting)
        registration.addGuiContainerHandler(CoreFurnaceScreen.class, new IGuiContainerHandler<>() {
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(CoreFurnaceScreen screen, double guiMouseX, double guiMouseY) {
                if (screen.getMenu().isCrucibleMode()) {
                    return List.of(IGuiClickableArea.createBasic(80, 36, 30, 10, CoreAlloyCategory.TYPE));
                }
                return List.of(IGuiClickableArea.createBasic(34, 40, 90, 10,
                        CoreSmeltingCategory.TYPE, RecipeTypes.SMELTING));
            }
        });
    }
}
