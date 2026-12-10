package dev.livingadventurers.dungeon;

import dev.livingadventurers.Config;
import dev.livingadventurers.compat.apotheosis.ApotheosisCompat;
import dev.livingadventurers.compat.spellengine.SpellEngineCompat;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.gear.GearScanner;
import dev.livingadventurers.gear.GearScanner.Category;
import dev.livingadventurers.item.Magestone;
import dev.livingadventurers.relic.RelicPool;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Fills dungeon chests by tier (0 = B .. 4 = SSS): stones, food and gear that gets better and more enchanted with depth. */
final class DungeonLoot {
    private static final AdventurerRank[] GEAR_RANK = {AdventurerRank.C, AdventurerRank.B, AdventurerRank.A, AdventurerRank.S, AdventurerRank.SS};
    private static final Category[] PLAIN = {Category.MELEE, Category.MELEE, Category.RANGED, Category.SHIELD,
            Category.HEAD, Category.CHEST, Category.LEGS, Category.FEET};
    private static final Category[] CASTER = {Category.CASTER_WEAPON, Category.CASTER_HEAD, Category.CASTER_CHEST,
            Category.CASTER_LEGS, Category.CASTER_FEET};
    private static final Item[][] FOOD = {
            {Items.BREAD, Items.COOKED_BEEF, Items.BAKED_POTATO, Items.APPLE, Items.COOKED_CHICKEN},
            {Items.COOKED_PORKCHOP, Items.COOKED_MUTTON, Items.COOKED_SALMON, Items.PUMPKIN_PIE, Items.BREAD},
            {Items.GOLDEN_CARROT, Items.COOKED_BEEF, Items.PUMPKIN_PIE, Items.COOKED_SALMON},
            {Items.GOLDEN_CARROT, Items.GOLDEN_APPLE, Items.COOKED_BEEF},
            {Items.GOLDEN_CARROT, Items.GOLDEN_APPLE, Items.GOLDEN_APPLE}};

    static void fill(ServerLevel level, BlockPos pos, int tier, RandomSource random, @Nullable Player player) {
        if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) return;
        List<ItemStack> loot = new ArrayList<>();
        stones(loot, tier, random);
        food(loot, tier, random);
        gear(loot, level, tier, random, player);
        if (tier >= 2 && random.nextFloat() < 0.10F + 0.12F * (tier - 2)) loot.add(new ItemStack(Items.TOTEM_OF_UNDYING));
        if (tier >= 1 && random.nextFloat() < 0.08F * tier) {
            ItemStack relic = RelicPool.roll(DungeonRank.rank(tier), random);
            if (!relic.isEmpty()) loot.add(relic);
        }
        if (tier == 4 && random.nextFloat() < 0.04F) loot.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        if (tier >= 3 && random.nextDouble() < Config.CURSED_CHANCE.get()) loot.add(dev.livingadventurers.item.curse.CurseLoot.random(random));
        if (tier >= 2 && random.nextFloat() < 0.30F + 0.10F * (tier - 2)) extra(loot, random);
        put(chest, loot, random);
    }

    private static void stones(List<ItemStack> loot, int tier, RandomSource random) {
        switch (tier) {
            case 0 -> loot.add(Magestone.COMMON.stack(4 + random.nextInt(7)));
            case 1 -> {
                loot.add(Magestone.COMMON.stack(6 + random.nextInt(7)));
                if (random.nextBoolean()) loot.add(Magestone.PURE.stack(1 + random.nextInt(3)));
            }
            case 2 -> {
                loot.add(Magestone.COMMON.stack(4 + random.nextInt(5)));
                loot.add(Magestone.PURE.stack(3 + random.nextInt(6)));
                if (random.nextFloat() < 0.4F) loot.add(Magestone.TRUE.stack(1 + random.nextInt(2)));
            }
            case 3 -> {
                loot.add(Magestone.PURE.stack(4 + random.nextInt(7)));
                loot.add(Magestone.TRUE.stack(1 + random.nextInt(4)));
            }
            default -> {
                loot.add(Magestone.PURE.stack(4 + random.nextInt(5)));
                loot.add(Magestone.TRUE.stack(3 + random.nextInt(5)));
            }
        }
    }

    private static void food(List<ItemStack> loot, int tier, RandomSource random) {
        Item[] pool = FOOD[tier];
        for (int i = 0; i < 1 + random.nextInt(2); i++) {
            Item item = pool[random.nextInt(pool.length)];
            loot.add(new ItemStack(item, item == Items.GOLDEN_APPLE ? 1 + random.nextInt(2) : 2 + random.nextInt(5)));
        }
    }

    private static void gear(List<ItemStack> loot, ServerLevel level, int tier, RandomSource random, @Nullable Player player) {
        int count = switch (tier) {
            case 0, 1 -> 1 + random.nextInt(2);
            case 2 -> 2;
            case 3 -> 2 + random.nextInt(2);
            default -> 3;
        };
        boolean casters = SpellEngineCompat.hasMagicMods();
        for (int i = 0; i < count; i++) {
            AdventurerRank rank = tier == 4 && random.nextFloat() < 0.25F ? AdventurerRank.SSS : GEAR_RANK[tier];
            Category category = casters && random.nextFloat() < 0.3F
                    ? CASTER[random.nextInt(CASTER.length)] : PLAIN[random.nextInt(PLAIN.length)];
            ItemStack stack = GearScanner.pick(category, rank, random);
            if (stack.isEmpty()) continue;
            if (tier >= 2 && stack.isEnchantable()) {
                stack = EnchantmentHelper.enchantItem(random, stack, 14 + 8 * (tier - 2) + random.nextInt(8),
                        level.registryAccess(), Optional.empty());
            }
            if (tier >= 2) stack = ApotheosisCompat.applyAffixes(stack, player, random, tier >= 3 ? 1 : 0);
            loot.add(stack);
        }
    }

    private static void extra(List<ItemStack> loot, RandomSource random) {
        List<Item> pool = new ArrayList<>();
        for (Object id : Config.DUNGEON_LOOT_ITEMS.get()) {
            ResourceLocation key = ResourceLocation.tryParse(String.valueOf(id));
            if (key != null) BuiltInRegistries.ITEM.getOptional(key).ifPresent(pool::add);
        }
        if (pool.isEmpty()) return;
        Item item = pool.get(random.nextInt(pool.size()));
        loot.add(new ItemStack(item, Math.min(item.getDefaultMaxStackSize(), 1 + random.nextInt(3))));
    }

    static void put(ChestBlockEntity chest, List<ItemStack> items, RandomSource random) {
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < chest.getContainerSize(); i++) if (chest.getItem(i).isEmpty()) free.add(i);
        for (ItemStack stack : items) {
            if (free.isEmpty()) return;
            chest.setItem(free.remove(random.nextInt(free.size())), stack);
        }
    }

    private DungeonLoot() {}
}
