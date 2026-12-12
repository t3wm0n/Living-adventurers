# Living Adventurers (NeoForge 1.21.1, Java 21)

**Status: never compiled or run.** It was written without access to the NeoForge and Mojang repositories.

## IntelliJ IDEA
1. File > Open > select this folder (the one with `build.gradle`), open as a Gradle project.
2. Settings > Build Tools > Gradle > Gradle JVM: JDK 21.
3. Wait for sync (first one downloads and decompiles Minecraft; needs internet and a few minutes).
4. Gradle panel > Tasks > build > build. Run configs for client/server appear after sync.

## Build
    ./gradlew build          # jar appears in build/libs/
    ./gradlew runClient      # dev client
Or push to GitHub: `.github/workflows/build.yml` builds the jar and uploads it as an artifact.

## Test in game (cheats on)
    /adventurer gear
    /adventurer spawn A mage        (styles: warrior, archer, mage)
    /adventurer spawn SSS warrior   (boss)
    /adventurer group C
    /adventurer base create E       (then /adventurer base advance, walk 32+ blocks away)
    /adventurer base list
    /adventurer guild join
    /adventurer rank get | set B | addxp 500
    /adventurer quests reset
    /locate structure livingadventurers:guild
    /place structure livingadventurers:guild
    /summon livingadventurers:adventurer
Magestones (/give @s livingadventurers:magestone, pure_magestone, true_magestone, black_magestone) drop from hostile mobs by strength.
Adventurer's Journal (3 paper + ink sac + magestone, or a free one when joining the guild): right click for missions, profile, party.
Party: create it in the journal, invite online players (leader), accept in the invitee's journal. Party members share one contract board and kill progress within 48 blocks.
Guildmaster dialogue -> Guild shop: goods for magestones by rank, stone exchange (9 common -> 1 pure, 9 pure -> 1 true).

Right click an adventurer or the Guildmaster for the dialogue wheel (mouse or keys 1-8): trade, errands, contracts.
Camps: three looks per stage, chosen per camp. Stage 3 digs a spiral shaft to a cave with leftover ore.
To see one: `/adventurer base create A` (create several to compare looks).

## Data driven (datapack-overridable)
`data/livingadventurers/`: rank_settings, mine_ores, quests, trade_pools, guild_shop, loot_table, tags/item/gear_blacklist, worldgen.
Mod config: `config/livingadventurers-common.toml`.
