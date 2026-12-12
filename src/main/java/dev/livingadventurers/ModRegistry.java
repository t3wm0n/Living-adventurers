package dev.livingadventurers;

import dev.livingadventurers.dungeon.DungeonBlocks;
import dev.livingadventurers.dungeon.AbyssalCoreEntity;
import dev.livingadventurers.dungeon.AbyssalCoreSlimeEntity;
import dev.livingadventurers.dungeon.BabaYagaHutEntity;
import dev.livingadventurers.dungeon.KeeperEntity;
import dev.livingadventurers.dungeon.BoneDemonEntity;
import dev.livingadventurers.dungeon.BoneSpikeEntity;
import dev.livingadventurers.furnace.CoreFurnaceBlock;
import dev.livingadventurers.furnace.CoreFurnaceBlockEntity;
import dev.livingadventurers.furnace.CoreFurnaceMenu;
import dev.livingadventurers.item.bone.BoneBladeItem;
import dev.livingadventurers.item.bone.BoneShieldItem;
import dev.livingadventurers.item.bone.BoneWingsItem;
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
import net.minecraft.world.item.Tiers;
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
    private static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<net.minecraft.core.component.DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, ID);
    private static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);
    private static net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.sounds.SoundEvent, net.minecraft.sounds.SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ID, name)));
    }

    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.sounds.SoundEvent, net.minecraft.sounds.SoundEvent>
            JOURNAL_OPEN = sound("journal.open"), JOURNAL_CLOSE = sound("journal.close"), JOURNAL_PAGE = sound("journal.page"),
            JOURNAL_SCRATCH = sound("journal.scratch"), JOURNAL_STAMP = sound("journal.stamp"), JOURNAL_TAB = sound("journal.tab");
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ID);
    private static final DeferredRegister<net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, ID);
    private static final DeferredRegister<net.minecraft.world.effect.MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ID);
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

    public static final DeferredHolder<EntityType<?>, EntityType<BabaYagaHutEntity>> BABA_YAGA_HUT =
            ENTITIES.register("baba_yaga_hut", () -> EntityType.Builder.of(BabaYagaHutEntity::new, MobCategory.MISC)
                    .sized(3.6F, 6.5F).clientTrackingRange(16).fireImmune().build(ID + ":baba_yaga_hut"));

    public static final DeferredHolder<EntityType<?>, EntityType<WardCrystal>> WARD_CRYSTAL =
            ENTITIES.register("ward_crystal", () -> EntityType.Builder.<WardCrystal>of(WardCrystal::new, MobCategory.MISC)
                    .sized(2.0F, 2.0F).clientTrackingRange(16).fireImmune().build(ID + ":ward_crystal"));

    public static final DeferredHolder<EntityType<?>, EntityType<dev.livingadventurers.mob.CosmicHunterEntity>> COSMIC_HUNTER =
            ENTITIES.register("cosmic_hunter", () -> EntityType.Builder.of(dev.livingadventurers.mob.CosmicHunterEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 2.6F).clientTrackingRange(16).fireImmune().build(ID + ":cosmic_hunter"));
    public static final DeferredItem<DeferredSpawnEggItem> COSMIC_HUNTER_EGG = ITEMS.register("cosmic_hunter_spawn_egg",
            () -> new DeferredSpawnEggItem(COSMIC_HUNTER, 0x1A1030, 0x8A3CFF, new Item.Properties()));

    public static final DeferredItem<Item> SINGULARITY_CORE = ITEMS.register("singularity_core",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()) {
                @Override
                public boolean isFoil(ItemStack stack) {
                    return true;
                }
            });
    public static final DeferredItem<Item> VOID_ALLOY_PLATE = ITEMS.register("void_alloy_plate",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE).fireResistant()));
    public static final DeferredItem<Item> RIFT_MICROCHIP = ITEMS.register("rift_microchip",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    // ---- curios charms ----
    public static final DeferredItem<dev.livingadventurers.item.CharmItem> KEEPER_HEAD_CHARM = ITEMS.register("keeper_head_charm",
            () -> new dev.livingadventurers.item.CharmItem("keeper_head_charm"));
    public static final DeferredItem<dev.livingadventurers.item.CharmItem> DEMON_HEART_CHARM = ITEMS.register("demon_heart_charm",
            () -> new dev.livingadventurers.item.CharmItem("demon_heart_charm"));
    public static final DeferredItem<dev.livingadventurers.item.CharmItem> OAK_ROOT_CHARM = ITEMS.register("oak_root_charm",
            () -> new dev.livingadventurers.item.CharmItem("oak_root_charm"));
    public static final DeferredItem<dev.livingadventurers.item.CharmItem> SWAMP_SILT_CHARM = ITEMS.register("swamp_silt_charm",
            () -> new dev.livingadventurers.item.CharmItem("swamp_silt_charm"));
    public static final DeferredItem<dev.livingadventurers.item.CharmItem> WOLF_CLAW_CHARM = ITEMS.register("wolf_claw_charm",
            () -> new dev.livingadventurers.item.CharmItem("wolf_claw_charm"));
    public static final DeferredItem<dev.livingadventurers.item.CharmItem> WATER_TEAR_CHARM = ITEMS.register("water_tear_charm",
            () -> new dev.livingadventurers.item.CharmItem("water_tear_charm"));
    public static final DeferredItem<dev.livingadventurers.item.CharmItem> TRAVELER_DUST_CHARM = ITEMS.register("traveler_dust_charm",
            () -> new dev.livingadventurers.item.CharmItem("traveler_dust_charm"));

    // ---- bone demon ----
    public static final DeferredHolder<EntityType<?>, EntityType<BoneDemonEntity>> BONE_DEMON =
            ENTITIES.register("bone_demon", () -> EntityType.Builder.of(BoneDemonEntity::new, MobCategory.MISC)
                    .sized(1.6F, 3.6F).clientTrackingRange(16).fireImmune().build(ID + ":bone_demon"));
    public static final DeferredHolder<EntityType<?>, EntityType<BoneSpikeEntity>> BONE_SPIKE =
            ENTITIES.register("bone_spike", () -> EntityType.Builder.<BoneSpikeEntity>of(BoneSpikeEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F).clientTrackingRange(10).updateInterval(20).noSave().noSummon().build(ID + ":bone_spike"));
    public static final DeferredItem<DeferredSpawnEggItem> BONE_DEMON_EGG = ITEMS.register("bone_demon_spawn_egg",
            () -> new DeferredSpawnEggItem(BONE_DEMON, 0x2A2830, 0xE02A1A, new Item.Properties()));
    public static final DeferredItem<Item> DEMON_BONE = ITEMS.register("demon_bone",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> BONE_DEMON_HEART = ITEMS.register("bone_demon_heart",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC)) {
                @Override
                public boolean isFoil(ItemStack stack) {
                    return true;
                }
            });

    // ---- abyssal core slime ----
    public static final DeferredHolder<EntityType<?>, EntityType<AbyssalCoreSlimeEntity>> ABYSSAL_CORE_SLIME =
            ENTITIES.register("abyssal_core_slime", () -> EntityType.Builder.of(AbyssalCoreSlimeEntity::new, MobCategory.MISC)
                    .sized(3.0F, 2.6F).clientTrackingRange(16).fireImmune().build(ID + ":abyssal_core_slime"));
    public static final DeferredHolder<EntityType<?>, EntityType<AbyssalCoreEntity>> ABYSSAL_CORE =
            ENTITIES.register("abyssal_core", () -> EntityType.Builder.of(AbyssalCoreEntity::new, MobCategory.MISC)
                    .sized(1.1F, 1.1F).clientTrackingRange(16).updateInterval(1).fireImmune().noSave().noSummon().build(ID + ":abyssal_core"));
    public static final DeferredItem<DeferredSpawnEggItem> ABYSSAL_CORE_SLIME_EGG = ITEMS.register("abyssal_core_slime_spawn_egg",
            () -> new DeferredSpawnEggItem(ABYSSAL_CORE_SLIME, 0x2A2440, 0x7AF0FF, new Item.Properties()));
    public static final DeferredItem<Item> ABYSSAL_SHARD = ITEMS.register("abyssal_shard",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> ABYSSAL_HEART = ITEMS.register("abyssal_slime_heart",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC)) {
                @Override
                public boolean isFoil(ItemStack stack) {
                    return true;
                }
            });

    public static final DeferredItem<Item> MAGEBONE = ITEMS.register("magebone",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredHolder<net.minecraft.core.component.DataComponentType<?>, net.minecraft.core.component.DataComponentType<Float>> SHIELD_ABSORB =
            DATA_COMPONENTS.register("shield_absorb", () -> net.minecraft.core.component.DataComponentType.<Float>builder()
                    .persistent(com.mojang.serialization.Codec.FLOAT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.FLOAT).build());
    public static final DeferredItem<BoneBladeItem> BONE_BLADE = ITEMS.register("bone_blade",
            () -> new BoneBladeItem(new Item.Properties().rarity(Rarity.EPIC).attributes(
                    net.minecraft.world.item.component.ItemAttributeModifiers.builder()
                            .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 12.0,
                                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                                    net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                            .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED,
                                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -1.6,
                                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                                    net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                            .add(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE,
                                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(LivingAdventurers.id("bone_blade_reach"), 1.5,
                                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                                    net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                            .build())));
    public static final DeferredItem<BoneShieldItem> BONE_SHIELD = ITEMS.register("bone_shield",
            () -> new BoneShieldItem(new Item.Properties().rarity(Rarity.EPIC).durability(900)));
    public static final DeferredItem<BoneWingsItem> BONE_WINGS = ITEMS.register("bone_wings",
            () -> new BoneWingsItem(new Item.Properties().rarity(Rarity.EPIC).durability(900)));

    // ---- core blocks and the core furnace ----
    private static BlockBehaviour.Properties coreBlock(int light) {
        return BlockBehaviour.Properties.of().strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL).lightLevel(s -> light);
    }
    public static final DeferredBlock<net.minecraft.world.level.block.Block> FLAME_CORE_BLOCK = BLOCKS.registerSimpleBlock("flame_core_block", coreBlock(10));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> FROST_CORE_BLOCK = BLOCKS.registerSimpleBlock("frost_core_block", coreBlock(5));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> STORM_CORE_BLOCK = BLOCKS.registerSimpleBlock("storm_core_block", coreBlock(8));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> SOUL_CORE_BLOCK = BLOCKS.registerSimpleBlock("soul_core_block", coreBlock(8));
    public static final DeferredBlock<net.minecraft.world.level.block.Block> ARCANE_CORE_BLOCK = BLOCKS.registerSimpleBlock("arcane_core_block", coreBlock(8));
    public static final DeferredItem<BlockItem> FLAME_CORE_BLOCK_ITEM = ITEMS.register("flame_core_block",
            () -> new dev.livingadventurers.furnace.CoreBlockItem(FLAME_CORE_BLOCK.get(), new Item.Properties().rarity(Rarity.RARE), "flame"));
    public static final DeferredItem<BlockItem> FROST_CORE_BLOCK_ITEM = ITEMS.register("frost_core_block",
            () -> new dev.livingadventurers.furnace.CoreBlockItem(FROST_CORE_BLOCK.get(), new Item.Properties().rarity(Rarity.RARE), "frost"));
    public static final DeferredItem<BlockItem> STORM_CORE_BLOCK_ITEM = ITEMS.register("storm_core_block",
            () -> new dev.livingadventurers.furnace.CoreBlockItem(STORM_CORE_BLOCK.get(), new Item.Properties().rarity(Rarity.RARE), "storm"));
    public static final DeferredItem<BlockItem> SOUL_CORE_BLOCK_ITEM = ITEMS.register("soul_core_block",
            () -> new dev.livingadventurers.furnace.CoreBlockItem(SOUL_CORE_BLOCK.get(), new Item.Properties().rarity(Rarity.RARE), "soul"));
    public static final DeferredItem<BlockItem> ARCANE_CORE_BLOCK_ITEM = ITEMS.register("arcane_core_block",
            () -> new dev.livingadventurers.furnace.CoreBlockItem(ARCANE_CORE_BLOCK.get(), new Item.Properties().rarity(Rarity.RARE), "arcane"));
    private static BlockBehaviour.Properties furnacePart() {
        return BlockBehaviour.Properties.of().strength(5.0F, 8.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK);
    }
    public static final DeferredBlock<dev.livingadventurers.furnace.FurnacePartBlock> CORE_FURNACE_CASING = BLOCKS.registerBlock("core_furnace_casing", dev.livingadventurers.furnace.FurnacePartBlock::new, furnacePart());
    public static final DeferredBlock<dev.livingadventurers.furnace.FurnacePartBlock> FURNACE_INPUT_VALVE = BLOCKS.registerBlock("furnace_input_valve", dev.livingadventurers.furnace.FurnacePartBlock::new, furnacePart());
    public static final DeferredBlock<dev.livingadventurers.furnace.FurnacePartBlock> FURNACE_OUTPUT_VALVE = BLOCKS.registerBlock("furnace_output_valve", dev.livingadventurers.furnace.FurnacePartBlock::new, furnacePart());
    public static final DeferredBlock<dev.livingadventurers.furnace.FurnacePartBlock> FURNACE_HEAT_VENT = BLOCKS.registerBlock("furnace_heat_vent", dev.livingadventurers.furnace.FurnacePartBlock::new, furnacePart());
    public static final DeferredBlock<dev.livingadventurers.furnace.FurnacePartBlock> FURNACE_VOLCANO = BLOCKS.registerBlock("furnace_volcano", dev.livingadventurers.furnace.FurnacePartBlock::new, furnacePart().lightLevel(s -> 9));
    public static final DeferredItem<BlockItem> CORE_FURNACE_CASING_ITEM = ITEMS.registerSimpleBlockItem(CORE_FURNACE_CASING, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<BlockItem> FURNACE_INPUT_VALVE_ITEM = ITEMS.registerSimpleBlockItem(FURNACE_INPUT_VALVE, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> FURNACE_OUTPUT_VALVE_ITEM = ITEMS.registerSimpleBlockItem(FURNACE_OUTPUT_VALVE, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> FURNACE_HEAT_VENT_ITEM = ITEMS.registerSimpleBlockItem(FURNACE_HEAT_VENT, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> FURNACE_VOLCANO_ITEM = ITEMS.registerSimpleBlockItem(FURNACE_VOLCANO, new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredBlock<CoreFurnaceBlock> CORE_FURNACE = BLOCKS.registerBlock("core_furnace", CoreFurnaceBlock::new,
            BlockBehaviour.Properties.of().strength(5.0F, 8.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                    .lightLevel(s -> s.getValue(CoreFurnaceBlock.LIT) ? 13 : 0));
    public static final DeferredItem<BlockItem> CORE_FURNACE_ITEM = ITEMS.registerSimpleBlockItem(CORE_FURNACE, new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<CoreFurnaceBlockEntity>> CORE_FURNACE_BE =
            BLOCK_ENTITIES.register("core_furnace", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(CoreFurnaceBlockEntity::new, CORE_FURNACE.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<CoreFurnaceMenu>> CORE_FURNACE_MENU =
            MENUS.register("core_furnace", () -> IMenuTypeExtension.create(CoreFurnaceMenu::new));

    // ---- eternal metal ----
    public static final DeferredItem<Item> KEEPER_CORE = ITEMS.register("keeper_core",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> KEEPER_MINERAL = ITEMS.register("keeper_mineral",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<KeeperHeadItem> KEEPER_HEAD = ITEMS.register("keeper_head",
            () -> new KeeperHeadItem(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)));
    public static final DeferredItem<Item> HUT_EMBER = ITEMS.register("hut_ember",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<KeeperHeadItem> HUT_HEAD = ITEMS.register("hut_head",
            () -> new KeeperHeadItem(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)));
    public static final DeferredItem<Item> HUT_HEARTH = ITEMS.register("hut_hearth",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> OAK_ROOT = ITEMS.register("eternal_oak_root", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> SWAMP_SILT = ITEMS.register("far_swamp_silt", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> WOLF_CLAW = ITEMS.register("wolf_claw", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> WATER_TEAR = ITEMS.register("waterman_tear", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> TRAVELER_DUST = ITEMS.register("traveler_dust", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<dev.livingadventurers.alchemy.GrannyElixir> GRANNY_ELIXIR = ITEMS.register("granny_elixir",
            () -> new dev.livingadventurers.alchemy.GrannyElixir(new Item.Properties().rarity(Rarity.EPIC).stacksTo(16)));
    public static final DeferredBlock<dev.livingadventurers.alchemy.GrannyCauldron> GRANNY_CAULDRON = BLOCKS.registerBlock("granny_cauldron",
            dev.livingadventurers.alchemy.GrannyCauldron::new, BlockBehaviour.Properties.of().strength(2.0F).noOcclusion().sound(SoundType.METAL));
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, dev.livingadventurers.item.BleedingEffect> BLEEDING =
            EFFECTS.register("bleeding", dev.livingadventurers.item.BleedingEffect::new);
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, dev.livingadventurers.alchemy.GrannyEffects.Marker> GRANNY_IMMUNITY =
            EFFECTS.register("granny_immunity", () -> new dev.livingadventurers.alchemy.GrannyEffects.Marker(0x7BE0A8));
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, dev.livingadventurers.alchemy.GrannyEffects.Marker> GRANNY_WARD =
            EFFECTS.register("granny_ward", () -> new dev.livingadventurers.alchemy.GrannyEffects.Marker(0xE8C25A));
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

    public static final DeferredHolder<net.minecraft.core.component.DataComponentType<?>, net.minecraft.core.component.DataComponentType<Integer>> CHARGE_LEVEL =
            DATA_COMPONENTS.register("charge_level", () -> net.minecraft.core.component.DataComponentType.<Integer>builder()
                    .persistent(com.mojang.serialization.Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT).build());

    private static DeferredHolder<ArmorMaterial, ArmorMaterial> reaperMaterial(String name) {
        return ARMOR_MATERIALS.register(name, () -> new ArmorMaterial(java.util.Map.of(ArmorItem.Type.HELMET, 3), 15,
                SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.EMPTY,
                java.util.List.of(new ArmorMaterial.Layer(LivingAdventurers.id(name))), 3.0F, 0.1F));
    }
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> REAPER_ARMOR = reaperMaterial("reaper");
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> CLEANSED_REAPER_ARMOR = reaperMaterial("cleansed_reaper");

    private static Item.Properties curse(boolean cleansed) {
        return new Item.Properties().rarity(Rarity.EPIC);
    }

    public static final DeferredItem<Item> BEASTBLADE = ITEMS.register("beastblade",
            () -> new dev.livingadventurers.item.curse.BeastbladeItem(Tiers.NETHERITE, curse(false)
                    .attributes(SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.4F)), false));
    public static final DeferredItem<Item> CLEANSED_BEASTBLADE = ITEMS.register("cleansed_beastblade",
            () -> new dev.livingadventurers.item.curse.BeastbladeItem(Tiers.NETHERITE, curse(true)
                    .attributes(SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.4F)), true));
    public static final DeferredItem<Item> SHIELD_OF_ATONEMENT = ITEMS.register("shield_of_atonement",
            () -> new dev.livingadventurers.item.curse.CurseShieldItem(curse(false).durability(600), false));
    public static final DeferredItem<Item> CLEANSED_SHIELD = ITEMS.register("cleansed_shield_of_atonement",
            () -> new dev.livingadventurers.item.curse.CurseShieldItem(curse(true).durability(600), true));
    public static final DeferredItem<Item> REAPER_HELM = ITEMS.register("reapers_greed_helm",
            () -> new dev.livingadventurers.item.curse.ReaperHelmItem(REAPER_ARMOR, curse(false).durability(407), false));
    public static final DeferredItem<Item> CLEANSED_REAPER_HELM = ITEMS.register("cleansed_reapers_greed_helm",
            () -> new dev.livingadventurers.item.curse.ReaperHelmItem(CLEANSED_REAPER_ARMOR, curse(true).durability(407), true));
    public static final DeferredItem<Item> VOID_PICKAXE = ITEMS.register("void_pickaxe",
            () -> new dev.livingadventurers.item.curse.VoidPickaxeItem(Tiers.NETHERITE, curse(false)
                    .attributes(PickaxeItem.createAttributes(Tiers.NETHERITE, 1, -2.8F)), false));
    public static final DeferredItem<Item> CLEANSED_VOID_PICKAXE = ITEMS.register("cleansed_void_pickaxe",
            () -> new dev.livingadventurers.item.curse.VoidPickaxeItem(Tiers.NETHERITE, curse(true)
                    .attributes(PickaxeItem.createAttributes(Tiers.NETHERITE, 1, -2.8F)), true));
    public static final DeferredItem<Item> SINFUL_TALISMAN = ITEMS.register("sinful_talisman",
            () -> new dev.livingadventurers.item.curse.SinfulTalismanItem(curse(false).stacksTo(1), false));
    public static final DeferredItem<Item> CLEANSED_TALISMAN = ITEMS.register("cleansed_sinful_talisman",
            () -> new dev.livingadventurers.item.curse.SinfulTalismanItem(curse(true).stacksTo(1), true));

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
    public static final DeferredItem<dev.livingadventurers.item.EternalAxe> ETERNAL_AXE = ITEMS.register("eternal_axe",
            () -> new dev.livingadventurers.item.EternalAxe(EternalTier.INSTANCE, eternal().attributes(AxeItem.createAttributes(EternalTier.INSTANCE, 5.0F, -3.0F))));
    public static final DeferredItem<dev.livingadventurers.item.EternalShovel> ETERNAL_SHOVEL = ITEMS.register("eternal_shovel",
            () -> new dev.livingadventurers.item.EternalShovel(EternalTier.INSTANCE, eternal().attributes(ShovelItem.createAttributes(EternalTier.INSTANCE, 1.5F, -3.0F))));
    public static final DeferredItem<dev.livingadventurers.item.EternalHoe> ETERNAL_HOE = ITEMS.register("eternal_hoe",
            () -> new dev.livingadventurers.item.EternalHoe(EternalTier.INSTANCE, eternal().attributes(HoeItem.createAttributes(EternalTier.INSTANCE, -4.0F, 0.0F))));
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
    public static final DeferredItem<DeferredSpawnEggItem> HUT_EGG = ITEMS.register("baba_yaga_hut_spawn_egg",
            () -> new DeferredSpawnEggItem(BABA_YAGA_HUT, 0x6B4A2B, 0xE8A020, new Item.Properties()));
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
                    .displayItems((parameters, output) -> {
                        ITEMS.getEntries().forEach(entry -> output.accept(entry.get()));
                        dev.livingadventurers.abyss.AbyssRegistry.ITEMS.getEntries().forEach(entry -> output.accept(entry.get()));
                    })
                    .build());

    static void register(IEventBus bus) {
        TABS.register(bus);
        dev.livingadventurers.abyss.AbyssRegistry.register(bus);
        SOUNDS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        BLOCK_ENTITIES.register(bus);
        STRUCTURES.register(bus);
        PIECES.register(bus);
        ATTACHMENTS.register(bus);
        ARMOR_MATERIALS.register(bus);
        DATA_COMPONENTS.register(bus);
        EFFECTS.register(bus);
    }

    private ModRegistry() {}
}
