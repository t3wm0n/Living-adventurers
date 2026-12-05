package dev.livingadventurers.trade;

import dev.livingadventurers.item.Magestone;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;

/** Prices are written in common magestones; large sums are paid in pure (x8) or true (x64) stones. */
public final class StonePrice {
    public static ItemCost cost(int value) {
        value = Math.max(1, value);
        if (value <= 32) return new ItemCost(Magestone.COMMON.item(), value);
        if (value <= 512) return new ItemCost(Magestone.PURE.item(), Math.min(64, (value + 7) / 8));
        return new ItemCost(Magestone.TRUE.item(), Math.min(64, (value + 63) / 64));
    }

    public static ItemStack stack(int value) {
        return Magestone.COMMON.stack(Math.min(64, value));
    }

    private StonePrice() {}
}
