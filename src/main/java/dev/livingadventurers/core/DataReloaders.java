package dev.livingadventurers.core;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.guild.QuestDefinition;
import dev.livingadventurers.relic.RelicPool;
import dev.livingadventurers.trade.GuildShop;
import dev.livingadventurers.trade.TradePool;
import dev.livingadventurers.world.MineOres;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.Map;
import java.util.function.BiConsumer;

public final class DataReloaders {
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(listener("rank_settings", RankSettings::reset, DataReloaders::readRanks));
        event.addListener(listener("quests", QuestDefinition::reset, QuestDefinition::read));
        event.addListener(listener("trade_pools", TradePool::reset, TradePool::read));
        event.addListener(listener("guild_shop", GuildShop::reset, GuildShop::read));
        event.addListener(listener("staff_shop", GuildShop::resetStaff, GuildShop::readStaff));
        event.addListener(listener("relic_tiers", RelicPool::reset, RelicPool::read));
        event.addListener(listener("mine_ores", MineOres::reset, MineOres::read));
    }

    private static void readRanks(ResourceLocation id, JsonObject json) {
        for (String key : json.keySet()) {
            AdventurerRank rank = AdventurerRank.parse(key, null);
            if (rank == null) continue;
            JsonObject o = GsonHelper.getAsJsonObject(json, key);
            RankSettings base = RankSettings.get(rank);
            int min = Math.max(1, GsonHelper.getAsInt(o, "group_min", base.groupMin()));
            RankSettings.put(rank, new RankSettings(
                    Math.max(0, GsonHelper.getAsDouble(o, "weight", base.weight())),
                    GsonHelper.getAsDouble(o, "health", base.health()),
                    GsonHelper.getAsDouble(o, "damage", base.damage()),
                    GsonHelper.getAsDouble(o, "armor", base.armor()),
                    min,
                    Math.max(min, GsonHelper.getAsInt(o, "group_max", base.groupMax())),
                    GsonHelper.getAsInt(o, "xp_to_next", base.xpToNext()),
                    GsonHelper.getAsInt(o, "enchant_level", base.enchantLevel())));
        }
    }

    private static SimpleJsonResourceReloadListener listener(String folder, Runnable reset,
                                                             BiConsumer<ResourceLocation, JsonObject> reader) {
        return new SimpleJsonResourceReloadListener(new Gson(), folder) {
            @Override
            protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
                reset.run();
                files.forEach((id, element) -> {
                    try {
                        reader.accept(id, GsonHelper.convertToJsonObject(element, folder));
                    } catch (RuntimeException e) {
                        LivingAdventurers.LOGGER.error("Invalid {} file {}: {}", folder, id, e.getMessage());
                    }
                });
            }
        };
    }

    private DataReloaders() {}
}
