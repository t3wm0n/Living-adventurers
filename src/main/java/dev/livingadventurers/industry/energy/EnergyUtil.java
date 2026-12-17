package dev.livingadventurers.industry.energy;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class EnergyUtil {
    /** Evenly pushes RF out of all allowed sides to neighboring IEnergyStorage receivers. */
    public static int pushEnergy(Level level, BlockPos pos, ModEnergyStorage source, int maxBudget, Predicate<Direction> allowedSides) {
        int available = Math.min(source.getEnergyStored(), maxBudget);
        if (available <= 0) return 0;

        List<IEnergyStorage> targets = new ArrayList<>(6);
        for (Direction dir : Direction.values()) {
            if (!allowedSides.test(dir)) continue;
            BlockPos neighbor = pos.relative(dir);
            IEnergyStorage cap = level.getCapability(Capabilities.EnergyStorage.BLOCK, neighbor, dir.getOpposite());
            if (cap != null && cap.canReceive() && cap.receiveEnergy(1, true) > 0) {
                targets.add(cap);
            }
        }
        if (targets.isEmpty()) return 0;

        int pushedTotal = 0;
        int remaining = available;
        int perTarget = Math.max(1, remaining / targets.size());
        for (IEnergyStorage target : targets) {
            if (remaining <= 0) break;
            int offer = Math.min(remaining, perTarget);
            int accepted = target.receiveEnergy(offer, false);
            if (accepted > 0) {
                source.consumeEnergyInternal(accepted);
                remaining -= accepted;
                pushedTotal += accepted;
            }
        }
        if (remaining > 0) {
            for (IEnergyStorage target : targets) {
                if (remaining <= 0) break;
                int accepted = target.receiveEnergy(remaining, false);
                if (accepted > 0) {
                    source.consumeEnergyInternal(accepted);
                    remaining -= accepted;
                    pushedTotal += accepted;
                }
            }
        }
        return pushedTotal;
    }

    public static void saveEnergy(ItemStack stack, int energy) {
        if (energy > 0) {
            stack.set(IndustryRegistry.STORED_ENERGY.get(), energy);
        }
    }

    public static int readEnergy(ItemStack stack) {
        return Math.max(0, stack.getOrDefault(IndustryRegistry.STORED_ENERGY.get(), 0));
    }

    public static void saveSides(ItemStack stack, int packedSides) {
        stack.set(IndustryRegistry.SAVED_SIDES.get(), packedSides);
    }

    public static boolean hasSavedSides(ItemStack stack) {
        return stack.has(IndustryRegistry.SAVED_SIDES.get());
    }

    public static int readSides(ItemStack stack) {
        return stack.getOrDefault(IndustryRegistry.SAVED_SIDES.get(), 0);
    }

    public static String formatRf(int rf) {
        return formatRf((long) rf);
    }

    public static String formatRf(long rf) {
        if (rf >= 1_000_000_000L) return String.format("%.2f GRF", rf / 1_000_000_000.0);
        if (rf >= 1_000_000L) return String.format("%.2f MRF", rf / 1_000_000.0);
        if (rf >= 10_000L) return String.format("%.1f kRF", rf / 1_000.0);
        return rf + " RF";
    }

    public static int lo16(int val) { return val & 0xFFFF; }
    public static int hi16(int val) { return (val >>> 16) & 0xFFFF; }
    public static int combine32(int lo, int hi) { return ((hi & 0xFFFF) << 16) | (lo & 0xFFFF); }

    private EnergyUtil() {}
}
