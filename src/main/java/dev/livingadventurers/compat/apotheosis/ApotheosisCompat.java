package dev.livingadventurers.compat.apotheosis;

import dev.livingadventurers.LivingAdventurers;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * Entry point for the soft Apotheosis integration. This class references no Apotheosis types;
 * {@link ApotheosisBridge} does so reflectively and is only reached when the mod is installed.
 */
public final class ApotheosisCompat {
    private static boolean lootBroken;
    private static boolean tierBroken;

    public static boolean isLoaded() {
        return ModList.get().isLoaded("apotheosis");
    }

    /** Index of the player's Apotheosis world tier (0 = Haven), or 0. */
    public static int worldTier(Player player) {
        if (!isLoaded() || tierBroken || player == null) return 0;
        try {
            return ApotheosisBridge.worldTier(player);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            tierBroken = true;
            LivingAdventurers.LOGGER.warn("Apotheosis world tier unavailable", e);
            return 0;
        }
    }

    /** Returns an affixed (and gemmed) copy of the stack, or the original if that is not possible. */
    public static ItemStack applyAffixes(ItemStack stack, Player context, RandomSource random, int minSockets) {
        if (!isLoaded() || lootBroken || context == null || stack.isEmpty()) return stack;
        try {
            return ApotheosisBridge.affixAndSocket(stack.copy(), context, random, minSockets);
        } catch (NoSuchMethodException | ClassNotFoundException | LinkageError e) {
            lootBroken = true;
            LivingAdventurers.LOGGER.warn("Apotheosis affix integration disabled (unsupported version)", e);
            return stack;
        } catch (ReflectiveOperationException | RuntimeException e) {
            LivingAdventurers.LOGGER.debug("Could not affix {}", stack, e);
            return stack;
        }
    }

    private ApotheosisCompat() {}
}
