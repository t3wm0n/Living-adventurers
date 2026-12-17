package dev.livingadventurers.industry.gear;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class RfItemUtil {
    public static int getEnergy(ItemStack stack) {
        return Math.max(0, stack.getOrDefault(IndustryRegistry.STORED_ENERGY.get(), 0));
    }

    public static void setEnergy(ItemStack stack, int value, int capacity) {
        stack.set(IndustryRegistry.STORED_ENERGY.get(), Math.max(0, Math.min(capacity, value)));
    }

    public static boolean consume(ItemStack stack, int cost) {
        if (cost <= 0) return true;
        int cur = getEnergy(stack);
        if (cur < cost) return false;
        stack.set(IndustryRegistry.STORED_ENERGY.get(), cur - cost);
        return true;
    }

    public static int barWidth(ItemStack stack, int capacity) {
        return (int) Math.round(13.0 * getEnergy(stack) / Math.max(1, capacity));
    }

    public static int barColor(ItemStack stack, int capacity) {
        float frac = (float) getEnergy(stack) / Math.max(1, capacity);
        return frac < 0.15F ? 0xFF4252 : frac < 0.40F ? 0xFFB842 : 0x5CE8FF;
    }

    public static void appendEnergyTooltip(ItemStack stack, int capacity, List<Component> tooltip) {
        int cur = getEnergy(stack);
        int pct = (int) Math.round(100.0 * cur / Math.max(1, capacity));
        tooltip.add(Component.translatable("tooltip.livingadventurers.energy_stored",
                EnergyUtil.formatRf(cur), EnergyUtil.formatRf(capacity))
                .append(Component.literal(" (" + pct + "%)"))
                .withStyle(ChatFormatting.AQUA));
    }

    private RfItemUtil() {}
}
