package dev.livingadventurers.trade;

import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.gear.GearScanner;
import dev.livingadventurers.item.Magestone;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.List;
import java.util.Optional;

public final class AdventurerTrades {
    /** Everything bought from an adventurer costs this many times the pool price for a rank E player. */
    public static final int MARKUP = 4;
    private static final double RANK_DISCOUNT = 0.035D;

    /** Share of the listed price paid by a player of the given rank: 1.0 at E, about 0.75 at SSS. */
    public static double priceFactor(AdventurerRank playerRank) {
        return 1.0D - RANK_DISCOUNT * playerRank.ordinal();
    }

    /** Per-player discount, the way villagers apply reputation. Selling to the adventurer is unaffected. */
    public static void applyDiscount(MerchantOffers offers, AdventurerRank playerRank) {
        double factor = priceFactor(playerRank);
        for (MerchantOffer offer : offers) {
            int base = offer.getBaseCostA().getCount();
            offer.setSpecialPriceDiff(offer.getBaseCostA().is(Magestone.COMMON.item()) || offer.getBaseCostA().is(Magestone.PURE.item())
                    || offer.getBaseCostA().is(Magestone.TRUE.item()) ? -(int) Math.round(base * (1.0D - factor)) : 0);
        }
    }

    public static MerchantOffers create(AdventurerRank rank, RandomSource random) {
        MerchantOffers offers = new MerchantOffers();
        List<TradePool.Entry> pool = TradePool.available(rank);
        int amount = 3 + rank.ordinal() / 2;
        for (int i = 0; i < amount && !pool.isEmpty(); i++) {
            TradePool.Entry e = pool.remove(random.nextInt(pool.size()));
            if (e.sell()) {
                offers.add(new MerchantOffer(StonePrice.cost(e.price() * MARKUP),
                        dev.livingadventurers.compat.tiers.TiersCompat.apply(new ItemStack(e.item(), e.count()), rank.ordinal(), random), 8, 2, 0.05F));
            } else {
                offers.add(new MerchantOffer(new ItemCost(e.item(), e.count()),
                        StonePrice.stack(e.price()), 12, 2, 0.05F));
            }
        }
        // Gear from the scanned buckets, which includes items from other mods.
        GearScanner.Category[] categories = GearScanner.Category.values();
        for (int i = 0; i < 2 + rank.ordinal() / 3; i++) {
            ItemStack gear = dev.livingadventurers.compat.tiers.TiersCompat.apply(GearScanner.pick(categories[random.nextInt(categories.length)], rank, random), rank.ordinal(), random);
            if (gear.isEmpty()) continue;
            int price = (6 + rank.ordinal() * rank.ordinal() * 3 + random.nextInt(6)) * MARKUP;
            offers.add(new MerchantOffer(StonePrice.cost(price), Optional.empty(), gear, 1, 5, 0.05F));
        }
        return offers;
    }

    private AdventurerTrades() {}
}
