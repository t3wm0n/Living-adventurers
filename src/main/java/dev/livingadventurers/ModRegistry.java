package dev.livingadventurers;

import dev.livingadventurers.dungeon.DungeonBlocks;
import dev.livingadventurers.dungeon.KeeperEntity;
import dev.livingadventurers.mob.MadAdventurerEntity;
import dev.livingadventurers.mob.MimicEntity;
import dev.livingadventurers.mob.elemental.StormWolfEntity;
import dev.livingadventurers.mob.elemental.FlamePhoenixEntity;
import dev.livingadventurers.mob.elemental.FrostBearEntity;
import dev.livingadventurers.mob.elemental.SoulStagEntity;
import dev.livingadventurers.mob.elemental.ArcaneFoxEntity;
import dev.livingadventurers.mob.SkeletonMageEntity;
import dev.livingadventurers.mob.SkeletonWarriorEntity;
import dev.livingadventurers.core.AdventurerData;
import dev.livingadventurers.dialog.DialogMenu;
import dev.livingadventurers.entity.AdventurerEntity;
import dev.livingadventurers.entity.GuildTraderEntity;
import dev.livingadventurers.entity.GuildmasterEntity;
import dev.livingadventurers.guild.PlayerQuests;
import dev.livingadventurers.explore.Rumors;
import dev.livingadventurers.guild.HiddenCacheBlock;
import dev.livingadventurers.guild.InscribedStoneBlock;
import dev.livingadventurers.item.AdventurerJournalItem;
import dev.livingadventurers.item.MapFragmentItem;
import dev.livingadventurers.item.TrackerCompassItem;
import dev.livingadventurers.relic.RelicItem;
import net.minecraft.world.effect.MobEffects;
import dev.livingadventurers.journal.JournalMenu;
import dev.livingadventurers.guild.QuestBoardBlock;
import dev.livingadventurers.guild.QuestBoardMenu;
import dev.livingadventurers.world.SurfacePiece;
import dev.livingadventurers.world.SurfaceStructure;
import dev.livingadventurers.dungeon.WardCrystal;
import dev.livingadventurers.item.EternalArmor;
import dev.livingadventurers.item.EternalPickaxe;
import dev.livingadventurers.item.EternalSword;
import dev.livingadventurers.item.EternalTier;
import dev.livingadventurers.item.KeeperHeadItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModRegistry {
    private static final String ID = LivingAdventurers.MOD_ID;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ID);
    private static final DeferredRegister<net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, ID);
    private static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<AdventurerData>> ADVENTURER_DATA =
            ATTACHMENTS.register("adventurer_data", () -> AttachmentType.builder(() -> AdventurerData.DEFAULT)
                    .serialize(AdventurerData.CODEC).copyOnDeath().build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerQuests>> PLAYER_QUESTS =
            ATTACHMENTS.register("player_quests", () -> AttachmentType.builder(() -> PlayerQuests.EMPTY)
                    .serialize(PlayerQuests.CODEC).copyOnDeath().build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Rumors>> RUMORS =
            ATTACHMENTS.register("rumors", () -> AttachmentType.builder(() -> Rumors.EMPTY)
                    .serialize(Rumors.CODEC).copyOnDeath().build());

    public static final DeferredHolder<EntityType<?>, EntityType<AdventurerEntity>> ADVENTURER =
            ENTITIES.register("adventurer", () -> EntityType.Builder.of(AdventurerEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build(ID + ":adventurer"));

    public static final DeferredHolder<EntityType<?>, EntityType<GuildmasterEntity>> GUILDMASTER =
            ENTITIES.register("guildmaster", () -> EntityType.Builder.of(GuildmasterEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build(ID + ":guildmaster"));

    public static final DeferredHolder<EntityType<?>, EntityType<GuildTraderEntity>> GUILD_TRADER =
            ENTITIES.register("guild_trader", () -> EntityType.Builder.of(GuildTraderEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build(ID + ":guild_trader"));

    public static final DeferredHolder<EntityType<?>, EntityType<MimicEntity>> MIMIC =
            ENTITIES.register("mimic", () -> EntityType.Builder.of(MimicEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 1.0F).clientTrackingRange(8).build(ID + ":mimic"));
    public static final DeferredHolder<EntityType<?>, EntityType<MadAdventurerEntity>> MAD_ADVENTURER =
            ENTITIES.register("mad_adventurer", () -> EntityType.Builder.of(MadAdventurerEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build(ID + ":mad_adventurer"));

    public static final DeferredHolder<EntityType<?>, EntityType<SkeletonWarriorEntity>> SKELETON_WARRIOR =
            ENTITIES.register("skeleton_warrior", () -> EntityType.Builder.of(SkeletonWarriorEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.99F).clientTrackingRange(8).build(ID + ":skeleton_warrior"));
    public static final DeferredHolder<EntityType<?>, EntityType<SkeletonMageEntity>> SKELETON_MAGE =
            ENTITIES.register("skeleton_mage", () -> EntityType.Builder.of(SkeletonMageEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.99F).clientTrackingRange(8).build(ID + ":skeleton_mage"));

    public static final DeferredHolder<EntityType<?>, EntityType<StormWolfEntity>> STORM_WOLF =
            ENTITIES.register("storm_wolf", () -> EntityType.Builder.of(StormWolfEntity::new, MobCategory.MONSTER)
                    .sized(1.2F, 1.7F).clientTrackingRange(10).build(ID + ":storm_wolf"));
    public static final DeferredHolder<EntityType<?>, EntityType<FlamePhoenixEntity>> FLAME_PHOENIX =
            ENTITIES.register("flame_phoenix", () -> EntityType.Builder.of(FlamePhoenixEntity::new, MobCategory.MONSTER)
                    .sized(1.3F, 1.4F).clientTrackingRange(10).fireImmune().build(ID + ":flame_phoenix"));
    public static final DeferredHolder<EntityType<?>, EntityType<FrostBearEntity>> FROST_BEAR =
            ENTITIES.register("frost_bear", () -> EntityType.Builder.of(FrostBearEntity::new, MobCategory.MONSTER)
                    .sized(1.9F, 2.5F).clientTrackingRange(10).build(ID + ":frost_bear"));
    public static final DeferredHolder<EntityType<?>, EntityType<SoulStagEntity>> SOUL_STAG =
            ENTITIES.register("soul_stag", () -> EntityType.Builder.of(SoulStagEntity::new, MobCategory.MONSTER)
                    .sized(1.7F, 3.1F).clientTrackingRange(10).build(ID + ":soul_stag"));
    public static final DeferredHolder<EntityType<?>, EntityType<ArcaneFoxEntity>> ARCANE_FOX =
            ENTITIES.register("arcane_fox", () -> EntityType.Builder.of(ArcaneFoxEntity::new, MobCategory.MONSTER)
                    .sized(1.0F, 1.4F).clientTrackingRange(10).build(ID + ":arcane_fox"));

    public static final DeferredHolder<EntityType<?>, EntityType<KeeperEntity>> KEEPER =
            ENTITIES.register("keeper", () -> EntityType.Builder.of(KeeperEntity::new, MobCategory.MISC)
                    .sized(1.2F, 3.8F).clientTrackingRange(16).fireImmune().build(ID + ":keeper"));

    public static final DeferredHolder<EntityType<?>, EntityType<WardCrystal>> WARD_CRYSTAL =
            ENTITIES.register("ward_crystal", () -> EntityType.Builder.<WardCrystal>of(WardCrystal::new, MobCategory.MISC)
                    .sized(2.0F, 2.0F).clientTrackingRange(16).fireImmune().build(ID + ":ward_crystal"));

    // ---- eternal metal ----
    public static final DeferredItem<Item> KEEPER_CORE = ITEMS.register("keeper_core",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> KEEPER_MINERAL = ITEMS.register("keeper_mineral",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<KeeperHeadItem> KEEPER_HEAD = ITEMS.register("keeper_head",
            () -> new KeeperHeadItem(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)));
    public static final DeferredItem<Item> ETERNAL_NUGGET = ITEMS.register("eternal_nugget",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE).fireResistant()));
    public static final DeferredItem<Item> ETERNAL_INGOT = ITEMS.register("eternal_ingot",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<Item> MINERAL_STICK = ITEMS.register("mineral_stick",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> ETERNAL_ARMOR = ARMOR_MATERIALS.register("eternal",
            () -> new ArmorMaterial(java.util.Map.of(ArmorItem.Type.BOOTS, 3, ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.CHESTPLATE, 8,
                    ArmorItem.Type.HELMET, 3, ArmorItem.Type.BODY, 11), 20, SoundEvents.ARMOR_EQUIP_NETHERITE,
                    () -> Ingredient.of(ETERNAL_INGOT.get()),
                    java.util.List.of(new ArmorMaterial.Layer(LivingAdventurers.id("eternal"))), 4.0F, 0.15F));

    private static Item.Properties eternal() {
        return new Item.Properties().rarity(Rarity.EPIC).fireResistant();
    }

    private static Item.Properties eternalArmor(ArmorItem.Type type) {
        return eternal().durability(type.getDurability(74));
    }

    public static final DeferredItem<EternalSword> ETERNAL_SWORD = ITEMS.register("eternal_sword",
            () -> new EternalSword(EternalTier.INSTANCE, eternal().attributes(SwordItem.createAttributes(EternalTier.INSTANCE, 7, -2.4F))));
    public static final DeferredItem<EternalPickaxe> ETERNAL_PICKAXE = ITEMS.register("eternal_pickaxe",
            () -> new EternalPickaxe(EternalTier.INSTANCE, eternal().attributes(PickaxeItem.createAttributes(EternalTier.INSTANCE, 1.0F, -2.8F))));
    public static final DeferredItem<AxeItem> ETERNAL_AXE = ITEMS.register("eternal_axe",
            () -> new AxeItem(EternalTier.INSTANCE, eternal().attributes(AxeItem.createAttributes(EternalTier.INSTANCE, 5.0F, -3.0F))));
    public static final DeferredItem<ShovelItem> ETERNAL_SHOVEL = ITEMS.register("eternal_shovel",
            () -> new ShovelItem(EternalTier.INSTANCE, eternal().attributes(ShovelItem.createAttributes(EternalTier.INSTANCE, 1.5F, -3.0F))));
    public static final DeferredItem<HoeItem> ETERNAL_HOE = ITEMS.register("eternal_hoe",
            () -> new HoeItem(EternalTier.INSTANCE, eternal().attributes(HoeItem.createAttributes(EternalTier.INSTANCE, -4.0F, 0.0F))));
    public static final DeferredItem<EternalArmor> ETERNAL_HELMET = ITEMS.register("eternal_helmet",
            () -> new EternalArmor(ETERNAL_ARMOR, ArmorItem.Type.HELMET, eternalArmor(ArmorItem.Type.HELMET)));
    public static final DeferredItem<EternalArmor> ETERNAL_CHESTPLATE = ITEMS.register("eternal_chestplate",
            () -> new EternalArmor(ETERNAL_ARMOR, ArmorItem.Type.CHESTPLATE, eternalArmor(ArmorItem.Type.CHESTPLATE)));
    public static final DeferredItem<EternalArmor> ETERNAL_LEGGINGS = ITEMS.register("eternal_leggings",
            () -> new EternalArmor(ETERNAL_ARMOR, ArmorItem.Type.LEGGINGS, eternalArmor(ArmorItem.Type.LEGGINGS)));
    public static final DeferredItem<EternalArmor> ETERNAL_BOOTS = ITEMS.register("eternal_boots",
            () -> new EternalArmor(ETERNAL_ARMOR, ArmorItem.Type.BOOTS, eternalArmor(ArmorItem.Type.BOOTS)));

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> TOTEM_READY = ATTACHMENTS.register("eternal_totem",
            () -> AttachmentType.builder(() -> 0L).serialize(com.mojang.serialization.Codec.LONG).copyOnDeath().build());


    public static final DeferredBlock<DungeonBlocks.Portal> DUNGEON_PORTAL = BLOCKS.registerBlock("dungeon_portal",
            DungeonBlocks.Portal::new, BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).lightLevel(s -> 15)
                    .noCollission().noOcclusion().sound(SoundType.AMETHYST));
    public static final DeferredBlock<DungeonBlocks.PortalFrame> PORTAL_FRAME = BLOCKS.registerBlock("portal_frame",
            DungeonBlocks.PortalFrame::new, BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.DEEPSLATE_BRICKS)
                    .lightLevel(s -> s.getValue(DungeonBlocks.PortalFrame.STONE) == DungeonBlocks.FrameStone.EMPTY ? 0 : 8));
    public static final DeferredItem<BlockItem> PORTAL_FRAME_ITEM = ITEMS.registerSimpleBlockItem(PORTAL_FRAME);
    public static final DeferredBlock<DungeonBlocks.TrapTile> TRAP_TILE = BLOCKS.registerBlock("trap_tile",
            DungeonBlocks.TrapTile::new, BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    public static final DeferredItem<BlockItem> TRAP_TILE_ITEM = ITEMS.registerSimpleBlockItem(TRAP_TILE);
    public static final DeferredBlock<DungeonBlocks.SecretWall> SECRET_WALL = BLOCKS.registerBlock("secret_wall",
            DungeonBlocks.SecretWall::new, BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.STONE));
    public static final DeferredItem<BlockItem> SECRET_WALL_ITEM = ITEMS.registerSimpleBlockItem(SECRET_WALL);

    public static final DeferredBlock<QuestBoardBlock> QUEST_BOARD = BLOCKS.registerBlock("quest_board",
            QuestBoardBlock::new, BlockBehaviour.Properties.of().strength(2.5F).sound(SoundType.WOOD).noOcclusion());

    public static final DeferredItem<BlockItem> QUEST_BOARD_ITEM = ITEMS.registerSimpleBlockItem(QUEST_BOARD);

    public static final DeferredBlock<InscribedStoneBlock> INSCRIBED_STONE = BLOCKS.registerBlock("inscribed_stone",
            InscribedStoneBlock::new, BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.DEEPSLATE_BRICKS));
    public static final DeferredItem<BlockItem> INSCRIBED_STONE_ITEM = ITEMS.registerSimpleBlockItem(INSCRIBED_STONE);

    public static final DeferredBlock<HiddenCacheBlock> HIDDEN_CACHE = BLOCKS.registerBlock("hidden_cache",
            HiddenCacheBlock::new, BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.GRAVEL));
    public static final DeferredItem<BlockItem> HIDDEN_CACHE_ITEM = ITEMS.registerSimpleBlockItem(HIDDEN_CACHE);

    public static final DeferredItem<MapFragmentItem> MAP_FRAGMENT = ITEMS.register("map_fragment",
            () -> new MapFragmentItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<TrackerCompassItem> TRACKER_COMPASS = ITEMS.register("tracker_compass",
            () -> new TrackerCompassItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> GUILD_SEAL = ITEMS.register("guild_seal",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<RelicItem> RELIC_LANTERN = ITEMS.register("relic_lantern",
            () -> new RelicItem(new Item.Properties().rarity(Rarity.UNCOMMON), MobEffects.NIGHT_VISION));
    public static final DeferredItem<RelicItem> WAYFARER_CHARM = ITEMS.register("wayfarer_charm",
            () -> new RelicItem(new Item.Properties().rarity(Rarity.UNCOMMON), MobEffects.MOVEMENT_SPEED));
    public static final DeferredItem<RelicItem> MINER_SIGIL = ITEMS.register("miner_sigil",
            () -> new RelicItem(new Item.Properties().rarity(Rarity.RARE), MobEffects.DIG_SPEED));
    public static final DeferredItem<RelicItem> EMBER_HEART = ITEMS.register("ember_heart",
            () -> new RelicItem(new Item.Properties().rarity(Rarity.RARE), MobEffects.FIRE_RESISTANCE));
    public static final DeferredItem<RelicItem> STONEHEART_AMULET = ITEMS.register("stoneheart_amulet",
            () -> new RelicItem(new Item.Properties().rarity(Rarity.EPIC), MobEffects.DAMAGE_RESISTANCE));

    public static final DeferredItem<DeferredSpawnEggItem> ADVENTURER_EGG = ITEMS.register("adventurer_spawn_egg",
            () -> new DeferredSpawnEggItem(ADVENTURER, 0x6B4A2B, 0xD8B25A, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> GUILD_TRADER_EGG = ITEMS.register("guild_trader_spawn_egg",
            () -> new DeferredSpawnEggItem(GUILD_TRADER, 0x3B6B40, 0xE6D08A, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> MIMIC_EGG = ITEMS.register("mimic_spawn_egg",
            () -> new DeferredSpawnEggItem(MIMIC, 0x8A5A2B, 0xB02A3C, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> MAD_ADVENTURER_EGG = ITEMS.register("mad_adventurer_spawn_egg",
            () -> new DeferredSpawnEggItem(MAD_ADVENTURER, 0x5A4A3C, 0x7A2FD0, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> SKELETON_WARRIOR_EGG = ITEMS.register("skeleton_warrior_spawn_egg",
            () -> new DeferredSpawnEggItem(SKELETON_WARRIOR, 0xC8C4B0, 0x6E7076, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> SKELETON_MAGE_EGG = ITEMS.register("skeleton_mage_spawn_egg",
            () -> new DeferredSpawnEggItem(SKELETON_MAGE, 0xC8C4B0, 0x5A8AD0, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> STORM_WOLF_EGG = ITEMS.register("storm_wolf_spawn_egg",
            () -> new DeferredSpawnEggItem(STORM_WOLF, 0x3A4270, 0xAAE8FF, new Item.Properties()));
    public static final DeferredItem<Item> STORM_CORE = ITEMS.register("storm_core",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC)) {
                @Override
                public boolean isFoil(ItemStack stack) {
                    return true;
                }
            });
    public static final DeferredItem<DeferredSpawnEggItem> FLAME_PHOENIX_EGG = ITEMS.register("flame_phoenix_spawn_egg",
            () -> new DeferredSpawnEggItem(FLAME_PHOENIX, 0xD65618, 0xFFD650, new Item.Properties()));
    public static final DeferredItem<Item> FLAME_CORE = ITEMS.register("flame_core",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC)) {
                @Override
                public boolean isFoil(ItemStack stack) {
                    return true;
                }
            });
    public static final DeferredItem<DeferredSpawnEggItem> FROST_BEAR_EGG = ITEMS.register("frost_bear_spawn_egg",
            () -> new DeferredSpawnEggItem(FROST_BEAR, 0xCCDEEE, 0x96E8FF, new Item.Properties()));
    public static final DeferredItem<Item> FROST_CORE = ITEMS.register("frost_core",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC)) {
                @Override
                public boolean isFoil(ItemStack stack) {
                    return true;
                }
            });
    public static final DeferredItem<DeferredSpawnEggItem> SOUL_STAG_EGG = ITEMS.register("soul_stag_spawn_egg",
            () -> new DeferredSpawnEggItem(SOUL_STAG, 0x284856, 0x5AFFDC, new Item.Properties()));
    public static final DeferredItem<Item> SOUL_CORE = ITEMS.register("soul_core",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC)) {
                @Override
                public boolean isFoil(ItemStack stack) {
                    return true;
                }
            });
    public static final DeferredItem<DeferredSpawnEggItem> ARCANE_FOX_EGG = ITEMS.register("arcane_fox_spawn_egg",
            () -> new DeferredSpawnEggItem(ARCANE_FOX, 0x7042AA, 0xE878FF, new Item.Properties()));
    public static final DeferredItem<Item> ARCANE_CORE = ITEMS.register("arcane_core",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC)) {
                @Override
                public boolean isFoil(ItemStack stack) {
                    return true;
                }
            });
    public static final DeferredItem<DeferredSpawnEggItem> KEEPER_EGG = ITEMS.register("keeper_spawn_egg",
            () -> new DeferredSpawnEggItem(KEEPER, 0x4A4F57, 0x9B4DE0, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> GUILDMASTER_EGG = ITEMS.register("guildmaster_spawn_egg",
            () -> new DeferredSpawnEggItem(GUILDMASTER, 0x31406B, 0xE6D08A, new Item.Properties()));

    public static final DeferredItem<Item> MAGESTONE = ITEMS.register("magestone",
            () -> new Item(new Item.Properties().rarity(Rarity.COMMON)));
    public static final DeferredItem<Item> PURE_MAGESTONE = ITEMS.register("pure_magestone",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> TRUE_MAGESTONE = ITEMS.register("true_magestone",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> BLACK_MAGESTONE = ITEMS.register("black_magestone",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC)));
    public static final DeferredItem<AdventurerJournalItem> JOURNAL = ITEMS.register("adventurer_journal",
            () -> new AdventurerJournalItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<MenuType<?>, MenuType<JournalMenu>> JOURNAL_MENU =
            MENUS.register("journal", () -> IMenuTypeExtension.create(JournalMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<QuestBoardMenu>> QUEST_BOARD_MENU =
            MENUS.register("quest_board", () -> IMenuTypeExtension.create(QuestBoardMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<DialogMenu>> DIALOG_MENU =
            MENUS.register("dialog", () -> IMenuTypeExtension.create(DialogMenu::new));

    public static final DeferredHolder<StructureType<?>, StructureType<SurfaceStructure>> SURFACE =
            STRUCTURES.register("surface", () -> () -> SurfaceStructure.CODEC);
    public static final DeferredHolder<net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType, net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType> SURFACE_PIECE =
            PIECES.register("surface", () -> (net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType) SurfacePiece::new);

    private static final DeferredRegister<net.minecraft.world.item.CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.item.CreativeModeTab, net.minecraft.world.item.CreativeModeTab> TAB =
            TABS.register("main", () -> net.minecraft.world.item.CreativeModeTab.builder()
                    .title(net.minecraft.network.chat.Component.translatable("itemGroup." + ID))
                    .icon(() -> new net.minecraft.world.item.ItemStack(MAGESTONE.get()))
                    .displayItems((parameters, output) -> ITEMS.getEntries().forEach(entry -> output.accept(entry.get())))
                    .build());

    static void register(IEventBus bus) {
        TABS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        STRUCTURES.register(bus);
        PIECES.register(bus);
        ATTACHMENTS.register(bus);
        ARMOR_MATERIALS.register(bus);
    }

    private ModRegistry() {}
}
