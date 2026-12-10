package dev.livingadventurers.relic;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.livingadventurers.Config;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.explore.ExploreManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Relic reward pools by tier 1..3. Always holds the mod's own relics; items of the configured addon mods
 * (Artifacts, Relics, ...) join by rarity when installed. Data files in relic_tiers/ can force tiers or exclude items.
 */
public final class RelicPool {
    private static final Map<ResourceLocation, Integer> FORCED = new HashMap<>();
    private static final Set<ResourceLocation> EXCLUDED = new HashSet<>();
    private static List<List<Item>> cache;

    public static void reset() {
        FORCED.clear();
        EXCLUDED.clear();
        cache = null;
    }

    /** relic_tiers file: {"tiers": {"1": [ids], "2": [ids], "3": [ids]}, "exclude": [ids]}. Unknown ids are ignored. */
    public static void read(ResourceLocation file, JsonObject json) {
        if (json.has("tiers")) {
            JsonObject tiers = GsonHelper.getAsJsonObject(json, "tiers");
            for (String key : tiers.keySet()) {
                int tier = Math.max(1, Math.min(3, Integer.parseInt(key)));
                for (JsonElement id : GsonHelper.getAsJsonArray(tiers, key)) FORCED.put(ResourceLocation.parse(id.getAsString()), tier);
            }
        }
        if (json.has("exclude")) {
            for (JsonElement id : GsonHelper.getAsJsonArray(json, "exclude")) EXCLUDED.add(ResourceLocation.parse(id.getAsString()));
        }
        cache = null;
    }

    private static boolean isJewelry(ResourceLocation id) {
        return id.getNamespace().contains("jewelry");
    }

    /** Rarity decides the tier; jewelry mostly shares one rarity, so its metal and gem count too. */
    private static int tierOf(Item item, ResourceLocation id) {
        int tier = tierOf(item.getDefaultInstance().getRarity());
        if (!isJewelry(id)) return tier;
        String p = id.getPath();
        int by = p.contains("netherite") || p.contains("diamond") || p.contains("dragon") ? 3
                : p.contains("gold") || p.contains("emerald") || p.contains("ruby") || p.contains("sapphire") || p.contains("amethyst") ? 2 : 1;
        return Math.max(tier, by);
    }

    private static int tierOf(Rarity rarity) {
        return rarity == Rarity.COMMON || rarity == Rarity.UNCOMMON ? 1 : rarity == Rarity.RARE ? 2 : 3;
    }

    private static List<List<Item>> pools() {
        if (cache != null) return cache;
        List<List<Item>> pools = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (Item item : ownRelics()) pools.get(tierOf(item.getDefaultInstance().getRarity()) - 1).add(item);
        Set<String> mods = new HashSet<>();
        for (Object o : Config.RELIC_MODS.get()) mods.add(String.valueOf(o).toLowerCase());
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (id.getNamespace().equals(LivingAdventurers.MOD_ID) || EXCLUDED.contains(id)) continue;
            Integer forced = FORCED.get(id);
            if (forced != null) {
                pools.get(forced - 1).add(item);
            } else if ((mods.contains(id.getNamespace()) || isJewelry(id)) && item.getDefaultMaxStackSize() == 1
                    && !(item instanceof BlockItem) && !(item instanceof SpawnEggItem)) {
                pools.get(tierOf(item, id) - 1).add(item);
            }
        }
        cache = pools;
        return pools;
    }

    public static List<Item> ownRelics() {
        return List.of(ModRegistry.TRACKER_COMPASS.get(), ModRegistry.RELIC_LANTERN.get(), ModRegistry.WAYFARER_CHARM.get(),
                ModRegistry.MINER_SIGIL.get(), ModRegistry.EMBER_HEART.get(), ModRegistry.STONEHEART_AMULET.get());
    }

    /** One relic for the rank's tier, falling back to lower tiers; empty if relics are disabled. */
    public static ItemStack roll(AdventurerRank rank, RandomSource random) {
        if (!Config.RELICS_ENABLED.get()) return ItemStack.EMPTY;
        List<List<Item>> pools = pools();
        for (int tier = ExploreManager.tier(rank); tier >= 1; tier--) {
            List<Item> pool = pools.get(tier - 1);
            if (!pool.isEmpty()) return dev.livingadventurers.compat.tiers.TiersCompat.apply(new ItemStack(pool.get(random.nextInt(pool.size()))), rank.ordinal(), random);
        }
        return ItemStack.EMPTY;
    }

    private RelicPool() {}
}
