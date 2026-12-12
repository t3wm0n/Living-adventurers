package dev.livingadventurers.trade;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.gear.GearScanner;
import dev.livingadventurers.guild.QuestManager;
import dev.livingadventurers.item.Magestone;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import dev.livingadventurers.entity.StaffRole;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Stock of the guild shop. Fixed goods come from data/&lt;ns&gt;/guild_shop/*.json:
 * {"goods":[{"item","count","cost":{"stone":"common|pure|true|black","count"},"min_rank","max_uses"}]}.
 * Items of absent mods are skipped, so packs and other mods can add their own goods.
 * Gear from the scanned buckets (any mod) is added on top, matching the buyer's rank.
 */
public final class GuildShop {
    private record Good(Item item, int count, Magestone stone, int price, AdventurerRank minRank, int maxUses, boolean seal) {}

    private static final List<Good> GOODS = new ArrayList<>();

    private static final Map<String, List<Good>> STAFF = new HashMap<>();

    public static void reset() {
        GOODS.clear();
    }

    public static void resetStaff() {
        STAFF.clear();
    }

    public static void read(ResourceLocation id, JsonObject json) {
        parse(json, GOODS);
    }

    public static void readStaff(ResourceLocation id, JsonObject json) {
        parse(json, STAFF.computeIfAbsent(id.getPath(), k -> new ArrayList<>()));
    }

    private static void parse(JsonObject json, List<Good> into) {
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "goods")) {
            JsonObject o = element.getAsJsonObject();
            JsonObject cost = GsonHelper.getAsJsonObject(o, "cost");
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(GsonHelper.getAsString(o, "item")))
                    .ifPresent(item -> into.add(new Good(item,
                            Math.max(1, GsonHelper.getAsInt(o, "count", 1)),
                            Magestone.parse(GsonHelper.getAsString(cost, "stone", "common"), Magestone.COMMON),
                            Math.max(1, Math.min(64, GsonHelper.getAsInt(cost, "count", 1))),
                            AdventurerRank.parse(GsonHelper.getAsString(o, "min_rank", "E"), AdventurerRank.E),
                            Math.max(1, GsonHelper.getAsInt(o, "max_uses", 8)), GsonHelper.getAsBoolean(o, "seal", false))));
        }
    }

    /** Only goods the player's rank allows are offered, so nothing above the rank can be bought. */
    public static MerchantOffers offers(ServerPlayer player, StaffRole role) {
        AdventurerRank rank = QuestManager.rankData(player).rank();
        MerchantOffers offers = new MerchantOffers();
        List<Good> goods = role == StaffRole.TRADER ? GOODS : STAFF.getOrDefault(role.id(), List.of());

        if (role == StaffRole.TRADER) {
            // Exchange with a fee of one stone. Black stones cannot be made this way.
            offers.add(new MerchantOffer(new ItemCost(Magestone.COMMON.item(), 9), Magestone.PURE.stack(1), 64, 0, 0.0F));
            if (rank.atLeast(AdventurerRank.B)) {
                offers.add(new MerchantOffer(new ItemCost(Magestone.PURE.item(), 9), Magestone.TRUE.stack(1), 64, 0, 0.0F));
            }
        }

        long day = player.level().getGameTime() / 24000L;
        for (Good good : goods) {
            if (!rank.atLeast(good.minRank())) continue;
            offers.add(new MerchantOffer(new ItemCost(good.stone().item(), good.price()),
                    good.seal() ? Optional.of(new ItemCost(ModRegistry.GUILD_SEAL.get(), 1)) : Optional.empty(),
                    dev.livingadventurers.compat.tiers.TiersCompat.apply(new ItemStack(good.item(), good.count()), rank.ordinal(),
                            RandomSource.create(good.item().hashCode() ^ player.getUUID().getLeastSignificantBits() ^ (day * 0x9E3779B97F4A7C15L))), good.maxUses(), 0, 0.0F));
        }

        if (role != StaffRole.SMITH) return offers;
        // The same player sees the same gear all day.
        RandomSource random = RandomSource.create(player.getUUID().getLeastSignificantBits() ^ (day * 0x9E3779B97F4A7C15L));
        GearScanner.Category[] categories = GearScanner.Category.values();
        int pieces = 3 + rank.ordinal() / 2;
        for (int i = 0; i < pieces; i++) {
            ItemStack gear = dev.livingadventurers.compat.tiers.TiersCompat.apply(GearScanner.pick(categories[random.nextInt(categories.length)], rank, random), rank.ordinal(), random);
            if (gear.isEmpty()) continue;
            int price = 6 + rank.ordinal() * rank.ordinal() * 3 + random.nextInt(6);
            // From rank S the best gear also asks for a guild seal.
            Optional<ItemCost> seal = rank.atLeast(AdventurerRank.S) ? Optional.of(new ItemCost(ModRegistry.GUILD_SEAL.get(), 1)) : Optional.empty();
            offers.add(new MerchantOffer(StonePrice.cost(price), seal, gear, 1, 0, 0.0F));
        }
        return offers;
    }

    private GuildShop() {}
}
