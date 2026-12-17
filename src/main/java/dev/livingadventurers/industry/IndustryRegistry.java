package dev.livingadventurers.industry;

import dev.livingadventurers.LivingAdventurers;
import com.mojang.serialization.Codec;
import dev.livingadventurers.furnace.FurnacePartBlock;
import dev.livingadventurers.industry.energy.AbyssalGeneratorBlock;
import dev.livingadventurers.industry.energy.AbyssalGeneratorBlockEntity;
import dev.livingadventurers.industry.energy.AbyssalGeneratorMenu;
import dev.livingadventurers.industry.energy.EnergyBlockItem;
import dev.livingadventurers.industry.energy.EnergyCableBlock;
import dev.livingadventurers.industry.energy.EnergyCableBlockEntity;
import dev.livingadventurers.industry.energy.EnergyCableTier;
import dev.livingadventurers.industry.energy.EnergyCellBlock;
import dev.livingadventurers.industry.energy.EnergyCellBlockEntity;
import dev.livingadventurers.industry.energy.EnergyMachineMenu;
import dev.livingadventurers.industry.energy.IndustrialWrenchItem;
import dev.livingadventurers.industry.energy.IndustryCapabilities;
import dev.livingadventurers.industry.energy.SolarPanelBlock;
import dev.livingadventurers.industry.energy.SolarPanelBlockEntity;
import dev.livingadventurers.industry.energy.StormGeneratorBlock;
import dev.livingadventurers.industry.energy.StormGeneratorBlockEntity;
import dev.livingadventurers.industry.energy.ThermalTurbineBlock;
import dev.livingadventurers.industry.energy.ThermalTurbineBlockEntity;
import dev.livingadventurers.industry.machine.AddonType;
import dev.livingadventurers.industry.machine.AtomicAssemblerBlock;
import dev.livingadventurers.industry.machine.AtomicAssemblerBlockEntity;
import dev.livingadventurers.industry.machine.AtomicAssemblerMenu;
import dev.livingadventurers.industry.machine.AtomicAssemblyRecipe;
import dev.livingadventurers.industry.machine.BlueprintItem;
import dev.livingadventurers.industry.machine.BlueprintWorkbenchBlock;
import dev.livingadventurers.industry.machine.BlueprintWorkbenchMenu;
import dev.livingadventurers.industry.machine.FragmentatorBlock;
import dev.livingadventurers.industry.machine.FragmentatorBlockEntity;
import dev.livingadventurers.industry.machine.FragmentatorMenu;
import dev.livingadventurers.industry.machine.FragmentingRecipe;
import dev.livingadventurers.industry.machine.HeavyMachineFrameBlock;
import dev.livingadventurers.industry.machine.SteelMachineFrameBlock;
import dev.livingadventurers.industry.machine.InductionMillBlock;
import dev.livingadventurers.industry.machine.InductionMillBlockEntity;
import dev.livingadventurers.industry.machine.InductionMillMenu;
import dev.livingadventurers.industry.machine.InductionPadBlock;
import dev.livingadventurers.industry.machine.InductionPadBlockEntity;
import dev.livingadventurers.industry.machine.MachineAddonBlock;
import dev.livingadventurers.industry.machine.PolymerCartridgeItem;
import dev.livingadventurers.industry.machine.PolymerType;
import dev.livingadventurers.industry.machine.PolymerizerBlock;
import dev.livingadventurers.industry.machine.PolymerizerBlockEntity;
import dev.livingadventurers.industry.machine.PolymerizerMenu;
import dev.livingadventurers.industry.machine.PolymerizingRecipe;
import dev.livingadventurers.industry.machine.ReplicationRecipe;
import dev.livingadventurers.industry.machine.TungstenGlassBlock;
import dev.livingadventurers.industry.reactor.ReactorControllerBlock;
import dev.livingadventurers.industry.reactor.ReactorControllerBlockEntity;
import dev.livingadventurers.industry.reactor.ReactorControllerMenu;
import dev.livingadventurers.industry.reactor.ReactorPowerPortBlock;
import dev.livingadventurers.industry.reactor.ReactorPowerPortBlockEntity;
import dev.livingadventurers.industry.reactor.SingularityStabilizerBlock;
import dev.livingadventurers.industry.gear.GearEvents;
import dev.livingadventurers.industry.gear.HunterExosuitItem;
import dev.livingadventurers.industry.energy.HelioCollectorBlock;
import dev.livingadventurers.industry.energy.HelioCoreBlock;
import dev.livingadventurers.industry.energy.HelioCoreBlockEntity;
import dev.livingadventurers.industry.energy.IndustrialSolarBlock;
import dev.livingadventurers.industry.energy.IndustrialSolarBlockEntity;
import dev.livingadventurers.industry.builder.StructureBuilderBlock;
import dev.livingadventurers.industry.builder.StructureBuilderBlockEntity;
import dev.livingadventurers.industry.builder.StructureBuilderMenu;
import dev.livingadventurers.industry.energy.ThermalTurbineMenu;
import dev.livingadventurers.industry.excavator.ExcavatorCasingBlock;
import dev.livingadventurers.industry.excavator.ExcavatorModuleBlock;
import dev.livingadventurers.industry.excavator.ExcavatorOutputPortBlock;
import dev.livingadventurers.industry.excavator.ExcavatorOutputPortBlockEntity;
import dev.livingadventurers.industry.excavator.ExcavatorPowerPortBlock;
import dev.livingadventurers.industry.excavator.ExcavatorPowerPortBlockEntity;
import dev.livingadventurers.industry.excavator.RotaryExcavatorBlock;
import dev.livingadventurers.industry.excavator.RotaryExcavatorBlockEntity;
import dev.livingadventurers.industry.excavator.RotaryExcavatorMenu;
import dev.livingadventurers.industry.energy.TurbineRotorItem;
import dev.livingadventurers.industry.gear.HunterJetpackItem;
import dev.livingadventurers.industry.gear.SingularityJetpackItem;
import dev.livingadventurers.industry.gear.IndustryNetwork;
import dev.livingadventurers.industry.gear.VoidDrillItem;
import dev.livingadventurers.industry.reactor.SingularityStabilizerBlockEntity;
import dev.livingadventurers.industry.teleport.PortalManipulatorItem;
import dev.livingadventurers.industry.teleport.PortalManipulatorMenu;
import dev.livingadventurers.industry.teleport.RiftPortalEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import dev.livingadventurers.industry.teleport.TeleportAnchorBlock;
import dev.livingadventurers.industry.teleport.TeleportAnchorBlockEntity;
import dev.livingadventurers.industry.teleport.TeleportAnchorMenu;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Industrial Stage 1 registry: 4 new ores (silver, nickel, cobalt, tungsten), chrome additions,
 * vanilla dusts/plates, steel blend, 7 industrial alloys, Smithing Hammer, Hand Rolling Mill,
 * Furnace Crucible, and 4 custom datapack recipe types.
 */
public final class IndustryRegistry {
    private static final String ID = LivingAdventurers.MOD_ID;

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, ID);
    private static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);

    private static DeferredHolder<SoundEvent, SoundEvent> registerSound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(LivingAdventurers.id(name)));
    }

    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_JETPACK_TAKEOFF = registerSound("industry.jetpack.takeoff");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_JETPACK_THRUST  = registerSound("industry.jetpack.thrust");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_JETPACK_LANDING = registerSound("industry.jetpack.landing");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_DRILL_IDLE      = registerSound("industry.drill.idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_DRILL_MINE      = registerSound("industry.drill.mine");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUND_EXCAVATOR_WORK  = registerSound("industry.excavator.work");

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> JETPACK_HOVER =
            DATA_COMPONENTS.register("jetpack_hover", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> DRILL_MODE =
            DATA_COMPONENTS.register("drill_mode", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> BOUND_ANCHOR_POS =
            DATA_COMPONENTS.register("bound_anchor_pos", () -> DataComponentType.<BlockPos>builder()
                    .persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> BOUND_ANCHOR_DIM =
            DATA_COMPONENTS.register("bound_anchor_dim", () -> DataComponentType.<ResourceLocation>builder()
                    .persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> BOUND_ANCHOR_NAME =
            DATA_COMPONENTS.register("bound_anchor_name", () -> DataComponentType.<String>builder()
                    .persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build());

    public static final DeferredHolder<EntityType<?>, EntityType<RiftPortalEntity>> RIFT_PORTAL =
            ENTITIES.register("rift_portal", () -> EntityType.Builder.<RiftPortalEntity>of(RiftPortalEntity::new, MobCategory.MISC)
                    .fireImmune().sized(1.3F, 2.3F).clientTrackingRange(10).updateInterval(2).build(ID + ":rift_portal"));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SINGULARITY_JETPACK_MATERIAL = ARMOR_MATERIALS.register(
            "singularity_jetpack", () -> new ArmorMaterial(Map.of(ArmorItem.Type.CHESTPLATE, 8), 24,
                    SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.EMPTY,
                    List.of(new ArmorMaterial.Layer(LivingAdventurers.id("singularity_jetpack"))), 4.0F, 0.15F));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> HUNTER_JETPACK_MATERIAL = ARMOR_MATERIALS.register(
            "hunter_jetpack", () -> new ArmorMaterial(Map.of(ArmorItem.Type.CHESTPLATE, 6), 15,
                    SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.EMPTY,
                    List.of(new ArmorMaterial.Layer(LivingAdventurers.id("hunter_jetpack"))), 2.0F, 0.05F));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> HUNTER_EXO_MATERIAL = ARMOR_MATERIALS.register(
            "hunter_exo", () -> new ArmorMaterial(Map.of(
                    ArmorItem.Type.BOOTS, 4, ArmorItem.Type.LEGGINGS, 7, ArmorItem.Type.CHESTPLATE, 10,
                    ArmorItem.Type.HELMET, 4, ArmorItem.Type.BODY, 14), 22,
                    SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.EMPTY,
                    List.of(new ArmorMaterial.Layer(LivingAdventurers.id("hunter_exo"))), 5.0F, 0.25F));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STORED_ENERGY =
            DATA_COMPONENTS.register("stored_energy", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SAVED_SIDES =
            DATA_COMPONENTS.register("saved_sides", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> BLUEPRINT_RECIPE =
            DATA_COMPONENTS.register("blueprint_recipe", () -> DataComponentType.<ResourceLocation>builder()
                    .persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> BLUEPRINT_LABEL =
            DATA_COMPONENTS.register("blueprint_label", () -> DataComponentType.<String>builder()
                    .persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build());

    public static final String[] NEW_ORES = {"silver", "nickel", "cobalt", "tungsten"};
    public static final String[] ALLOYS = {
            "steel", "cuprosilver", "chromenickel_steel", "high_entropy_alloy",
            "tungsten_carbide", "cermet", "tungsten_copper"
    };

    private static BlockBehaviour.Properties oreProps(float hardness, SoundType sound, int light) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(hardness, 3.0F)
                .requiresCorrectToolForDrops().lightLevel(s -> light).sound(sound);
    }

    private static BlockBehaviour.Properties metalProps(float hardness, float resistance) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(hardness, resistance)
                .requiresCorrectToolForDrops().sound(SoundType.METAL);
    }

    private static BlockBehaviour.Properties rawBlockProps(float hardness) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(hardness, 6.0F)
                .requiresCorrectToolForDrops().sound(SoundType.STONE);
    }

    // ---- 4 new ore families: silver, nickel, cobalt, tungsten ----
    public static final Map<String, DeferredBlock<DropExperienceBlock>> ORES = new LinkedHashMap<>();
    public static final Map<String, DeferredBlock<DropExperienceBlock>> DEEPSLATE_ORES = new LinkedHashMap<>();
    public static final Map<String, DeferredBlock<Block>> RAW_BLOCKS = new LinkedHashMap<>();
    public static final Map<String, DeferredBlock<Block>> METAL_BLOCKS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> RAW_ITEMS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> INGOTS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> NUGGETS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> DUSTS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> PLATES = new LinkedHashMap<>();

    static {
        for (String name : NEW_ORES) {
            boolean highTier = name.equals("cobalt") || name.equals("tungsten");
            int light = name.equals("cobalt") ? 3 : name.equals("tungsten") ? 2 : 0;
            float stoneH = highTier ? 4.5F : 3.2F;
            float deepH = highTier ? 6.0F : 4.5F;
            Rarity rarity = name.equals("tungsten") ? Rarity.RARE : highTier ? Rarity.UNCOMMON : Rarity.COMMON;

            DeferredBlock<DropExperienceBlock> ore = BLOCKS.registerBlock(name + "_ore",
                    p -> new DropExperienceBlock(UniformInt.of(highTier ? 2 : 1, highTier ? 5 : 3), p),
                    oreProps(stoneH, SoundType.STONE, light));
            DeferredBlock<DropExperienceBlock> deep = BLOCKS.registerBlock("deepslate_" + name + "_ore",
                    p -> new DropExperienceBlock(UniformInt.of(highTier ? 2 : 1, highTier ? 5 : 3), p),
                    oreProps(deepH, SoundType.DEEPSLATE, light));
            DeferredBlock<Block> rawBlock = BLOCKS.registerBlock("raw_" + name + "_block", Block::new, rawBlockProps(5.0F));
            DeferredBlock<Block> block = BLOCKS.registerBlock(name + "_block", Block::new, metalProps(highTier ? 6.0F : 5.0F, highTier ? 8.0F : 6.0F));

            ORES.put(name, ore);
            DEEPSLATE_ORES.put(name, deep);
            RAW_BLOCKS.put(name, rawBlock);
            METAL_BLOCKS.put(name, block);

            ITEMS.registerSimpleBlockItem(ore, new Item.Properties().rarity(rarity));
            ITEMS.registerSimpleBlockItem(deep, new Item.Properties().rarity(rarity));
            ITEMS.registerSimpleBlockItem(rawBlock, new Item.Properties().rarity(rarity));
            ITEMS.registerSimpleBlockItem(block, new Item.Properties().rarity(rarity));

            RAW_ITEMS.put(name, ITEMS.register("raw_" + name, () -> new Item(new Item.Properties().rarity(rarity))));
            INGOTS.put(name, ITEMS.register(name + "_ingot", () -> new Item(highTier ? new Item.Properties().rarity(rarity).fireResistant() : new Item.Properties().rarity(rarity))));
            NUGGETS.put(name, ITEMS.register(name + "_nugget", () -> new Item(new Item.Properties().rarity(rarity))));
            DUSTS.put(name, ITEMS.register(name + "_dust", () -> new Item(new Item.Properties().rarity(rarity))));
            PLATES.put(name, ITEMS.register(name + "_plate", () -> new Item(highTier ? new Item.Properties().rarity(rarity).fireResistant() : new Item.Properties().rarity(rarity))));
        }
    }

    // ---- chrome additions (ores/raw/ingot/block already live in AbyssRegistry) ----
    public static final DeferredBlock<Block> RAW_CHROMITE_BLOCK = BLOCKS.registerBlock("raw_chromite_block", Block::new, rawBlockProps(5.0F));
    public static final DeferredItem<BlockItem> RAW_CHROMITE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(RAW_CHROMITE_BLOCK, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> CHROME_NUGGET = ITEMS.register("chrome_nugget", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> CHROME_DUST = ITEMS.register("chrome_dust", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> CHROME_PLATE = ITEMS.register("chrome_plate", () -> new Item(new Item.Properties()));

    // ---- vanilla metal powders, plates, and early steel blend ----
    public static final DeferredItem<Item> IRON_DUST = ITEMS.register("iron_dust", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> IRON_PLATE = ITEMS.register("iron_plate", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> COPPER_DUST = ITEMS.register("copper_dust", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> COPPER_PLATE = ITEMS.register("copper_plate", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> GOLD_DUST = ITEMS.register("gold_dust", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> GOLD_PLATE = ITEMS.register("gold_plate", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> COAL_DUST = ITEMS.register("coal_dust", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> QUARTZ_DUST = ITEMS.register("quartz_dust", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> STEEL_BLEND = ITEMS.register("steel_blend", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> GRAPHITE = ITEMS.register("graphite", () -> new Item(new Item.Properties()));

    // ---- 7 industrial alloys ----
    public static final Map<String, DeferredBlock<Block>> ALLOY_BLOCKS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> ALLOY_INGOTS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> ALLOY_NUGGETS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> ALLOY_DUSTS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> ALLOY_PLATES = new LinkedHashMap<>();

    static {
        for (String name : ALLOYS) {
            boolean ultra = name.equals("high_entropy_alloy") || name.equals("tungsten_carbide")
                    || name.equals("cermet") || name.equals("tungsten_copper");
            Rarity rarity = name.equals("high_entropy_alloy") ? Rarity.EPIC : ultra ? Rarity.RARE : Rarity.UNCOMMON;
            DeferredBlock<Block> block = BLOCKS.registerBlock(name + "_block", Block::new,
                    metalProps(ultra ? 7.0F : 5.5F, ultra ? 12.0F : 8.0F));
            ALLOY_BLOCKS.put(name, block);
            ITEMS.registerSimpleBlockItem(block, ultra ? new Item.Properties().rarity(rarity).fireResistant() : new Item.Properties().rarity(rarity));
            ALLOY_INGOTS.put(name, ITEMS.register(name + "_ingot",
                    () -> new Item(ultra ? new Item.Properties().rarity(rarity).fireResistant() : new Item.Properties().rarity(rarity))));
            ALLOY_NUGGETS.put(name, ITEMS.register(name + "_nugget", () -> new Item(new Item.Properties().rarity(rarity))));
            ALLOY_DUSTS.put(name, ITEMS.register(name + "_dust", () -> new Item(new Item.Properties().rarity(rarity))));
            ALLOY_PLATES.put(name, ITEMS.register(name + "_plate",
                    () -> new Item(ultra ? new Item.Properties().rarity(rarity).fireResistant() : new Item.Properties().rarity(rarity))));
        }
    }

    // ---- Stage 1 tools & blocks ----
    public static final DeferredItem<SmithingHammerItem> SMITHING_HAMMER = ITEMS.register("smithing_hammer",
            () -> new SmithingHammerItem(new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final DeferredBlock<HandRollingMillBlock> HAND_ROLLING_MILL = BLOCKS.registerBlock("hand_rolling_mill",
            HandRollingMillBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.5F, 6.0F)
                    .requiresCorrectToolForDrops().noOcclusion().sound(SoundType.METAL));
    public static final DeferredItem<BlockItem> HAND_ROLLING_MILL_ITEM = ITEMS.registerSimpleBlockItem(HAND_ROLLING_MILL,
            new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HandRollingMillBlockEntity>> HAND_ROLLING_MILL_BE =
            BLOCK_ENTITIES.register("hand_rolling_mill", () -> BlockEntityType.Builder
                    .of(HandRollingMillBlockEntity::new, HAND_ROLLING_MILL.get()).build(null));

    /** Installed in the inner center (y = 1) of the Core Furnace to switch it into 2x2 alloy crucible mode. */
    public static final DeferredBlock<FurnacePartBlock> FURNACE_CRUCIBLE = BLOCKS.registerBlock("furnace_crucible",
            FurnacePartBlock::new, BlockBehaviour.Properties.of().strength(5.0F, 8.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(s -> 6));
    public static final DeferredItem<BlockItem> FURNACE_CRUCIBLE_ITEM = ITEMS.registerSimpleBlockItem(FURNACE_CRUCIBLE,
            new Item.Properties().rarity(Rarity.RARE));

    /** Placed at the center between the 4 Abyssal Flux cells (y = 3) of the Vacuum Press to enable stack batch crafting. */
    public static final DeferredBlock<dev.livingadventurers.abyss.PressPartBlock> FLUX_CONVEYOR = BLOCKS.registerBlock("flux_conveyor",
            dev.livingadventurers.abyss.PressPartBlock::new,
            metalProps(5.5F, 8.0F).noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(s -> 6));
    public static final DeferredItem<BlockItem> FLUX_CONVEYOR_ITEM = ITEMS.registerSimpleBlockItem(FLUX_CONVEYOR,
            new Item.Properties().rarity(Rarity.RARE));

    // ---- Stage 2: Electrical Components & Wrench ----
    public static final DeferredItem<Item> COPPER_COIL = ITEMS.register("copper_coil",
            () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> CUPROSILVER_COIL = ITEMS.register("cuprosilver_coil",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> ENERGY_CAPACITOR = ITEMS.register("energy_capacitor",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredBlock<SteelMachineFrameBlock> STEEL_MACHINE_FRAME = BLOCKS.registerBlock("steel_machine_frame",
            SteelMachineFrameBlock::new, metalProps(5.0F, 8.0F).noOcclusion());
    public static final DeferredItem<BlockItem> STEEL_MACHINE_FRAME_ITEM = ITEMS.registerSimpleBlockItem(
            STEEL_MACHINE_FRAME, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<IndustrialWrenchItem> INDUSTRIAL_WRENCH = ITEMS.register("industrial_wrench",
            () -> new IndustrialWrenchItem(new Item.Properties().rarity(Rarity.UNCOMMON)));

    // ---- Stage 2: 3 Tiers of RF Energy Cables ----
    private static BlockBehaviour.Properties cableProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0F, 4.0F)
                .requiresCorrectToolForDrops().noOcclusion().sound(SoundType.METAL);
    }

    public static final DeferredBlock<EnergyCableBlock> CUPROSILVER_CABLE = BLOCKS.registerBlock("cuprosilver_cable",
            p -> new EnergyCableBlock(EnergyCableTier.CUPROSILVER, p), cableProps());
    public static final DeferredBlock<EnergyCableBlock> CHROMENICKEL_CABLE = BLOCKS.registerBlock("chromenickel_cable",
            p -> new EnergyCableBlock(EnergyCableTier.CHROMENICKEL, p), cableProps());
    public static final DeferredBlock<EnergyCableBlock> SUPERCONDUCTOR_CABLE = BLOCKS.registerBlock("superconductor_cable",
            p -> new EnergyCableBlock(EnergyCableTier.SUPERCONDUCTOR, p), cableProps().lightLevel(s -> 4));

    public static final DeferredItem<EnergyBlockItem> CUPROSILVER_CABLE_ITEM = ITEMS.register("cuprosilver_cable",
            () -> new EnergyBlockItem(CUPROSILVER_CABLE.get(), new Item.Properties(), 0, "tooltip.livingadventurers.cable.cuprosilver"));
    public static final DeferredItem<EnergyBlockItem> CHROMENICKEL_CABLE_ITEM = ITEMS.register("chromenickel_cable",
            () -> new EnergyBlockItem(CHROMENICKEL_CABLE.get(), new Item.Properties().rarity(Rarity.UNCOMMON), 0, "tooltip.livingadventurers.cable.chromenickel"));
    public static final DeferredItem<EnergyBlockItem> SUPERCONDUCTOR_CABLE_ITEM = ITEMS.register("superconductor_cable",
            () -> new EnergyBlockItem(SUPERCONDUCTOR_CABLE.get(), new Item.Properties().rarity(Rarity.RARE), 0, "tooltip.livingadventurers.cable.superconductor"));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnergyCableBlockEntity>> ENERGY_CABLE_BE =
            BLOCK_ENTITIES.register("energy_cable", () -> BlockEntityType.Builder.of(EnergyCableBlockEntity::new,
                    CUPROSILVER_CABLE.get(), CHROMENICKEL_CABLE.get(), SUPERCONDUCTOR_CABLE.get()).build(null));

    // ---- Stage 2: 4 RF Generators ----
    public static final DeferredBlock<SolarPanelBlock> SOLAR_PANEL = BLOCKS.registerBlock("solar_panel",
            SolarPanelBlock::new, metalProps(3.5F, 5.0F).noOcclusion());
    public static final DeferredItem<EnergyBlockItem> SOLAR_PANEL_ITEM = ITEMS.register("solar_panel",
            () -> new EnergyBlockItem(SOLAR_PANEL.get(), new Item.Properties().rarity(Rarity.UNCOMMON),
                    SolarPanelBlockEntity.CAPACITY, "tooltip.livingadventurers.gen.solar"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL_BE =
            BLOCK_ENTITIES.register("solar_panel", () -> BlockEntityType.Builder.of(SolarPanelBlockEntity::new, SOLAR_PANEL.get()).build(null));

    public static final DeferredBlock<StormGeneratorBlock> STORM_GENERATOR = BLOCKS.registerBlock("storm_generator",
            StormGeneratorBlock::new, metalProps(5.0F, 8.0F).noOcclusion().lightLevel(s -> 5));
    public static final DeferredItem<EnergyBlockItem> STORM_GENERATOR_ITEM = ITEMS.register("storm_generator",
            () -> new EnergyBlockItem(STORM_GENERATOR.get(), new Item.Properties().rarity(Rarity.RARE),
                    StormGeneratorBlockEntity.CAPACITY, "tooltip.livingadventurers.gen.storm"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StormGeneratorBlockEntity>> STORM_GENERATOR_BE =
            BLOCK_ENTITIES.register("storm_generator", () -> BlockEntityType.Builder.of(StormGeneratorBlockEntity::new, STORM_GENERATOR.get()).build(null));

    public static final DeferredBlock<AbyssalGeneratorBlock> ABYSSAL_GENERATOR = BLOCKS.registerBlock("abyssal_generator",
            AbyssalGeneratorBlock::new, metalProps(5.5F, 9.0F).lightLevel(s -> s.getValue(AbyssalGeneratorBlock.LIT) ? 12 : 0));
    public static final DeferredItem<EnergyBlockItem> ABYSSAL_GENERATOR_ITEM = ITEMS.register("abyssal_generator",
            () -> new EnergyBlockItem(ABYSSAL_GENERATOR.get(), new Item.Properties().rarity(Rarity.RARE),
                    AbyssalGeneratorBlockEntity.CAPACITY, "tooltip.livingadventurers.gen.abyssal"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AbyssalGeneratorBlockEntity>> ABYSSAL_GENERATOR_BE =
            BLOCK_ENTITIES.register("abyssal_generator", () -> BlockEntityType.Builder.of(AbyssalGeneratorBlockEntity::new, ABYSSAL_GENERATOR.get()).build(null));

    public static final DeferredBlock<ThermalTurbineBlock> THERMAL_TURBINE = BLOCKS.registerBlock("thermal_turbine",
            ThermalTurbineBlock::new, metalProps(5.5F, 10.0F).noOcclusion());
    public static final DeferredItem<EnergyBlockItem> THERMAL_TURBINE_ITEM = ITEMS.register("thermal_turbine",
            () -> new EnergyBlockItem(THERMAL_TURBINE.get(), new Item.Properties().rarity(Rarity.EPIC),
                    ThermalTurbineBlockEntity.CAPACITY, "tooltip.livingadventurers.gen.turbine"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThermalTurbineBlockEntity>> THERMAL_TURBINE_BE =
            BLOCK_ENTITIES.register("thermal_turbine", () -> BlockEntityType.Builder.of(ThermalTurbineBlockEntity::new, THERMAL_TURBINE.get()).build(null));

    // ---- Stage 2: 2 Tiers of RF Energy Cells ----
    public static final DeferredBlock<EnergyCellBlock> STEEL_ENERGY_CELL = BLOCKS.registerBlock("steel_energy_cell",
            p -> new EnergyCellBlock(EnergyCellBlock.Tier.STEEL, p),
            metalProps(5.0F, 8.0F).lightLevel(s -> s.getValue(EnergyCellBlock.CHARGE_LEVEL) * 2));
    public static final DeferredItem<EnergyBlockItem> STEEL_ENERGY_CELL_ITEM = ITEMS.register("steel_energy_cell",
            () -> new EnergyBlockItem(STEEL_ENERGY_CELL.get(), new Item.Properties().rarity(Rarity.UNCOMMON),
                    EnergyCellBlock.Tier.STEEL.capacity(), "tooltip.livingadventurers.cell.steel"));

    public static final DeferredBlock<EnergyCellBlock> SUPERCONDUCTOR_ENERGY_CELL = BLOCKS.registerBlock("superconductor_energy_cell",
            p -> new EnergyCellBlock(EnergyCellBlock.Tier.SUPERCONDUCTOR, p),
            metalProps(7.0F, 14.0F).lightLevel(s -> 3 + s.getValue(EnergyCellBlock.CHARGE_LEVEL) * 3));
    public static final DeferredItem<EnergyBlockItem> SUPERCONDUCTOR_ENERGY_CELL_ITEM = ITEMS.register("superconductor_energy_cell",
            () -> new EnergyBlockItem(SUPERCONDUCTOR_ENERGY_CELL.get(), new Item.Properties().rarity(Rarity.EPIC).fireResistant(),
                    EnergyCellBlock.Tier.SUPERCONDUCTOR.capacity(), "tooltip.livingadventurers.cell.superconductor"));

    public static final DeferredBlock<EnergyCellBlock> SINGULARITY_ENERGY_CELL = BLOCKS.registerBlock("singularity_energy_cell",
            p -> new EnergyCellBlock(EnergyCellBlock.Tier.SINGULARITY, p),
            metalProps(8.5F, 20.0F).lightLevel(s -> 5 + s.getValue(EnergyCellBlock.CHARGE_LEVEL) * 2));
    public static final DeferredItem<EnergyBlockItem> SINGULARITY_ENERGY_CELL_ITEM = ITEMS.register("singularity_energy_cell",
            () -> new EnergyBlockItem(SINGULARITY_ENERGY_CELL.get(), new Item.Properties().rarity(Rarity.EPIC).fireResistant(),
                    EnergyCellBlock.Tier.SINGULARITY.capacity(), "tooltip.livingadventurers.cell.singularity"));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnergyCellBlockEntity>> ENERGY_CELL_BE =
            BLOCK_ENTITIES.register("energy_cell", () -> BlockEntityType.Builder.of(EnergyCellBlockEntity::new,
                    STEEL_ENERGY_CELL.get(), SUPERCONDUCTOR_ENERGY_CELL.get(), SINGULARITY_ENERGY_CELL.get()).build(null));

    // ---- Stage 2: Menus ----
    public static final DeferredHolder<MenuType<?>, MenuType<EnergyMachineMenu>> ENERGY_MACHINE_MENU =
            MENUS.register("energy_machine", () -> IMenuTypeExtension.create(EnergyMachineMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<ThermalTurbineMenu>> THERMAL_TURBINE_MENU =
            MENUS.register("thermal_turbine", () -> IMenuTypeExtension.create(ThermalTurbineMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<AbyssalGeneratorMenu>> ABYSSAL_GENERATOR_MENU =
            MENUS.register("abyssal_generator", () -> IMenuTypeExtension.create(AbyssalGeneratorMenu::new));

    // ---- Stage 3: High-Tech Components & Blueprints ----
    public static final DeferredItem<Item> ELECTRIC_MOTOR = ITEMS.register("electric_motor",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> SERVO_ACTUATOR = ITEMS.register("servo_actuator",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> INDUSTRIAL_CIRCUIT = ITEMS.register("industrial_circuit",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> ROBOTIC_ARM = ITEMS.register("robotic_arm",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> BLANK_BLUEPRINT = ITEMS.register("blank_blueprint",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> RED_BLANK_BLUEPRINT = ITEMS.register("red_blank_blueprint",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<BlueprintItem> ASSEMBLY_BLUEPRINT = ITEMS.register("assembly_blueprint",
            () -> new BlueprintItem(false, new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<BlueprintItem> REPLICATION_BLUEPRINT = ITEMS.register("replication_blueprint",
            () -> new BlueprintItem(true, new Item.Properties().rarity(Rarity.EPIC)));

    // ---- 3 Filament Polymers & Exclusive Atomic Assembler Components ----
    public static final DeferredItem<PolymerCartridgeItem> CARBON_POLYMER_CARTRIDGE = ITEMS.register("carbon_polymer_cartridge",
            () -> new PolymerCartridgeItem(PolymerType.CARBON, 100, new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<PolymerCartridgeItem> FERRO_GEL_CARTRIDGE = ITEMS.register("ferro_gel_cartridge",
            () -> new PolymerCartridgeItem(PolymerType.FERRO, 250, new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<PolymerCartridgeItem> AETHER_RESIN_CARTRIDGE = ITEMS.register("aether_resin_cartridge",
            () -> new PolymerCartridgeItem(PolymerType.AETHER, 50, new Item.Properties().rarity(Rarity.EPIC)));

    public static final DeferredItem<Item> NANOCARBON_MESH = ITEMS.register("nanocarbon_mesh",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE).fireResistant()));
    public static final DeferredItem<Item> QUANTUM_MATRIX = ITEMS.register("quantum_matrix",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()) {
                @Override public boolean isFoil(ItemStack stack) { return true; }
            });

    // ---- Stage 3: Physical Back-Face Machine Addons ----
    private static BlockBehaviour.Properties addonProps() {
        return metalProps(4.0F, 6.0F).noOcclusion().lightLevel(s -> 5);
    }

    public static final DeferredBlock<MachineAddonBlock> ADDON_SPEED = BLOCKS.registerBlock("addon_speed",
            p -> new MachineAddonBlock(AddonType.SPEED, p), addonProps());
    public static final DeferredBlock<MachineAddonBlock> ADDON_EFFICIENCY = BLOCKS.registerBlock("addon_efficiency",
            p -> new MachineAddonBlock(AddonType.EFFICIENCY, p), addonProps());
    public static final DeferredBlock<MachineAddonBlock> ADDON_CAPACITY = BLOCKS.registerBlock("addon_capacity",
            p -> new MachineAddonBlock(AddonType.CAPACITY, p), addonProps());
    public static final DeferredBlock<MachineAddonBlock> ADDON_RESONANCE = BLOCKS.registerBlock("addon_resonance",
            p -> new MachineAddonBlock(AddonType.RESONANCE, p), addonProps());

    public static final DeferredItem<BlockItem> ADDON_SPEED_ITEM = ITEMS.registerSimpleBlockItem(ADDON_SPEED, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> ADDON_EFFICIENCY_ITEM = ITEMS.registerSimpleBlockItem(ADDON_EFFICIENCY, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> ADDON_CAPACITY_ITEM = ITEMS.registerSimpleBlockItem(ADDON_CAPACITY, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> ADDON_RESONANCE_ITEM = ITEMS.registerSimpleBlockItem(ADDON_RESONANCE, new Item.Properties().rarity(Rarity.EPIC));

    // ---- Stage 3: Automated RF Machines & 3x3x3 Atomic Assembler ----
    public static final DeferredBlock<HeavyMachineFrameBlock> HEAVY_MACHINE_FRAME = BLOCKS.registerBlock("heavy_machine_frame",
            HeavyMachineFrameBlock::new, metalProps(6.0F, 10.0F).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> HEAVY_MACHINE_FRAME_ITEM = ITEMS.registerSimpleBlockItem(
            HEAVY_MACHINE_FRAME, new Item.Properties().rarity(Rarity.RARE));

    public static final DeferredBlock<TungstenGlassBlock> TUNGSTEN_GLASS = BLOCKS.registerBlock("tungsten_glass",
            TungstenGlassBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0F, 12.0F)
                    .requiresCorrectToolForDrops().sound(SoundType.GLASS).noOcclusion().pushReaction(PushReaction.BLOCK)
                    .isValidSpawn((s, l, p, e) -> false).isRedstoneConductor((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    public static final DeferredItem<BlockItem> TUNGSTEN_GLASS_ITEM = ITEMS.registerSimpleBlockItem(
            TUNGSTEN_GLASS, new Item.Properties().rarity(Rarity.UNCOMMON));

    public static final DeferredBlock<PolymerizerBlock> POLYMERIZER = BLOCKS.registerBlock("polymerizer",
            PolymerizerBlock::new, metalProps(5.0F, 8.0F).noOcclusion().lightLevel(s -> 5));
    public static final DeferredItem<EnergyBlockItem> POLYMERIZER_ITEM = ITEMS.register("polymerizer",
            () -> new EnergyBlockItem(POLYMERIZER.get(), new Item.Properties().rarity(Rarity.RARE),
                    PolymerizerBlockEntity.BASE_CAPACITY, "tooltip.livingadventurers.machine.polymerizer"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PolymerizerBlockEntity>> POLYMERIZER_BE =
            BLOCK_ENTITIES.register("polymerizer", () -> BlockEntityType.Builder
                    .of(PolymerizerBlockEntity::new, POLYMERIZER.get()).build(null));

    public static final DeferredBlock<InductionMillBlock> INDUCTION_ROLLING_MILL = BLOCKS.registerBlock("induction_rolling_mill",
            InductionMillBlock::new, metalProps(5.0F, 8.0F).noOcclusion());
    public static final DeferredItem<EnergyBlockItem> INDUCTION_ROLLING_MILL_ITEM = ITEMS.register("induction_rolling_mill",
            () -> new EnergyBlockItem(INDUCTION_ROLLING_MILL.get(), new Item.Properties().rarity(Rarity.UNCOMMON),
                    InductionMillBlockEntity.BASE_CAPACITY, "tooltip.livingadventurers.machine.induction_mill"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InductionMillBlockEntity>> INDUCTION_MILL_BE =
            BLOCK_ENTITIES.register("induction_rolling_mill", () -> BlockEntityType.Builder
                    .of(InductionMillBlockEntity::new, INDUCTION_ROLLING_MILL.get()).build(null));

    public static final DeferredBlock<FragmentatorBlock> FRAGMENTATOR = BLOCKS.registerBlock("fragmentator",
            FragmentatorBlock::new, metalProps(5.5F, 9.0F).noOcclusion());
    public static final DeferredItem<EnergyBlockItem> FRAGMENTATOR_ITEM = ITEMS.register("fragmentator",
            () -> new EnergyBlockItem(FRAGMENTATOR.get(), new Item.Properties().rarity(Rarity.RARE),
                    FragmentatorBlockEntity.BASE_CAPACITY, "tooltip.livingadventurers.machine.fragmentator"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FragmentatorBlockEntity>> FRAGMENTATOR_BE =
            BLOCK_ENTITIES.register("fragmentator", () -> BlockEntityType.Builder
                    .of(FragmentatorBlockEntity::new, FRAGMENTATOR.get()).build(null));

    public static final DeferredBlock<BlueprintWorkbenchBlock> BLUEPRINT_WORKBENCH = BLOCKS.registerBlock("blueprint_workbench",
            BlueprintWorkbenchBlock::new, metalProps(4.0F, 6.0F).noOcclusion());
    public static final DeferredItem<BlockItem> BLUEPRINT_WORKBENCH_ITEM = ITEMS.registerSimpleBlockItem(
            BLUEPRINT_WORKBENCH, new Item.Properties().rarity(Rarity.UNCOMMON));

    public static final DeferredBlock<AtomicAssemblerBlock> ATOMIC_ASSEMBLER = BLOCKS.registerBlock("atomic_assembler",
            AtomicAssemblerBlock::new, metalProps(6.5F, 12.0F).noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(s -> 7));
    public static final DeferredItem<EnergyBlockItem> ATOMIC_ASSEMBLER_ITEM = ITEMS.register("atomic_assembler",
            () -> new EnergyBlockItem(ATOMIC_ASSEMBLER.get(), new Item.Properties().rarity(Rarity.EPIC),
                    AtomicAssemblerBlockEntity.BASE_CAPACITY, "tooltip.livingadventurers.machine.atomic_assembler"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AtomicAssemblerBlockEntity>> ATOMIC_ASSEMBLER_BE =
            BLOCK_ENTITIES.register("atomic_assembler", () -> BlockEntityType.Builder
                    .of(AtomicAssemblerBlockEntity::new, ATOMIC_ASSEMBLER.get()).build(null));

    // ---- Stage 3: Menus & Custom Recipe Types ----
    public static final DeferredHolder<MenuType<?>, MenuType<InductionMillMenu>> INDUCTION_MILL_MENU =
            MENUS.register("induction_rolling_mill", () -> IMenuTypeExtension.create(InductionMillMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<FragmentatorMenu>> FRAGMENTATOR_MENU =
            MENUS.register("fragmentator", () -> IMenuTypeExtension.create(FragmentatorMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<BlueprintWorkbenchMenu>> BLUEPRINT_WORKBENCH_MENU =
            MENUS.register("blueprint_workbench", () -> IMenuTypeExtension.create(BlueprintWorkbenchMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<AtomicAssemblerMenu>> ATOMIC_ASSEMBLER_MENU =
            MENUS.register("atomic_assembler", () -> IMenuTypeExtension.create(AtomicAssemblerMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<PolymerizerMenu>> POLYMERIZER_MENU =
            MENUS.register("polymerizer", () -> IMenuTypeExtension.create(PolymerizerMenu::new));

    public static final DeferredHolder<RecipeType<?>, RecipeType<FragmentingRecipe>> FRAGMENTING =
            RECIPE_TYPES.register("fragmenting", () -> RecipeType.simple(LivingAdventurers.id("fragmenting")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<FragmentingRecipe>> FRAGMENTING_SERIALIZER =
            RECIPE_SERIALIZERS.register("fragmenting", FragmentingRecipe.Serializer::new);

    public static final DeferredHolder<RecipeType<?>, RecipeType<AtomicAssemblyRecipe>> ATOMIC_ASSEMBLY =
            RECIPE_TYPES.register("atomic_assembly", () -> RecipeType.simple(LivingAdventurers.id("atomic_assembly")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<AtomicAssemblyRecipe>> ATOMIC_ASSEMBLY_SERIALIZER =
            RECIPE_SERIALIZERS.register("atomic_assembly", AtomicAssemblyRecipe.Serializer::new);
    public static final DeferredHolder<RecipeType<?>, RecipeType<ReplicationRecipe>> REPLICATION =
            RECIPE_TYPES.register("replication", () -> RecipeType.simple(LivingAdventurers.id("replication")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ReplicationRecipe>> REPLICATION_SERIALIZER =
            RECIPE_SERIALIZERS.register("replication", ReplicationRecipe.Serializer::new);
    public static final DeferredHolder<RecipeType<?>, RecipeType<PolymerizingRecipe>> POLYMERIZING =
            RECIPE_TYPES.register("polymerizing", () -> RecipeType.simple(LivingAdventurers.id("polymerizing")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<PolymerizingRecipe>> POLYMERIZING_SERIALIZER =
            RECIPE_SERIALIZERS.register("polymerizing", PolymerizingRecipe.Serializer::new);

    // ---- Stage 4: Endgame Materials (Graphite Block, Graphene, Carbon Composite) & 7x7x7 Singularity Reactor ----
    public static final DeferredBlock<Block> GRAPHITE_BLOCK = BLOCKS.registerBlock("graphite_block",
            Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(4.5F, 6.0F)
                    .requiresCorrectToolForDrops().sound(SoundType.STONE));
    public static final DeferredItem<BlockItem> GRAPHITE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            GRAPHITE_BLOCK, new Item.Properties().rarity(Rarity.UNCOMMON));

    public static final DeferredItem<Item> GRAPHENE = ITEMS.register("graphene",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE).fireResistant()));
    public static final DeferredBlock<Block> GRAPHENE_BLOCK = BLOCKS.registerBlock("graphene_block",
            Block::new, metalProps(7.5F, 14.0F));
    public static final DeferredItem<BlockItem> GRAPHENE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            GRAPHENE_BLOCK, new Item.Properties().rarity(Rarity.EPIC).fireResistant());

    public static final DeferredItem<Item> CARBON_COMPOSITE = ITEMS.register("carbon_composite",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE).fireResistant()));

    public static final DeferredBlock<Block> REACTOR_CASING = BLOCKS.registerBlock("reactor_casing",
            Block::new, metalProps(8.0F, 18.0F).pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> REACTOR_CASING_ITEM = ITEMS.registerSimpleBlockItem(
            REACTOR_CASING, new Item.Properties().rarity(Rarity.RARE).fireResistant());

    public static final DeferredBlock<SingularityStabilizerBlock> SINGULARITY_STABILIZER = BLOCKS.registerBlock(
            "singularity_stabilizer", SingularityStabilizerBlock::new,
            metalProps(7.5F, 16.0F).noOcclusion().lightLevel(s -> s.getValue(SingularityStabilizerBlock.ACTIVE) ? 12 : 3));
    public static final DeferredItem<BlockItem> SINGULARITY_STABILIZER_ITEM = ITEMS.registerSimpleBlockItem(
            SINGULARITY_STABILIZER, new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SingularityStabilizerBlockEntity>> SINGULARITY_STABILIZER_BE =
            BLOCK_ENTITIES.register("singularity_stabilizer", () -> BlockEntityType.Builder
                    .of(SingularityStabilizerBlockEntity::new, SINGULARITY_STABILIZER.get()).build(null));

    public static final DeferredBlock<ReactorPowerPortBlock> REACTOR_POWER_PORT = BLOCKS.registerBlock(
            "reactor_power_port", ReactorPowerPortBlock::new, metalProps(8.0F, 18.0F).pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> REACTOR_POWER_PORT_ITEM = ITEMS.registerSimpleBlockItem(
            REACTOR_POWER_PORT, new Item.Properties().rarity(Rarity.RARE).fireResistant());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReactorPowerPortBlockEntity>> REACTOR_POWER_PORT_BE =
            BLOCK_ENTITIES.register("reactor_power_port", () -> BlockEntityType.Builder
                    .of(ReactorPowerPortBlockEntity::new, REACTOR_POWER_PORT.get()).build(null));

    public static final DeferredBlock<ReactorControllerBlock> REACTOR_CONTROLLER = BLOCKS.registerBlock(
            "reactor_controller", ReactorControllerBlock::new,
            metalProps(8.0F, 18.0F).pushReaction(PushReaction.BLOCK)
                    .lightLevel(s -> s.getValue(ReactorControllerBlock.LIT) ? 13 : 4));
    public static final DeferredItem<EnergyBlockItem> REACTOR_CONTROLLER_ITEM = ITEMS.register("reactor_controller",
            () -> new EnergyBlockItem(REACTOR_CONTROLLER.get(), new Item.Properties().rarity(Rarity.EPIC).fireResistant(),
                    ReactorControllerBlockEntity.CAPACITY, "tooltip.livingadventurers.machine.reactor"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReactorControllerBlockEntity>> REACTOR_CONTROLLER_BE =
            BLOCK_ENTITIES.register("reactor_controller", () -> BlockEntityType.Builder
                    .of(ReactorControllerBlockEntity::new, REACTOR_CONTROLLER.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<ReactorControllerMenu>> REACTOR_CONTROLLER_MENU =
            MENUS.register("reactor_controller", () -> IMenuTypeExtension.create(ReactorControllerMenu::new));

    // ---- Stage 5: High-Tech RF Equipment (Jetpack, Exosuit, Void Drill) & Teleport Network ----
    // ---- 3 Thermal Turbine Rotors ----
    public static final DeferredItem<TurbineRotorItem> STEEL_TURBINE_ROTOR = ITEMS.register("steel_turbine_rotor",
            () -> new TurbineRotorItem(TurbineRotorItem.Tier.STEEL, new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<TurbineRotorItem> CHROMENICKEL_TURBINE_ROTOR = ITEMS.register("chromenickel_turbine_rotor",
            () -> new TurbineRotorItem(TurbineRotorItem.Tier.CHROMENICKEL, new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<TurbineRotorItem> TUNGSTEN_COBALT_TURBINE_ROTOR = ITEMS.register("tungsten_cobalt_turbine_rotor",
            () -> new TurbineRotorItem(TurbineRotorItem.Tier.TUNGSTEN_COBALT, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    public static final DeferredItem<SingularityJetpackItem> SINGULARITY_JETPACK = ITEMS.register("singularity_jetpack",
            () -> new SingularityJetpackItem(SINGULARITY_JETPACK_MATERIAL, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    public static final DeferredItem<HunterJetpackItem> HUNTER_JETPACK = ITEMS.register("hunter_jetpack",
            () -> new HunterJetpackItem(HUNTER_JETPACK_MATERIAL, new Item.Properties().rarity(Rarity.RARE).fireResistant()));

    public static final DeferredItem<HunterExosuitItem> HUNTER_EXO_HELMET = ITEMS.register("hunter_exo_helmet",
            () -> new HunterExosuitItem(HUNTER_EXO_MATERIAL, ArmorItem.Type.HELMET, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<HunterExosuitItem> HUNTER_EXO_CHESTPLATE = ITEMS.register("hunter_exo_chestplate",
            () -> new HunterExosuitItem(HUNTER_EXO_MATERIAL, ArmorItem.Type.CHESTPLATE, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<HunterExosuitItem> HUNTER_EXO_LEGGINGS = ITEMS.register("hunter_exo_leggings",
            () -> new HunterExosuitItem(HUNTER_EXO_MATERIAL, ArmorItem.Type.LEGGINGS, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<HunterExosuitItem> HUNTER_EXO_BOOTS = ITEMS.register("hunter_exo_boots",
            () -> new HunterExosuitItem(HUNTER_EXO_MATERIAL, ArmorItem.Type.BOOTS, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    public static final DeferredItem<VoidDrillItem> VOID_DRILL = ITEMS.register("void_drill",
            () -> new VoidDrillItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    public static final DeferredBlock<TeleportAnchorBlock> TELEPORT_ANCHOR = BLOCKS.registerBlock("teleport_anchor",
            TeleportAnchorBlock::new, metalProps(6.5F, 14.0F).noOcclusion().lightLevel(s -> 9));
    public static final DeferredItem<EnergyBlockItem> TELEPORT_ANCHOR_ITEM = ITEMS.register("teleport_anchor",
            () -> new EnergyBlockItem(TELEPORT_ANCHOR.get(), new Item.Properties().rarity(Rarity.EPIC).fireResistant(),
                    TeleportAnchorBlockEntity.CAPACITY, "tooltip.livingadventurers.machine.teleport_anchor"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TeleportAnchorBlockEntity>> TELEPORT_ANCHOR_BE =
            BLOCK_ENTITIES.register("teleport_anchor", () -> BlockEntityType.Builder
                    .of(TeleportAnchorBlockEntity::new, TELEPORT_ANCHOR.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<TeleportAnchorMenu>> TELEPORT_ANCHOR_MENU =
            MENUS.register("teleport_anchor", () -> IMenuTypeExtension.create(TeleportAnchorMenu::new));

    public static final DeferredBlock<InductionPadBlock> INDUCTION_PAD = BLOCKS.registerBlock("induction_charging_pad",
            InductionPadBlock::new, metalProps(6.0F, 12.0F).noOcclusion().lightLevel(s -> s.getValue(InductionPadBlock.FORMED) ? 10 : 3));
    public static final DeferredItem<EnergyBlockItem> INDUCTION_PAD_ITEM = ITEMS.register("induction_charging_pad",
            () -> new EnergyBlockItem(INDUCTION_PAD.get(), new Item.Properties().rarity(Rarity.RARE).fireResistant(),
                    InductionPadBlockEntity.CAPACITY, "tooltip.livingadventurers.machine.induction_pad"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InductionPadBlockEntity>> INDUCTION_PAD_BE =
            BLOCK_ENTITIES.register("induction_charging_pad", () -> BlockEntityType.Builder
                    .of(InductionPadBlockEntity::new, INDUCTION_PAD.get()).build(null));

    public static final DeferredItem<PortalManipulatorItem> PORTAL_MANIPULATOR = ITEMS.register("portal_manipulator",
            () -> new PortalManipulatorItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredHolder<MenuType<?>, MenuType<PortalManipulatorMenu>> PORTAL_MANIPULATOR_MENU =
            MENUS.register("portal_manipulator", () -> IMenuTypeExtension.create(PortalManipulatorMenu::new));

    // ---- Stage A: Realistic Carbon Chain, Dense Plates, Multiblock Solars & Rotary Excavator ----
    public static final DeferredItem<Item> COAL_TAR = ITEMS.register("coal_tar",
            () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> CARBON_FIBER = ITEMS.register("carbon_fiber",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> CARBON_FABRIC = ITEMS.register("carbon_fabric",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    public static final DeferredItem<Item> DENSE_STEEL_PLATE = ITEMS.register("dense_steel_plate",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> DENSE_CHROMENICKEL_PLATE = ITEMS.register("dense_chromenickel_plate",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> DENSE_COBALT_PLATE = ITEMS.register("dense_cobalt_plate",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> DENSE_TUNGSTEN_PLATE = ITEMS.register("dense_tungsten_plate",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE).fireResistant()));
    public static final DeferredItem<Item> DENSE_TUNGSTEN_CARBIDE_PLATE = ITEMS.register("dense_tungsten_carbide_plate",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    // Tier 2: 2x2x2 Industrial Solar Array (256 RF/t clear / 96 RF/t rain)
    public static final DeferredBlock<IndustrialSolarBlock> INDUSTRIAL_SOLAR = BLOCKS.registerBlock("industrial_solar_array",
            IndustrialSolarBlock::new, metalProps(5.5F, 9.0F).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<EnergyBlockItem> INDUSTRIAL_SOLAR_ITEM = ITEMS.register("industrial_solar_array",
            () -> new EnergyBlockItem(INDUSTRIAL_SOLAR.get(), new Item.Properties().rarity(Rarity.RARE),
                    IndustrialSolarBlockEntity.CAPACITY, "tooltip.livingadventurers.solar2"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IndustrialSolarBlockEntity>> INDUSTRIAL_SOLAR_BE =
            BLOCK_ENTITIES.register("industrial_solar_array", () -> BlockEntityType.Builder
                    .of(IndustrialSolarBlockEntity::new, INDUSTRIAL_SOLAR.get()).build(null));

    // Tier 3: 3x2x3 Helio-Collector (1,600 RF/t day / 640 rain / 320 night)
    public static final DeferredBlock<HelioCollectorBlock> HELIO_COLLECTOR = BLOCKS.registerBlock("helio_collector",
            HelioCollectorBlock::new, metalProps(7.0F, 14.0F).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> HELIO_COLLECTOR_ITEM = ITEMS.registerSimpleBlockItem(
            HELIO_COLLECTOR, new Item.Properties().rarity(Rarity.RARE).fireResistant());

    public static final DeferredBlock<HelioCoreBlock> HELIO_CORE = BLOCKS.registerBlock("helio_core",
            HelioCoreBlock::new, metalProps(7.5F, 16.0F).noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(s -> 12));
    public static final DeferredItem<EnergyBlockItem> HELIO_CORE_ITEM = ITEMS.register("helio_core",
            () -> new EnergyBlockItem(HELIO_CORE.get(), new Item.Properties().rarity(Rarity.EPIC).fireResistant(),
                    HelioCoreBlockEntity.CAPACITY, "tooltip.livingadventurers.helio"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HelioCoreBlockEntity>> HELIO_CORE_BE =
            BLOCK_ENTITIES.register("helio_core", () -> BlockEntityType.Builder
                    .of(HelioCoreBlockEntity::new, HELIO_CORE.get()).build(null));

    // Bucket-Wheel Rotary Excavator (5x4x7 physical chassis -> monumental ~9x12x21 3D excavator, 24x24 real quarry!)
    public static final DeferredBlock<ExcavatorCasingBlock> EXCAVATOR_CASING = BLOCKS.registerBlock("excavator_casing",
            ExcavatorCasingBlock::new, metalProps(7.0F, 14.0F).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> EXCAVATOR_CASING_ITEM = ITEMS.registerSimpleBlockItem(
            EXCAVATOR_CASING, new Item.Properties().rarity(Rarity.RARE));

    public static final DeferredBlock<ExcavatorPowerPortBlock> EXCAVATOR_POWER_PORT = BLOCKS.registerBlock("excavator_power_port",
            ExcavatorPowerPortBlock::new, metalProps(7.0F, 14.0F).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> EXCAVATOR_POWER_PORT_ITEM = ITEMS.registerSimpleBlockItem(
            EXCAVATOR_POWER_PORT, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ExcavatorPowerPortBlockEntity>> EXCAVATOR_POWER_PORT_BE =
            BLOCK_ENTITIES.register("excavator_power_port", () -> BlockEntityType.Builder
                    .of(ExcavatorPowerPortBlockEntity::new, EXCAVATOR_POWER_PORT.get()).build(null));

    public static final DeferredBlock<ExcavatorOutputPortBlock> EXCAVATOR_OUTPUT_PORT = BLOCKS.registerBlock("excavator_output_port",
            ExcavatorOutputPortBlock::new, metalProps(7.0F, 14.0F).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> EXCAVATOR_OUTPUT_PORT_ITEM = ITEMS.registerSimpleBlockItem(
            EXCAVATOR_OUTPUT_PORT, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ExcavatorOutputPortBlockEntity>> EXCAVATOR_OUTPUT_PORT_BE =
            BLOCK_ENTITIES.register("excavator_output_port", () -> BlockEntityType.Builder
                    .of(ExcavatorOutputPortBlockEntity::new, EXCAVATOR_OUTPUT_PORT.get()).build(null));

    public static final DeferredBlock<ExcavatorModuleBlock> EXCAVATOR_FLUID_PUMP = BLOCKS.registerBlock("excavator_fluid_pump",
            p -> new ExcavatorModuleBlock(ExcavatorModuleBlock.Kind.FLUID_PUMP, p), metalProps(6.5F, 12.0F));
    public static final DeferredItem<BlockItem> EXCAVATOR_FLUID_PUMP_ITEM = ITEMS.registerSimpleBlockItem(
            EXCAVATOR_FLUID_PUMP, new Item.Properties().rarity(Rarity.RARE));

    public static final DeferredBlock<ExcavatorModuleBlock> EXCAVATOR_ORE_FILTER = BLOCKS.registerBlock("excavator_ore_filter",
            p -> new ExcavatorModuleBlock(ExcavatorModuleBlock.Kind.ORE_FILTER, p), metalProps(6.5F, 12.0F));
    public static final DeferredItem<BlockItem> EXCAVATOR_ORE_FILTER_ITEM = ITEMS.registerSimpleBlockItem(
            EXCAVATOR_ORE_FILTER, new Item.Properties().rarity(Rarity.RARE));

    public static final DeferredBlock<RotaryExcavatorBlock> EXCAVATOR_CONTROLLER = BLOCKS.registerBlock("excavator_controller",
            RotaryExcavatorBlock::new, metalProps(7.5F, 16.0F).noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(s -> 7));
    public static final DeferredItem<EnergyBlockItem> EXCAVATOR_CONTROLLER_ITEM = ITEMS.register("excavator_controller",
            () -> new EnergyBlockItem(EXCAVATOR_CONTROLLER.get(), new Item.Properties().rarity(Rarity.EPIC).fireResistant(),
                    RotaryExcavatorBlockEntity.CAPACITY, "tooltip.livingadventurers.excavator"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RotaryExcavatorBlockEntity>> ROTARY_EXCAVATOR_BE =
            BLOCK_ENTITIES.register("excavator_controller", () -> BlockEntityType.Builder
                    .of(RotaryExcavatorBlockEntity::new, EXCAVATOR_CONTROLLER.get()).build(null));
    public static final DeferredBlock<StructureBuilderBlock> STRUCTURE_BUILDER = BLOCKS.registerBlock("structure_builder",
            StructureBuilderBlock::new, metalProps(4.5F, 8.0F).lightLevel(s -> s.getValue(StructureBuilderBlock.ACTIVE) ? 9 : 2));
    public static final DeferredItem<BlockItem> STRUCTURE_BUILDER_ITEM = ITEMS.registerSimpleBlockItem(
            STRUCTURE_BUILDER, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StructureBuilderBlockEntity>> STRUCTURE_BUILDER_BE =
            BLOCK_ENTITIES.register("structure_builder", () -> BlockEntityType.Builder
                    .of(StructureBuilderBlockEntity::new, STRUCTURE_BUILDER.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<StructureBuilderMenu>> STRUCTURE_BUILDER_MENU =
            MENUS.register("structure_builder", () -> IMenuTypeExtension.create(StructureBuilderMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<RotaryExcavatorMenu>> ROTARY_EXCAVATOR_MENU =
            MENUS.register("excavator_controller", () -> IMenuTypeExtension.create(RotaryExcavatorMenu::new));

    // ---- recipe types & serializers ----
    public static final DeferredHolder<RecipeType<?>, RecipeType<CoreSmeltingRecipe>> CORE_SMELTING =
            RECIPE_TYPES.register("core_smelting", () -> RecipeType.simple(LivingAdventurers.id("core_smelting")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CoreSmeltingRecipe>> CORE_SMELTING_SERIALIZER =
            RECIPE_SERIALIZERS.register("core_smelting", CoreSmeltingRecipe.Serializer::new);

    public static final DeferredHolder<RecipeType<?>, RecipeType<CoreAlloyRecipe>> CORE_ALLOY =
            RECIPE_TYPES.register("core_alloy", () -> RecipeType.simple(LivingAdventurers.id("core_alloy")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CoreAlloyRecipe>> CORE_ALLOY_SERIALIZER =
            RECIPE_SERIALIZERS.register("core_alloy", CoreAlloyRecipe.Serializer::new);

    public static final DeferredHolder<RecipeType<?>, RecipeType<HammerCrushingRecipe>> HAMMER_CRUSHING =
            RECIPE_TYPES.register("hammer_crushing", () -> RecipeType.simple(LivingAdventurers.id("hammer_crushing")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<HammerCrushingRecipe>> HAMMER_CRUSHING_SERIALIZER =
            RECIPE_SERIALIZERS.register("hammer_crushing", HammerCrushingRecipe.Serializer::new);

    public static final DeferredHolder<RecipeType<?>, RecipeType<RollingRecipe>> ROLLING =
            RECIPE_TYPES.register("rolling", () -> RecipeType.simple(LivingAdventurers.id("rolling")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<RollingRecipe>> ROLLING_SERIALIZER =
            RECIPE_SERIALIZERS.register("rolling", RollingRecipe.Serializer::new);

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        DATA_COMPONENTS.register(bus);
        ARMOR_MATERIALS.register(bus);
        SOUNDS.register(bus);
        RECIPE_TYPES.register(bus);
        RECIPE_SERIALIZERS.register(bus);
        bus.addListener(IndustryCapabilities::register);
        bus.addListener(IndustryNetwork::register);
        NeoForge.EVENT_BUS.addListener(StormGeneratorBlockEntity::onEntityJoin);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, IndustrialWrenchItem::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(GearEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(GearEvents::onLivingJump);
        NeoForge.EVENT_BUS.addListener(GearEvents::onFall);
        NeoForge.EVENT_BUS.addListener(GearEvents::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.relic.RelicEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.relic.RelicEvents::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.relic.RelicEvents::onDamagePost);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.relic.RelicEvents::onFall);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.relic.RelicEvents::onXpDrop);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.relic.RelicEvents::onBlockBreak);
    }

    private IndustryRegistry() {}
}
