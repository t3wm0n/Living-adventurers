package dev.livingadventurers.compat.apotheosis;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Reflective calls matching the signatures of Apotheosis 8.9.0 (branch 1.21). No compile-time dependency. */
final class ApotheosisBridge {
    private static final String ROOT = "dev.shadowsoffire.apotheosis.";
    private static final int GEM_ATTEMPTS = 12;

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(ROOT + name);
    }

    static int worldTier(Player player) throws ReflectiveOperationException {
        // static WorldTier WorldTier.getTier(Player)
        Object tier = type("tiers.WorldTier").getMethod("getTier", Player.class).invoke(null, player);
        return ((Enum<?>) tier).ordinal();
    }

    static ItemStack affixAndSocket(ItemStack stack, Player player, RandomSource random, int minSockets)
            throws ReflectiveOperationException {
        Class<?> contextClass = type("tiers.GenContext");
        Class<?> rarityClass = type("loot.LootRarity");

        // static GenContext GenContext.forPlayer(RandomSource, Player)
        Object context = contextClass.getMethod("forPlayer", RandomSource.class, Player.class).invoke(null, random, player);
        // static boolean LootCategory#isNone via LootCategory.forItem(ItemStack): items without a category take no affixes
        Class<?> categoryClass = type("loot.LootCategory");
        Object category = categoryClass.getMethod("forItem", ItemStack.class).invoke(null, stack);
        if ((Boolean) categoryClass.getMethod("isNone").invoke(category)) return stack;
        // static LootRarity LootRarity.random(GenContext), nullable when no rarity data is loaded
        Object rarity = rarityClass.getMethod("random", contextClass).invoke(null, context);
        if (rarity == null) return stack;
        // static ItemStack LootController.createLootItem(ItemStack, LootRarity, GenContext)
        ItemStack result = (ItemStack) type("loot.LootController")
                .getMethod("createLootItem", ItemStack.class, rarityClass, contextClass)
                .invoke(null, stack, rarity, context);
        return socketGems(result, contextClass, context, minSockets);
    }

    private static ItemStack socketGems(ItemStack stack, Class<?> contextClass, Object context, int minSockets)
            throws ReflectiveOperationException {
        Class<?> helper = type("socket.SocketHelper");
        int sockets = (Integer) helper.getMethod("getSockets", ItemStack.class).invoke(null, stack);
        if (sockets < minSockets) {
            helper.getMethod("setSockets", ItemStack.class, int.class).invoke(null, stack, minSockets);
            sockets = minSockets;
        }
        if (sockets == 0) return stack;

        var hasEmpty = helper.getMethod("hasEmptySockets", ItemStack.class);
        var insert = helper.getMethod("socketGemInItem", ItemStack.class, ItemStack.class);
        var randomGem = type("socket.gem.GemRegistry").getMethod("createRandomGemStack", contextClass);

        ItemStack current = stack;
        // Random gems may not fit this item type, so try a bounded number of times.
        for (int i = 0; i < GEM_ATTEMPTS && (Boolean) hasEmpty.invoke(null, current); i++) {
            ItemStack gem = (ItemStack) randomGem.invoke(null, context);
            if (gem.isEmpty()) continue;
            ItemStack socketed = (ItemStack) insert.invoke(null, current, gem);
            if (!socketed.isEmpty()) current = socketed;
        }
        return current;
    }

    private ApotheosisBridge() {}
}
