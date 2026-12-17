package dev.livingadventurers;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue NATURAL_SPAWN = B.comment("Spawn wandering adventurer groups near players")
            .define("spawn.enabled", true);
    public static final ModConfigSpec.IntValue SPAWN_INTERVAL = B.comment("Seconds between spawn attempts")
            .defineInRange("spawn.intervalSeconds", 180, 10, 36000);
    public static final ModConfigSpec.DoubleValue SPAWN_CHANCE = B.defineInRange("spawn.chance", 0.35D, 0.0D, 1.0D);
    public static final ModConfigSpec.IntValue NEARBY_CAP = B.comment("No natural spawns if this many adventurers are within 128 blocks")
            .defineInRange("spawn.nearbyCap", 6, 0, 100);

    public static final ModConfigSpec.BooleanValue BASES = B.comment("Allow adventurer camps to appear and grow (places blocks)")
            .define("bases.enabled", true);
    public static final ModConfigSpec.IntValue MAX_BASES = B.defineInRange("bases.max", 12, 0, 200);
    public static final ModConfigSpec.IntValue DAYS_PER_RANK = B.comment("In-game days of play per base rank-up")
            .defineInRange("bases.daysPerRank", 3, 1, 1000);
    public static final ModConfigSpec.DoubleValue ELITE_BASE_CHANCE = B.comment("Chance for a base to advance past rank S")
            .defineInRange("bases.beyondSChance", 0.1D, 0.0D, 1.0D);

    public static final ModConfigSpec.IntValue ALERT_RADIUS = B.defineInRange("combat.alertRadius", 24, 4, 96);
    public static final ModConfigSpec.DoubleValue DIFFICULTY_BONUS = B.comment("Stat bonus per vanilla difficulty step above Easy, and per Apotheosis world tier")
            .defineInRange("combat.difficultyBonus", 0.1D, 0.0D, 2.0D);

    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> EXCLUDED_GEAR_MODS =
            B.comment("Mod ids whose weapons and armor adventurers must never use")
                    .defineListAllowEmpty("gear.excludedMods", java.util.List.of(), () -> "", o -> o instanceof String);
    public static final ModConfigSpec.IntValue MAX_GEAR_DAMAGE = B.comment("Items with a larger attack damage bonus are ignored")
            .defineInRange("gear.maxAttackDamage", 60, 1, 100000);

    public static final ModConfigSpec.DoubleValue CURSED_CHANCE = B.comment("Chance per SS/SSS dungeon chest to hold one cursed item")
            .defineInRange("loot.cursedItemChance", 0.01D, 0.0D, 1.0D);

    public static final ModConfigSpec.BooleanValue STONES_ENABLED = B.comment("Hostile mobs drop magestones")
            .define("stones.enabled", true);
    public static final ModConfigSpec.DoubleValue STONE_CHANCE = B.comment("Drop chance of a common magestone from an ordinary hostile mob")
            .defineInRange("stones.chance", 0.35D, 0.0D, 1.0D);
    public static final ModConfigSpec.IntValue STONE_MIN_STRENGTH = B.comment("Mobs weaker than this (max health + 3 x attack damage) drop nothing")
            .defineInRange("stones.minStrength", 8, 0, 100000);
    public static final ModConfigSpec.IntValue STONE_PURE_STRENGTH = B.comment("Strength from which mobs drop pure magestones")
            .defineInRange("stones.pureStrength", 60, 1, 100000);
    public static final ModConfigSpec.IntValue STONE_TRUE_STRENGTH = B.comment("Strength from which mobs always drop true magestones")
            .defineInRange("stones.trueStrength", 150, 1, 100000);
    public static final ModConfigSpec.DoubleValue BLACK_CHANCE = B.comment("Chance of a black magestone from a weaker Nether mob")
            .defineInRange("stones.blackChance", 0.06D, 0.0D, 1.0D);
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> STONE_EXCLUDED =
            B.comment("Entity ids that never drop magestones")
                    .defineListAllowEmpty("stones.excludedEntities", java.util.List.of(), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.IntValue PARTY_MAX = B.comment("Maximum players in one party")
            .defineInRange("party.maxSize", 6, 2, 32);
    public static final ModConfigSpec.IntValue PARTY_SHARE_RADIUS = B.comment("Blocks within which party members share kill progress")
            .defineInRange("party.shareRadius", 48, 8, 512);

    public static final ModConfigSpec.BooleanValue RELICS_ENABLED = B.comment("Quest and cache rewards may include relics")
            .define("relics.enabled", true);
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> DUNGEON_LOOT_ITEMS =
            B.comment("Item ids that may appear in S+ dungeon chests; ids of missing mods are ignored")
                    .defineListAllowEmpty("dungeon.lootItems", java.util.List.of("apotheosis:gem_dust", "apotheosis:gem_fused_slate",
                            "apotheosis:sigil_of_socketing", "apotheosis:sigil_of_withdrawal", "apotheosis:sigil_of_rebirth",
                            "apotheosis:sigil_of_enhancement", "apotheosis:sigil_of_unnaming", "apotheosis:rare_material",
                            "apotheosis:epic_material", "apotheosis:mythic_material"), () -> "", o -> o instanceof String);
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> RELIC_MODS =
            B.comment("Mod ids whose single-stack, non-block items join the relic pools (tier by item rarity; relic_tiers data files can override)")
                    .defineListAllowEmpty("relics.sourceMods", java.util.List.of("artifacts", "relics", "jewelry", "additional_jewelry", "additionaljewelry", "additional_rpg_jewelry"), () -> "", o -> o instanceof String);
    public static final ModConfigSpec.DoubleValue RELIC_ELITE_CHANCE = B.comment("Chance of a relic from an elite hunt")
            .defineInRange("relics.eliteChance", 0.4D, 0.0D, 1.0D);
    public static final ModConfigSpec.IntValue RUMOR_MAX = B.comment("Rumors a player can carry at once")
            .defineInRange("rumors.max", 3, 1, 20);
    public static final ModConfigSpec.IntValue RUMOR_COST = B.comment("Common magestones an adventurer asks for a rumor")
            .defineInRange("rumors.adventurerCost", 2, 0, 64);

    public static final ModConfigSpec.BooleanValue STYLES_WITHOUT_MODS = B.comment("Paladins, priests, assassins, bards and dark mages appear even without their RPG Series mods (vanilla gear)")
            .define("styles.withoutMods", false);

    public static final ModConfigSpec.BooleanValue EXAMS_ENABLED = B.comment("Experience alone does not raise the rank; an exam at the guildmaster is needed")
            .define("exams.enabled", true);
    public static final ModConfigSpec.IntValue EXAM_FEE = B.comment("Base exam fee in magestones (grows with the rank)")
            .defineInRange("exams.fee", 5, 0, 64);

    public static final ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> TAVERN_COSTS =
            B.comment("Tavern upgrade costs: common, pure, true, black magestones (merchant, smith, alchemist, scholar)")
                    .defineList("tavern.costs", java.util.List.of(100, 40, 15, 5), () -> 1, o -> o instanceof Integer i && i > 0 && i <= 2304);

    public static final ModConfigSpec.DoubleValue ELEMENTAL_HEALTH = B.comment("Health of elemental mini-bosses")
            .defineInRange("elementals.health", 100.0D, 10.0D, 100000.0D);
    public static final ModConfigSpec.DoubleValue ELEMENTAL_DAMAGE = B.comment("Damage multiplier of elemental mini-bosses")
            .defineInRange("elementals.damageScale", 1.0D, 0.1D, 100.0D);

    public static final ModConfigSpec.IntValue DUNGEON_MIN_RANK = B.comment("Minimum rank index to enter the labyrinth (0=F ... see AdventurerRank order)")
            .defineInRange("dungeon.minRank", 3, 0, 12);
    public static final ModConfigSpec.DoubleValue DUNGEON_BOSS_HEALTH = B.comment("Labyrinth Keeper health")
            .defineInRange("dungeon.bossHealth", 450.0D, 20.0D, 100000.0D);
    public static final ModConfigSpec.IntValue DUNGEON_REWARD_COOLDOWN = B.comment("Minutes before the same player can get the boss reward again")
            .defineInRange("dungeon.rewardCooldownMinutes", 60, 0, 100000);

    public static final ModConfigSpec.DoubleValue SOUND_FURNACE = B.comment("Core Furnace sound volume multiplier (0.0 = mute)")
            .defineInRange("sound.coreFurnace", 1.0D, 0.0D, 2.0D);
    public static final ModConfigSpec.DoubleValue SOUND_TURBINE = B.comment("Thermal Turbine rotor sound volume multiplier")
            .defineInRange("sound.thermalTurbine", 1.0D, 0.0D, 2.0D);
    public static final ModConfigSpec.DoubleValue SOUND_PRESS = B.comment("Vacuum Press sound volume multiplier")
            .defineInRange("sound.vacuumPress", 1.0D, 0.0D, 2.0D);
    public static final ModConfigSpec.DoubleValue SOUND_INDUCTION_MILL = B.comment("Induction Rolling Mill sound volume multiplier")
            .defineInRange("sound.inductionMill", 1.0D, 0.0D, 2.0D);
    public static final ModConfigSpec.DoubleValue SOUND_FRAGMENTATOR = B.comment("Fragmentator sound volume multiplier")
            .defineInRange("sound.fragmentator", 1.0D, 0.0D, 2.0D);
    public static final ModConfigSpec.DoubleValue SOUND_POLYMERIZER = B.comment("Polymerizer sound volume multiplier")
            .defineInRange("sound.polymerizer", 1.0D, 0.0D, 2.0D);
    public static final ModConfigSpec.DoubleValue SOUND_ASSEMBLER = B.comment("Atomic Assembler sound volume multiplier")
            .defineInRange("sound.atomicAssembler", 1.0D, 0.0D, 2.0D);
    public static final ModConfigSpec.DoubleValue SOUND_REACTOR = B.comment("Singularity Reactor sound volume multiplier")
            .defineInRange("sound.singularityReactor", 1.0D, 0.0D, 2.0D);
    public static final ModConfigSpec.DoubleValue SOUND_GENERATORS = B.comment("Storm & Abyssal Generators sound volume multiplier")
            .defineInRange("sound.generators", 1.0D, 0.0D, 2.0D);
    public static final ModConfigSpec.DoubleValue SOUND_EXCAVATOR = B.comment("Rotary Excavator sound volume multiplier")
            .defineInRange("sound.rotaryExcavator", 1.0D, 0.0D, 2.0D);
    public static final ModConfigSpec.DoubleValue SOUND_CHARGING_PAD = B.comment("Induction Charging Pad sound volume multiplier")
            .defineInRange("sound.chargingPad", 1.0D, 0.0D, 2.0D);
    public static final ModConfigSpec.DoubleValue SOUND_JETPACK = B.comment("Jetpack engine sound volume multiplier")
            .defineInRange("sound.jetpack", 1.0D, 0.0D, 2.0D);
    public static final ModConfigSpec.DoubleValue SOUND_DRILL = B.comment("Void Drill idle & mining sound volume multiplier")
            .defineInRange("sound.voidDrill", 1.0D, 0.0D, 2.0D);
    public static final ModConfigSpec.DoubleValue SOUND_PORTAL = B.comment("Portal Gun & Rift Portal sound volume multiplier")
            .defineInRange("sound.portals", 1.0D, 0.0D, 2.0D);

    public static final ModConfigSpec SPEC = B.build();

    private Config() {}
}

