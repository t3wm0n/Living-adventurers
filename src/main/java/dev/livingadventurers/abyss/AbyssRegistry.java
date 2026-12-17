package dev.livingadventurers.abyss;

import dev.livingadventurers.LivingAdventurers;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.LinkedHashMap;
import java.util.Map;

public final class AbyssRegistry {
    private static final String ID = LivingAdventurers.MOD_ID;

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, ID);

    public static final String[] ELEMENTS = {"flame", "storm", "frost", "arcane", "soul"};

    // ---- ichor ----
    public static final DeferredHolder<EntityType<?>, EntityType<AbyssalIchorCloudEntity>> ICHOR_CLOUD =
            ENTITIES.register("abyssal_ichor_cloud", () -> EntityType.Builder.<AbyssalIchorCloudEntity>of(AbyssalIchorCloudEntity::new, MobCategory.MISC)
                    .fireImmune().sized(6.0F, 0.5F).clientTrackingRange(10).updateInterval(Integer.MAX_VALUE).build(ID + ":abyssal_ichor_cloud"));
    public static final DeferredItem<Item> ICHOR = ITEMS.register("abyssal_slime_ichor",
            () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)) {
                @Override
                public boolean isFoil(net.minecraft.world.item.ItemStack stack) {
                    return true;
                }
            });

    // ---- chromite ----
    private static BlockBehaviour.Properties ore(float hardness, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(hardness, 3.0F).requiresCorrectToolForDrops().lightLevel(s -> 4).sound(sound);
    }

    private static BlockBehaviour.Properties metal(float hardness, float resistance) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(hardness, resistance).requiresCorrectToolForDrops().sound(SoundType.METAL);
    }

    public static final DeferredBlock<DropExperienceBlock> CHROMITE_ORE = BLOCKS.registerBlock("chromite_ore",
            p -> new DropExperienceBlock(UniformInt.of(3, 7), p), ore(4.5F, SoundType.STONE));
    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_CHROMITE_ORE = BLOCKS.registerBlock("deepslate_chromite_ore",
            p -> new DropExperienceBlock(UniformInt.of(3, 7), p), ore(6.0F, SoundType.DEEPSLATE));
    public static final DeferredBlock<Block> CHROME_BLOCK = BLOCKS.registerBlock("chrome_block", Block::new, metal(5.0F, 6.0F));
    public static final DeferredBlock<Block> ETERNAL_BLOCK = BLOCKS.registerBlock("eternal_block", Block::new, metal(8.0F, 12.0F));
    public static final DeferredItem<BlockItem> ETERNAL_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ETERNAL_BLOCK, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> CHROMITE_ORE_ITEM = ITEMS.registerSimpleBlockItem(CHROMITE_ORE, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<BlockItem> DEEPSLATE_CHROMITE_ORE_ITEM = ITEMS.registerSimpleBlockItem(DEEPSLATE_CHROMITE_ORE, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<BlockItem> CHROME_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(CHROME_BLOCK);
    public static final DeferredItem<Item> RAW_CHROMITE = ITEMS.register("raw_chromite", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> CHROME_INGOT = ITEMS.register("chrome_ingot", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> POWER_CELL = ITEMS.register("abyssal_power_cell",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    // ---- eternal cauldron and flux ----
    public static final DeferredBlock<EternalCauldronBlock> ETERNAL_CAULDRON = BLOCKS.registerBlock("eternal_cauldron",
            EternalCauldronBlock::new, metal(4.0F, 8.0F).noOcclusion());
    public static final DeferredItem<BlockItem> ETERNAL_CAULDRON_ITEM = ITEMS.registerSimpleBlockItem(ETERNAL_CAULDRON, new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EternalCauldronBlockEntity>> ETERNAL_CAULDRON_BE =
            BLOCK_ENTITIES.register("eternal_cauldron", () -> BlockEntityType.Builder.of(EternalCauldronBlockEntity::new, ETERNAL_CAULDRON.get()).build(null));

    public static final DeferredBlock<AbyssalFluxBlock> ABYSSAL_FLUX = BLOCKS.registerBlock("abyssal_flux", AbyssalFluxBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.EMERALD).noCollission().noOcclusion().strength(0.3F).sound(SoundType.SLIME_BLOCK)
                    .lightLevel(s -> s.getValue(AbyssalFluxBlock.CHARGES) > 0 ? 12 : 0).noLootTable()
                    .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AbyssalFluxBlockEntity>> FLUX_BE =
            BLOCK_ENTITIES.register("abyssal_flux", () -> BlockEntityType.Builder.of(AbyssalFluxBlockEntity::new, ABYSSAL_FLUX.get()).build(null));
    public static final DeferredItem<AbyssalFluxBucketItem> FLUX_BUCKET = ITEMS.register("abyssal_flux_bucket",
            () -> new AbyssalFluxBucketItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    // ---- vacuum press ----
    private static BlockBehaviour.Properties pressPart() {
        return metal(5.0F, 8.0F).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK);
    }

    public static final DeferredBlock<PressPartBlock> PRESS_CASING = BLOCKS.registerBlock("press_casing", PressPartBlock::new, pressPart());
    public static final DeferredBlock<PressPedestalBlock> PRESS_PEDESTAL = BLOCKS.registerBlock("press_pedestal", PressPedestalBlock::new, pressPart());
    public static final DeferredBlock<PressBatteryBlock> PRESS_BATTERY = BLOCKS.registerBlock("press_battery", PressBatteryBlock::new, pressPart());
    public static final DeferredBlock<PressControllerBlock> PRESS_CONTROLLER = BLOCKS.registerBlock("press_controller", PressControllerBlock::new,
            pressPart().lightLevel(s -> s.getValue(PressControllerBlock.ACTIVE) ? 10 : 0));
    public static final DeferredItem<BlockItem> PRESS_CASING_ITEM = ITEMS.registerSimpleBlockItem(PRESS_CASING, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<BlockItem> PRESS_PEDESTAL_ITEM = ITEMS.registerSimpleBlockItem(PRESS_PEDESTAL, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<BlockItem> PRESS_BATTERY_ITEM = ITEMS.registerSimpleBlockItem(PRESS_BATTERY, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> PRESS_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(PRESS_CONTROLLER, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PressPedestalBlockEntity>> PRESS_PEDESTAL_BE =
            BLOCK_ENTITIES.register("press_pedestal", () -> BlockEntityType.Builder.of(PressPedestalBlockEntity::new, PRESS_PEDESTAL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PressBatteryBlockEntity>> PRESS_BATTERY_BE =
            BLOCK_ENTITIES.register("press_battery", () -> BlockEntityType.Builder.of(PressBatteryBlockEntity::new, PRESS_BATTERY.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PressControllerBlockEntity>> PRESS_CONTROLLER_BE =
            BLOCK_ENTITIES.register("press_controller", () -> BlockEntityType.Builder.of(PressControllerBlockEntity::new, PRESS_CONTROLLER.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<PressControllerMenu>> PRESS_CONTROLLER_MENU =
            MENUS.register("press_controller", () -> IMenuTypeExtension.create(PressControllerMenu::new));

    public static final DeferredHolder<RecipeType<?>, RecipeType<VacuumPressRecipe>> VACUUM_PRESS =
            RECIPE_TYPES.register("vacuum_press", () -> RecipeType.simple(LivingAdventurers.id("vacuum_press")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<VacuumPressRecipe>> VACUUM_PRESS_SERIALIZER =
            RECIPE_SERIALIZERS.register("vacuum_press", VacuumPressRecipe.Serializer::new);

    // ---- elemental materials ----
    public static final Map<String, DeferredItem<Item>> LEATHER = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> METAL = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> PRISM = new LinkedHashMap<>();

    static {
        for (String element : ELEMENTS) {
            LEATHER.put(element, ITEMS.register(element + "_elemental_leather", () -> new Item(new Item.Properties().rarity(Rarity.RARE))));
            METAL.put(element, ITEMS.register(element + "_eternal_metal", () -> new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant())));
            PRISM.put(element, ITEMS.register(element + "_elemental_prism", () -> new Item(new Item.Properties().rarity(Rarity.EPIC))));
        }
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        RECIPE_TYPES.register(bus);
        RECIPE_SERIALIZERS.register(bus);
    }

    private AbyssRegistry() {}
}

