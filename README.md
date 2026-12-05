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

## 1.3: journeys, rumors, relics
- Journey quests (board / guildmaster, ranks E-A) have stages: reach, inspect, clue, riddle, defeat. Sites are built when you come within 64 blocks. Party members share stage progress.
- Rumors: guildmaster (free, 1/day, ~24 block accuracy) or any adventurer (2 common magestones, ~80 blocks). Cache is buried near a small cairn. Map fragments sharpen rumors. Journal has a Rumors tab.
- Tracker's Compass prints direction and distance to journey sites and rumors.
- Relics: own passive relics (work in hotbar/off hand). Rewards also draw from mods listed in `relics.sourceMods` (default artifacts, relics) by item rarity; `data/<ns>/relic_tiers/*.json` can force tiers or exclude items.
- Test: `/give @s livingadventurers:inscribed_stone`, `hidden_cache`, `tracker_compass`, `map_fragment`.

## 1.3.1: camp themes and guarded chest
- Camps match the biome: desert (awning, adobe, dome hall), snow (yurts, spruce lodge), jungle (treehouse with bridge), mountains (cave with ladder shaft), otherwise the old camps.
- Taking anything from a camp chest makes that camp's adventurers hostile to you (kept after relog). Chest loot tier follows camp rank (`chests/camp_t1..t4`).

## 1.3.2: prices, new classes, camp layouts
- Asking an adventurer for a rumor shows the price and needs confirmation; each adventurer can be asked once.
- Adventurer prices x4; each player rank lowers them (SSS about -25%).
- New styles: paladin, priest (need `paladins`), assassin (`rogues`), bard, dark mage (`spell_engine`). Config `styles.withoutMods` allows them without the mods.
- Camps: random rotation/mirror, raised houses with steps, uneven rim, real beds or wool bedrolls, random corner (field, sleeping tent, practice yard, smithy, kitchen), taller/shorter jungle treehouses.

## 1.4: rank exams
- Experience no longer raises the rank by itself: at full XP the guildmaster offers an exam (config `exams.enabled`, `exams.fee`).
- Fee in magestones (grows with rank, paid once per rank; a failed or abandoned trial is retried for free), then a trial: elite hunt or multi-stage journey. Trials are quests with `"exam": true` and `rank` = the rank being left (`data/*/quests/exam_*.json`).
- Passing gives the new rank, the quest reward and a Guild Seal. Seals also drop from A+ elite hunts.
- Shop: totem and enchanted apple cost a seal (`"seal": true` in guild_shop goods); from rank S the daily gear asks for one too.

## 1.4.1: new guild hall
- Two-storey hall (library, reception desk, quest board inside and outside, lantern lighting); guildmaster behind the desk, the new Guild Merchant (`livingadventurers:guild_trader`) upstairs by the shelves. The shop moved from the guildmaster's menu to the merchant.
- Spawn: only 6-10 chunks from a `#minecraft:village` start (not part of it), 8% chance per candidate, flat dry land (`village_min_chunks`, `village_max_chunks`, `chance` in `worldgen/structure/guild.json`). Existing guilds are not rebuilt.
- Quest board is now a thin wall plate.

## 1.5: labyrinth and the Keeper
- Ruins with a Labyrinth Portal generate in the overworld (`dungeon_ruins`). Right-click the portal to enter; use the exit portal inside to return.
- Separate dimension `livingadventurers:dungeon`; every party (or solo player) has its own plot, so groups never meet. A plot regenerates when its last occupant is gone and someone enters.
- Entry: guild member, rank from `dungeon.minRank` (default B). Ops: `/adventurer dungeon enter|leave|reset`.
- Three stacked maze levels joined by ramps, no lighting (bring your own light: placing light sources is allowed). Hidden trap tiles, secret walls (right-click) and loot chests. Until the Keeper dies the plot is locked: breaking, placing, fluids, explosions, pistons, mob griefing, ender pearls and chorus fruit are blocked. Other mods' own build/teleport tools cannot be guaranteed against.
- Keeper: shield falls only when all 3 arena mechanisms are pressed; shield returns at 66% and 33% health. Attacks (telegraphed): slam, charge, rune strikes, temporary walls.
- Reward per player (cooldown `dungeon.rewardCooldownMinutes`): 2 guild seals, true and black magestones, an SS relic, plus a boss chest.
- The Keeper uses GeckoLib 4 (required mod, `geckolib_version` in gradle.properties): model geo/entity/keeper.geo.json, animations animations/entity/keeper.animation.json, glow mask texture, orbiting shield crystals shown while shielded.

## 1.6: tavern
- Guildmaster dialog, "Tavern": pay magestones to upgrade (`tavern.costs`, default 100 common, 40 pure, 15 true, 5 black). Each level moves a tradesman in: merchant (goods, exchange), smith (rank gear, materials), alchemist, scholar. Goods: `data/<ns>/staff_shop/<role>.json`, same format as `guild_shop`.
- The hall no longer spawns a merchant; the guild shop's gear moved to the smith.

## 1.7: mimics and mad adventurers
- Mimic (GeckoLib): looks like a chest (labyrinth) or a grass, cobblestone, pumpkin, snow or sandstone block (overworld, rare, chosen by the ground). Reveals when a player comes within 3 blocks, touches or hits it. Half of the labyrinth's outer chests are mimics.
- Mad Adventurer (GeckoLib): slow, leaps at players from 4-14 blocks after a short crouch. Spawns at night in the overworld and on the labyrinth's upper levels. Drops black magestones sometimes.
- Spawn weights: `data/livingadventurers/neoforge/biome_modifier/`.

## 1.8: labyrinth skeletons
- Skeleton Warrior (GeckoLib): rusted armour, sword and shield; blows from the front are cut to a third. Spawns in the labyrinth.
- Skeleton Mage (GeckoLib): hooded, robe colour = school (fire, frost, lightning, soul); casts bolts via `SpellEngineCompat.bolt` (also used by adventurer mages). Spawns on the labyrinth's upper levels only when Spell Engine (or Spell Power / Iron's Spellbooks) is loaded; the egg works anywhere.
- Both are in `minecraft:undead` and `minecraft:skeletons` entity tags.

## 1.9: elemental mini-bosses
- Storm Wolf, Flame Phoenix, Frost Bear, Soul Stag, Arcane Fox (GeckoLib). 100 health (`elementals.health`, `elementals.damageScale`), boss bar, telegraphed abilities, each drops its Core, true/pure magestones and sometimes black ones.
- Wolf: lightning dash, thunder howl, sparks. Phoenix (flies): fire dive, ember rain, one rebirth. Bear: glacier slam, ice spikes, chilling bites. Stag: soul drain (heals), wither charge, blinding wail. Fox: blink, rune bursts, arcane missiles.
- Rare natural spawns by biome (`data/livingadventurers/neoforge/biome_modifier/`). Bolts use `SpellEngineCompat.bolt` (school `arcane` added).

## Known limits
- Caster gear is detected by attributes (spell_power:*, or *spell_power / *max_mana from other magic mods).
  Mages wear matching robe sets; without a magic mod they wear dyed leather.
- Spell Engine: mages cast this mod's own bolt themed by the staff's school, not Spell Engine spells.
- Apotheosis: reflective bridge written against the 8.9.0 sources (branch 1.21): affixes on rank A+ weapons,
  random gems in sockets (S gets at least 1 socket, SS/SSS at least 2), world tier raises stats. Not run in game.
  Affixes need a player within 128 blocks when the adventurer is equipped.
- Parties: only kill quests share progress; fetch and elite quests stay personal. Invitations expire after 5 minutes and are not saved.
- Guild shop stock of gear is rolled per player per day from the scanned gear of all mods.
- FzzyConfig is not used; config is the native NeoForge one.
- Camps place blocks in the world (disable with `bases.enabled=false`).
