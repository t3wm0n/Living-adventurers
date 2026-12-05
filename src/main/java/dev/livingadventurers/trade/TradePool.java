package dev.livingadventurers.trade;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.livingadventurers.core.AdventurerRank;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;

/** data/<ns>/trade_pools/*.json: {"trades":[{"type":"sell|buy","item","count","price","min_rank"}]} */
public final class TradePool {
    /** sell = adventurer sells the item for common magestones; otherwise buys it for them. */
    public record Entry(boolean sell, Item item, int count, int price, AdventurerRank minRank) {}

    private static final List<Entry> ENTRIES = new ArrayList<>();

    public static void reset() {
        ENTRIES.clear();
    }

    public static void read(ResourceLocation id, JsonObject json) {
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "trades")) {
            JsonObject o = element.getAsJsonObject();
            // Unknown ids (absent mods) are skipped.
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(GsonHelper.getAsString(o, "item")))
                    .ifPresent(item -> ENTRIES.add(new Entry(
                            GsonHelper.getAsString(o, "type", "sell").equals("sell"), item,
                            Math.max(1, GsonHelper.getAsInt(o, "count", 1)),
                            Math.max(1, Math.min(64, GsonHelper.getAsInt(o, "price", 1))),
                            AdventurerRank.parse(GsonHelper.getAsString(o, "min_rank", "E"), AdventurerRank.E))));
        }
    }

    public static List<Entry> available(AdventurerRank rank) {
        return new ArrayList<>(ENTRIES.stream().filter(e -> rank.atLeast(e.minRank())).toList());
    }

    private TradePool() {}
}
