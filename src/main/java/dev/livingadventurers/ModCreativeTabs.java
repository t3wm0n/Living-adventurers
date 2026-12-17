package dev.livingadventurers;

import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Five organized creative tabs for Living Adventurers:
 * 1. Mobs & Adventurers (NPCs, guild, exploration, regular mobs, magestones)
 * 2. Bosses & Dungeons (boss eggs, hearts, heads, charms, elemental cores & infused materials)
 * 3. Equipment & Weapons (all tools, weapons, shields, armor, wings, relics)
 * 4. Machines & Energy (furnace, press, generators, cables, cells, machines, addons, blueprints, polymers, components)
 * 5. Ores & Metallurgy (all ores, raw ores, ingots, nuggets, dusts, plates, alloys, metal blocks)
 */
public final class ModCreativeTabs {
    private static final String ID = LivingAdventurers.MOD_ID;
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ADVENTURERS = TABS.register("adventurers",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ID + ".adventurers"))
                    .icon(() -> new ItemStack(ModRegistry.JOURNAL.get()))
                    .displayItems((params, out) -> {
                        // Guild & Exploration
                        out.accept(ModRegistry.JOURNAL.get());
                        out.accept(ModRegistry.QUEST_BOARD_ITEM.get());
                        out.accept(ModRegistry.GUILD_SEAL.get());
                        out.accept(ModRegistry.MAP_FRAGMENT.get());
                        out.accept(ModRegistry.TRACKER_COMPASS.get());
                        out.accept(ModRegistry.INSCRIBED_STONE_ITEM.get());
                        out.accept(ModRegistry.HIDDEN_CACHE_ITEM.get());

                        // Magestones & Mob Drops
                        out.accept(ModRegistry.MAGESTONE.get());
                        out.accept(ModRegistry.PURE_MAGESTONE.get());
                        out.accept(ModRegistry.TRUE_MAGESTONE.get());
                        out.accept(ModRegistry.BLACK_MAGESTONE.get());
                        out.accept(ModRegistry.MAGEBONE.get());
                        out.accept(ModRegistry.STORM_CORE.get());
                        out.accept(ModRegistry.FLAME_CORE.get());
                        out.accept(ModRegistry.FROST_CORE.get());
                        out.accept(ModRegistry.SOUL_CORE.get());
                        out.accept(ModRegistry.ARCANE_CORE.get());

                        // Adventurer, Guild & Regular Mob Spawn Eggs
                        out.accept(ModRegistry.ADVENTURER_EGG.get());
                        out.accept(ModRegistry.GUILDMASTER_EGG.get());
                        out.accept(ModRegistry.GUILD_TRADER_EGG.get());
                        out.accept(ModRegistry.MAD_ADVENTURER_EGG.get());
                        out.accept(ModRegistry.MIMIC_EGG.get());
                        out.accept(ModRegistry.SKELETON_WARRIOR_EGG.get());
                        out.accept(ModRegistry.SKELETON_MAGE_EGG.get());
                        out.accept(ModRegistry.STORM_WOLF_EGG.get());
                        out.accept(ModRegistry.FLAME_PHOENIX_EGG.get());
                        out.accept(ModRegistry.FROST_BEAR_EGG.get());
                        out.accept(ModRegistry.SOUL_STAG_EGG.get());
                        out.accept(ModRegistry.ARCANE_FOX_EGG.get());
                    })
                    .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> BOSSES = TABS.register("bosses",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ID + ".bosses"))
                    .icon(() -> new ItemStack(ModRegistry.KEEPER_HEAD.get()))
                    .displayItems((params, out) -> {
                        // Boss Spawn Eggs
                        out.accept(ModRegistry.KEEPER_EGG.get());
                        out.accept(ModRegistry.HUT_EGG.get());
                        out.accept(ModRegistry.BONE_DEMON_EGG.get());
                        out.accept(ModRegistry.ABYSSAL_CORE_SLIME_EGG.get());
                        out.accept(ModRegistry.COSMIC_HUNTER_EGG.get());

                        // Boss Trophies, Hearts, Heads & Reagents
                        out.accept(ModRegistry.KEEPER_HEAD.get());
                        out.accept(ModRegistry.KEEPER_CORE.get());
                        out.accept(ModRegistry.KEEPER_MINERAL.get());
                        out.accept(ModRegistry.HUT_HEAD.get());
                        out.accept(ModRegistry.HUT_HEARTH.get());
                        out.accept(ModRegistry.HUT_EMBER.get());
                        out.accept(ModRegistry.OAK_ROOT.get());
                        out.accept(ModRegistry.SWAMP_SILT.get());
                        out.accept(ModRegistry.WOLF_CLAW.get());
                        out.accept(ModRegistry.WATER_TEAR.get());
                        out.accept(ModRegistry.TRAVELER_DUST.get());
                        out.accept(ModRegistry.GRANNY_ELIXIR.get());
                        out.accept(ModRegistry.DEMON_BONE.get());
                        out.accept(ModRegistry.BONE_DEMON_HEART.get());
                        out.accept(ModRegistry.ABYSSAL_SHARD.get());
                        out.accept(ModRegistry.ABYSSAL_HEART.get());
                        out.accept(AbyssRegistry.ICHOR.get());
                        out.accept(AbyssRegistry.ETERNAL_CAULDRON_ITEM.get());
                        out.accept(AbyssRegistry.FLUX_BUCKET.get());
                        out.accept(AbyssRegistry.POWER_CELL.get());

                        // Elemental Core Blocks & Infused Dungeon Materials
                        out.accept(ModRegistry.FLAME_CORE_BLOCK_ITEM.get());
                        out.accept(ModRegistry.FROST_CORE_BLOCK_ITEM.get());
                        out.accept(ModRegistry.STORM_CORE_BLOCK_ITEM.get());
                        out.accept(ModRegistry.SOUL_CORE_BLOCK_ITEM.get());
                        out.accept(ModRegistry.ARCANE_CORE_BLOCK_ITEM.get());
                        AbyssRegistry.LEATHER.values().forEach(i -> out.accept(i.get()));
                        AbyssRegistry.METAL.values().forEach(i -> out.accept(i.get()));
                        AbyssRegistry.PRISM.values().forEach(i -> out.accept(i.get()));

                        // Dungeon Structural Blocks
                        out.accept(ModRegistry.PORTAL_FRAME_ITEM.get());
                        out.accept(ModRegistry.TRAP_TILE_ITEM.get());
                        out.accept(ModRegistry.SECRET_WALL_ITEM.get());
                    })
                    .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EQUIPMENT = TABS.register("equipment",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ID + ".equipment"))
                    .icon(() -> new ItemStack(ModRegistry.ETERNAL_SWORD.get()))
                    .displayItems((params, out) -> {
                        // Eternal Tools & Armor
                        out.accept(ModRegistry.ETERNAL_SWORD.get());
                        out.accept(ModRegistry.ETERNAL_PICKAXE.get());
                        out.accept(ModRegistry.ETERNAL_AXE.get());
                        out.accept(ModRegistry.ETERNAL_SHOVEL.get());
                        out.accept(ModRegistry.ETERNAL_HOE.get());
                        out.accept(ModRegistry.ETERNAL_HELMET.get());
                        out.accept(ModRegistry.ETERNAL_CHESTPLATE.get());
                        out.accept(ModRegistry.ETERNAL_LEGGINGS.get());
                        out.accept(ModRegistry.ETERNAL_BOOTS.get());

                        // Bone Demon Armaments
                        out.accept(ModRegistry.BONE_BLADE.get());
                        out.accept(ModRegistry.BONE_SHIELD.get());
                        out.accept(ModRegistry.BONE_WINGS.get());

                        // Cursed & Cleansed Gear
                        out.accept(ModRegistry.BEASTBLADE.get());
                        out.accept(ModRegistry.CLEANSED_BEASTBLADE.get());
                        out.accept(ModRegistry.SHIELD_OF_ATONEMENT.get());
                        out.accept(ModRegistry.CLEANSED_SHIELD.get());
                        out.accept(ModRegistry.REAPER_HELM.get());
                        out.accept(ModRegistry.CLEANSED_REAPER_HELM.get());
                        out.accept(ModRegistry.VOID_PICKAXE.get());
                        out.accept(ModRegistry.CLEANSED_VOID_PICKAXE.get());
                        out.accept(ModRegistry.SINFUL_TALISMAN.get());
                        out.accept(ModRegistry.CLEANSED_TALISMAN.get());

                        // Curios Boss & Furnace Charms
                        out.accept(ModRegistry.KEEPER_HEAD_CHARM.get());
                        out.accept(ModRegistry.DEMON_HEART_CHARM.get());
                        out.accept(ModRegistry.OAK_ROOT_CHARM.get());
                        out.accept(ModRegistry.SWAMP_SILT_CHARM.get());
                        out.accept(ModRegistry.WOLF_CLAW_CHARM.get());
                        out.accept(ModRegistry.WATER_TEAR_CHARM.get());
                        out.accept(ModRegistry.TRAVELER_DUST_CHARM.get());

                        // Curios Exploration Relics
                        out.accept(ModRegistry.RELIC_LANTERN.get());
                        out.accept(ModRegistry.WAYFARER_CHARM.get());
                        out.accept(ModRegistry.MINER_SIGIL.get());
                        out.accept(ModRegistry.EMBER_HEART.get());
                        out.accept(ModRegistry.STONEHEART_AMULET.get());

                        // Stage 5 High-Tech RF Equipment & Exosuit
                        out.accept(IndustryRegistry.HUNTER_JETPACK.get());
                        out.accept(IndustryRegistry.SINGULARITY_JETPACK.get());
                        out.accept(IndustryRegistry.HUNTER_EXO_HELMET.get());
                        out.accept(IndustryRegistry.HUNTER_EXO_CHESTPLATE.get());
                        out.accept(IndustryRegistry.HUNTER_EXO_LEGGINGS.get());
                        out.accept(IndustryRegistry.HUNTER_EXO_BOOTS.get());
                        out.accept(IndustryRegistry.VOID_DRILL.get());
                        out.accept(IndustryRegistry.PORTAL_MANIPULATOR.get());

                        // Industrial Hand Tools
                        out.accept(IndustryRegistry.SMITHING_HAMMER.get());
                        out.accept(IndustryRegistry.INDUSTRIAL_WRENCH.get());
                    })
                    .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MACHINES = TABS.register("machines",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ID + ".machines"))
                    .icon(() -> new ItemStack(IndustryRegistry.ATOMIC_ASSEMBLER_ITEM.get()))
                    .displayItems((params, out) -> {
                        // Core Furnace Multiblock
                        out.accept(ModRegistry.CORE_FURNACE_ITEM.get());
                        out.accept(ModRegistry.CORE_FURNACE_CASING_ITEM.get());
                        out.accept(ModRegistry.FURNACE_INPUT_VALVE_ITEM.get());
                        out.accept(ModRegistry.FURNACE_OUTPUT_VALVE_ITEM.get());
                        out.accept(ModRegistry.FURNACE_HEAT_VENT_ITEM.get());
                        out.accept(ModRegistry.FURNACE_VOLCANO_ITEM.get());
                        out.accept(IndustryRegistry.FURNACE_CRUCIBLE_ITEM.get());

                        // Vacuum Press Multiblock
                        out.accept(AbyssRegistry.PRESS_CONTROLLER_ITEM.get());
                        out.accept(AbyssRegistry.PRESS_PEDESTAL_ITEM.get());
                        out.accept(AbyssRegistry.PRESS_BATTERY_ITEM.get());
                        out.accept(AbyssRegistry.PRESS_CASING_ITEM.get());
                        out.accept(IndustryRegistry.FLUX_CONVEYOR_ITEM.get());

                        // Stage 1-3 Machines & 4x4x4 Atomic Assembler
                        out.accept(IndustryRegistry.HAND_ROLLING_MILL_ITEM.get());
                        out.accept(IndustryRegistry.INDUCTION_ROLLING_MILL_ITEM.get());
                        out.accept(IndustryRegistry.FRAGMENTATOR_ITEM.get());
                        out.accept(IndustryRegistry.POLYMERIZER_ITEM.get());
                        out.accept(IndustryRegistry.BLUEPRINT_WORKBENCH_ITEM.get());
                        out.accept(IndustryRegistry.STRUCTURE_BUILDER_ITEM.get());
                        out.accept(IndustryRegistry.ATOMIC_ASSEMBLER_ITEM.get());
                        out.accept(IndustryRegistry.STEEL_MACHINE_FRAME_ITEM.get());
                        out.accept(IndustryRegistry.HEAVY_MACHINE_FRAME_ITEM.get());
                        out.accept(IndustryRegistry.TUNGSTEN_GLASS_ITEM.get());

                        // Stage 4: 7x7x7 Singularity Reactor
                        out.accept(IndustryRegistry.REACTOR_CONTROLLER_ITEM.get());
                        out.accept(IndustryRegistry.REACTOR_CASING_ITEM.get());
                        out.accept(IndustryRegistry.REACTOR_POWER_PORT_ITEM.get());
                        out.accept(IndustryRegistry.SINGULARITY_STABILIZER_ITEM.get());

                        // Stage A: Bucket-Wheel Rotary Excavator (5x4x7 -> 24x24 quarry)
                        out.accept(IndustryRegistry.EXCAVATOR_CONTROLLER_ITEM.get());
                        out.accept(IndustryRegistry.EXCAVATOR_CASING_ITEM.get());
                        out.accept(IndustryRegistry.EXCAVATOR_POWER_PORT_ITEM.get());
                        out.accept(IndustryRegistry.EXCAVATOR_OUTPUT_PORT_ITEM.get());
                        out.accept(IndustryRegistry.EXCAVATOR_FLUID_PUMP_ITEM.get());
                        out.accept(IndustryRegistry.EXCAVATOR_ORE_FILTER_ITEM.get());

                        // Mini-Addons (1/4 block)
                        out.accept(IndustryRegistry.ADDON_SPEED_ITEM.get());
                        out.accept(IndustryRegistry.ADDON_EFFICIENCY_ITEM.get());
                        out.accept(IndustryRegistry.ADDON_CAPACITY_ITEM.get());
                        out.accept(IndustryRegistry.ADDON_RESONANCE_ITEM.get());

                        // RF Generators, Cells & Cables
                        out.accept(IndustryRegistry.SOLAR_PANEL_ITEM.get());
                        out.accept(IndustryRegistry.INDUSTRIAL_SOLAR_ITEM.get());
                        out.accept(IndustryRegistry.HELIO_COLLECTOR_ITEM.get());
                        out.accept(IndustryRegistry.HELIO_CORE_ITEM.get());
                        out.accept(IndustryRegistry.STORM_GENERATOR_ITEM.get());
                        out.accept(IndustryRegistry.ABYSSAL_GENERATOR_ITEM.get());
                        out.accept(IndustryRegistry.THERMAL_TURBINE_ITEM.get());
                        out.accept(IndustryRegistry.STEEL_TURBINE_ROTOR.get());
                        out.accept(IndustryRegistry.CHROMENICKEL_TURBINE_ROTOR.get());
                        out.accept(IndustryRegistry.TUNGSTEN_COBALT_TURBINE_ROTOR.get());
                        out.accept(IndustryRegistry.STEEL_ENERGY_CELL_ITEM.get());
                        out.accept(IndustryRegistry.SUPERCONDUCTOR_ENERGY_CELL_ITEM.get());
                        out.accept(IndustryRegistry.SINGULARITY_ENERGY_CELL_ITEM.get());
                        out.accept(IndustryRegistry.INDUCTION_PAD_ITEM.get());
                        out.accept(IndustryRegistry.TELEPORT_ANCHOR_ITEM.get());
                        out.accept(IndustryRegistry.CUPROSILVER_CABLE_ITEM.get());
                        out.accept(IndustryRegistry.CHROMENICKEL_CABLE_ITEM.get());
                        out.accept(IndustryRegistry.SUPERCONDUCTOR_CABLE_ITEM.get());

                        // Blueprints & 3 Polymer Cartridges
                        out.accept(IndustryRegistry.BLANK_BLUEPRINT.get());
                        out.accept(IndustryRegistry.RED_BLANK_BLUEPRINT.get());
                        out.accept(IndustryRegistry.ASSEMBLY_BLUEPRINT.get());
                        out.accept(IndustryRegistry.REPLICATION_BLUEPRINT.get());
                        out.accept(IndustryRegistry.CARBON_POLYMER_CARTRIDGE.get());
                        out.accept(IndustryRegistry.FERRO_GEL_CARTRIDGE.get());
                        out.accept(IndustryRegistry.AETHER_RESIN_CARTRIDGE.get());

                        // Machine & High-Tech Components
                        out.accept(IndustryRegistry.COPPER_COIL.get());
                        out.accept(IndustryRegistry.CUPROSILVER_COIL.get());
                        out.accept(IndustryRegistry.ENERGY_CAPACITOR.get());
                        out.accept(IndustryRegistry.ELECTRIC_MOTOR.get());
                        out.accept(IndustryRegistry.SERVO_ACTUATOR.get());
                        out.accept(IndustryRegistry.INDUSTRIAL_CIRCUIT.get());
                        out.accept(IndustryRegistry.ROBOTIC_ARM.get());
                        out.accept(IndustryRegistry.NANOCARBON_MESH.get());
                        out.accept(IndustryRegistry.CARBON_COMPOSITE.get());
                        out.accept(ModRegistry.RIFT_MICROCHIP.get());
                        out.accept(ModRegistry.VOID_ALLOY_PLATE.get());
                        out.accept(IndustryRegistry.QUANTUM_MATRIX.get());
                        out.accept(ModRegistry.SINGULARITY_CORE.get());
                    })
                    .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> METALLURGY = TABS.register("metallurgy",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ID + ".metallurgy"))
                    .icon(() -> new ItemStack(IndustryRegistry.INGOTS.get("tungsten").get()))
                    .displayItems((params, out) -> {
                        // Chrome & Eternal
                        out.accept(AbyssRegistry.CHROMITE_ORE_ITEM.get());
                        out.accept(AbyssRegistry.DEEPSLATE_CHROMITE_ORE_ITEM.get());
                        out.accept(AbyssRegistry.RAW_CHROMITE.get());
                        out.accept(IndustryRegistry.RAW_CHROMITE_BLOCK_ITEM.get());
                        out.accept(AbyssRegistry.CHROME_INGOT.get());
                        out.accept(IndustryRegistry.CHROME_NUGGET.get());
                        out.accept(IndustryRegistry.CHROME_DUST.get());
                        out.accept(IndustryRegistry.CHROME_PLATE.get());
                        out.accept(AbyssRegistry.CHROME_BLOCK_ITEM.get());

                        out.accept(ModRegistry.ETERNAL_INGOT.get());
                        out.accept(ModRegistry.ETERNAL_NUGGET.get());
                        out.accept(AbyssRegistry.ETERNAL_BLOCK_ITEM.get());
                        out.accept(ModRegistry.MINERAL_STICK.get());

                        // 4 New Ores (Silver, Nickel, Cobalt, Tungsten)
                        for (String m : IndustryRegistry.NEW_ORES) {
                            out.accept(IndustryRegistry.ORES.get(m).asItem());
                            out.accept(IndustryRegistry.DEEPSLATE_ORES.get(m).asItem());
                            out.accept(IndustryRegistry.RAW_ITEMS.get(m).get());
                            out.accept(IndustryRegistry.RAW_BLOCKS.get(m).asItem());
                            out.accept(IndustryRegistry.INGOTS.get(m).get());
                            out.accept(IndustryRegistry.NUGGETS.get(m).get());
                            out.accept(IndustryRegistry.DUSTS.get(m).get());
                            out.accept(IndustryRegistry.PLATES.get(m).get());
                            out.accept(IndustryRegistry.METAL_BLOCKS.get(m).asItem());
                        }

                        // Vanilla Powders, Plates & Carbon
                        out.accept(IndustryRegistry.IRON_DUST.get());
                        out.accept(IndustryRegistry.IRON_PLATE.get());
                        out.accept(IndustryRegistry.COPPER_DUST.get());
                        out.accept(IndustryRegistry.COPPER_PLATE.get());
                        out.accept(IndustryRegistry.GOLD_DUST.get());
                        out.accept(IndustryRegistry.GOLD_PLATE.get());
                        out.accept(IndustryRegistry.COAL_DUST.get());
                        out.accept(IndustryRegistry.QUARTZ_DUST.get());
                        out.accept(IndustryRegistry.GRAPHITE.get());
                        out.accept(IndustryRegistry.GRAPHITE_BLOCK_ITEM.get());
                        out.accept(IndustryRegistry.GRAPHENE.get());
                        out.accept(IndustryRegistry.GRAPHENE_BLOCK_ITEM.get());
                        out.accept(IndustryRegistry.COAL_TAR.get());
                        out.accept(IndustryRegistry.CARBON_FIBER.get());
                        out.accept(IndustryRegistry.CARBON_FABRIC.get());
                        out.accept(IndustryRegistry.DENSE_STEEL_PLATE.get());
                        out.accept(IndustryRegistry.DENSE_CHROMENICKEL_PLATE.get());
                        out.accept(IndustryRegistry.DENSE_COBALT_PLATE.get());
                        out.accept(IndustryRegistry.DENSE_TUNGSTEN_PLATE.get());
                        out.accept(IndustryRegistry.DENSE_TUNGSTEN_CARBIDE_PLATE.get());

                        // 7 Industrial Alloys
                        for (String a : IndustryRegistry.ALLOYS) {
                            out.accept(IndustryRegistry.ALLOY_INGOTS.get(a).get());
                            out.accept(IndustryRegistry.ALLOY_NUGGETS.get(a).get());
                            out.accept(IndustryRegistry.ALLOY_DUSTS.get(a).get());
                            out.accept(IndustryRegistry.ALLOY_PLATES.get(a).get());
                            out.accept(IndustryRegistry.ALLOY_BLOCKS.get(a).asItem());
                        }
                    })
                    .build());

    public static void register(IEventBus bus) {
        TABS.register(bus);
    }

    private ModCreativeTabs() {}
}
