package dev.livingadventurers.compat.tiers;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.function.Supplier;

/**
 * Soft integration with RPG Items Tiers (mod id legendarytiers). Resolved by reflection, so the mod stays optional:
 * gear given to adventurers, sold by the guild or found as a relic gets a rarity and stat modifiers.
 */
public final class TiersCompat {
    private static final String BASE = "com.example.legendarytiers.";
    private static final double[][] WEIGHTS = {
            // common, rare, epic, legendary, mythic, divine by rank E..SSS
            {92, 8, 0, 0, 0, 0}, {80, 18, 2, 0, 0, 0}, {62, 30, 7, 1, 0, 0}, {42, 38, 16, 4, 0, 0},
            {22, 40, 28, 9, 1, 0}, {8, 30, 38, 20, 4, 0}, {0, 15, 38, 33, 12, 2}, {0, 0, 25, 40, 28, 7}};

    private static boolean resolved;
    private static boolean available;
    private static Method isTierable;
    private static Method generate;
    private static Object[] rarities;
    private static DataComponentType<Object> tierComponent;
    private static DataComponentType<Object> experienceComponent;

    public static boolean isLoaded() {
        return ModList.get().isLoaded("legendarytiers");
    }

    @SuppressWarnings("unchecked")
    private static boolean resolve() {
        if (resolved) return available;
        resolved = true;
        if (!isLoaded()) return false;
        try {
            Class<?> rarity = Class.forName(BASE + "Rarity");
            Class<?> helper = Class.forName(BASE + "util.TierHelper");
            Class<?> loader = Class.forName(BASE + "TierModifierLoader");
            Class<?> components = Class.forName(BASE + "ModDataComponents");
            isTierable = helper.getMethod("isTierable", ItemStack.class);
            generate = loader.getMethod("generate", ItemStack.class, rarity, RandomSource.class);
            rarities = rarity.getEnumConstants();
            tierComponent = (DataComponentType<Object>) ((Supplier<?>) components.getField("TIER_DATA").get(null)).get();
            experienceComponent = (DataComponentType<Object>) ((Supplier<?>) components.getField("EXPERIENCE").get(null)).get();
            available = true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            available = false;
        }
        return available;
    }

    /** Gives the stack a rarity suited to the rank (0 = E .. 7 = SSS) if the other mod accepts it; returns the same stack. */
    public static ItemStack apply(ItemStack stack, int rank, RandomSource random) {
        if (stack.isEmpty() || !resolve()) return stack;
        try {
            if (!(Boolean) isTierable.invoke(null, stack) || stack.has(tierComponent)) return stack;
            double[] weights = WEIGHTS[Math.max(0, Math.min(WEIGHTS.length - 1, rank))];
            double roll = random.nextDouble() * 100.0;
            int pick = 0;
            for (int i = 0; i < weights.length && i < rarities.length; i++) {
                roll -= weights[i];
                if (roll < 0) {
                    pick = i;
                    break;
                }
            }
            Object data = generate.invoke(null, stack, rarities[pick], random);
            stack.set(tierComponent, data);
            stack.set(experienceComponent, 0);
        } catch (ReflectiveOperationException | RuntimeException e) {
            available = false;
        }
        return stack;
    }

    private TiersCompat() {}
}
