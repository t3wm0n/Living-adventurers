package dev.livingadventurers.industry.energy;

import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.machine.AtomicAssemblerBlockEntity;
import dev.livingadventurers.industry.machine.FragmentatorBlockEntity;
import dev.livingadventurers.industry.machine.InductionMillBlockEntity;
import dev.livingadventurers.industry.machine.InductionPadBlockEntity;
import dev.livingadventurers.industry.machine.PolymerizerBlockEntity;
import dev.livingadventurers.industry.gear.HunterExosuitItem;
import dev.livingadventurers.industry.gear.HunterJetpackItem;
import dev.livingadventurers.industry.gear.SingularityJetpackItem;
import dev.livingadventurers.industry.gear.ItemEnergyStorage;
import dev.livingadventurers.industry.gear.VoidDrillItem;
import dev.livingadventurers.industry.excavator.ExcavatorOutputPortBlockEntity;
import dev.livingadventurers.industry.excavator.ExcavatorPowerPortBlockEntity;
import dev.livingadventurers.industry.reactor.ReactorPowerPortBlockEntity;
import dev.livingadventurers.industry.teleport.PortalManipulatorItem;
import dev.livingadventurers.industry.teleport.TeleportAnchorBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** Registers NeoForge EnergyStorage and ItemHandler capabilities for all Stage 2 & Stage 3 machines. */
public final class IndustryCapabilities {
    public static void register(RegisterCapabilitiesEvent event) {
        // Stage 2 RF Network
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.ENERGY_CABLE_BE.get(), EnergyCableBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.SOLAR_PANEL_BE.get(), SolarPanelBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.INDUSTRIAL_SOLAR_BE.get(), IndustrialSolarBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.HELIO_CORE_BE.get(), HelioCoreBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.EXCAVATOR_POWER_PORT_BE.get(), ExcavatorPowerPortBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.STORM_GENERATOR_BE.get(), StormGeneratorBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.ABYSSAL_GENERATOR_BE.get(), AbyssalGeneratorBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.THERMAL_TURBINE_BE.get(), ThermalTurbineBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.ENERGY_CELL_BE.get(), EnergyCellBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, AbyssRegistry.PRESS_BATTERY_BE.get(), (be, side) -> be.rfStorage());

        // Stage 3 RF Machines
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.INDUCTION_MILL_BE.get(), InductionMillBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.FRAGMENTATOR_BE.get(), FragmentatorBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.POLYMERIZER_BE.get(), PolymerizerBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.ATOMIC_ASSEMBLER_BE.get(), AtomicAssemblerBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.REACTOR_POWER_PORT_BE.get(), ReactorPowerPortBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.TELEPORT_ANCHOR_BE.get(), TeleportAnchorBlockEntity::energyForSide);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, IndustryRegistry.INDUCTION_PAD_BE.get(), InductionPadBlockEntity::energyForSide);

        // Stage 5 RF Equipment Item Capabilities (chargeable in Energy Cells & modded RF chargers!)
        event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, ctx) -> new ItemEnergyStorage(stack, HunterJetpackItem.CAPACITY, HunterJetpackItem.MAX_RECEIVE, 0),
                IndustryRegistry.HUNTER_JETPACK.get());
        event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, ctx) -> new ItemEnergyStorage(stack, SingularityJetpackItem.CAPACITY, SingularityJetpackItem.MAX_RECEIVE, 0),
                IndustryRegistry.SINGULARITY_JETPACK.get());
        event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, ctx) -> new ItemEnergyStorage(stack, HunterExosuitItem.PIECE_CAPACITY, HunterExosuitItem.MAX_RECEIVE, 0),
                IndustryRegistry.HUNTER_EXO_HELMET.get(),
                IndustryRegistry.HUNTER_EXO_LEGGINGS.get(),
                IndustryRegistry.HUNTER_EXO_BOOTS.get());
        event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, ctx) -> new ItemEnergyStorage(stack, HunterExosuitItem.CHEST_CAPACITY, HunterExosuitItem.MAX_RECEIVE, 0),
                IndustryRegistry.HUNTER_EXO_CHESTPLATE.get());
        event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, ctx) -> new ItemEnergyStorage(stack, VoidDrillItem.CAPACITY, VoidDrillItem.MAX_RECEIVE, 0),
                IndustryRegistry.VOID_DRILL.get());
        event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, ctx) -> new ItemEnergyStorage(stack, PortalManipulatorItem.CAPACITY, PortalManipulatorItem.MAX_RECEIVE, 0),
                IndustryRegistry.PORTAL_MANIPULATOR.get());

        // ItemHandler automation (hoppers & pipes)
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, AbyssRegistry.PRESS_PEDESTAL_BE.get(), (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, AbyssRegistry.PRESS_CONTROLLER_BE.get(), (be, side) -> be.outputHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, IndustryRegistry.ABYSSAL_GENERATOR_BE.get(), (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, IndustryRegistry.THERMAL_TURBINE_BE.get(), (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, IndustryRegistry.ENERGY_CELL_BE.get(), (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, IndustryRegistry.INDUCTION_MILL_BE.get(), (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, IndustryRegistry.FRAGMENTATOR_BE.get(), (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, IndustryRegistry.POLYMERIZER_BE.get(), (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, IndustryRegistry.ATOMIC_ASSEMBLER_BE.get(), (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, IndustryRegistry.REACTOR_CONTROLLER_BE.get(), (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, IndustryRegistry.EXCAVATOR_OUTPUT_PORT_BE.get(), ExcavatorOutputPortBlockEntity::itemHandlerForSide);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, IndustryRegistry.EXCAVATOR_OUTPUT_PORT_BE.get(), ExcavatorOutputPortBlockEntity::fluidHandlerForSide);
    }

    private IndustryCapabilities() {}
}
