package dev.livingadventurers.compat.mrpg;

import dev.livingadventurers.core.CombatStyle;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Spell Engine spell books for adventurers, built and read through reflection. */
public final class SpellBooks {
    private static final ResourceKey<net.minecraft.core.Registry<Object>> SPELLS =
            ResourceKey.createRegistryKey(ResourceLocation.parse("spell_engine:spell"));
    private static final ResourceLocation BOOK = ResourceLocation.parse("spell_engine:spell_book");
    private static final ResourceLocation CONTAINER = ResourceLocation.parse("spell_engine:spell_container");
    private static final ResourceLocation MODEL = ResourceLocation.parse("spell_engine:item_model");
    private static final String POOL_PREFIX = "spell_book/";

    private SpellBooks() {}

    public static boolean isBook(ItemStack stack) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(BOOK);
    }

    @SuppressWarnings("unchecked")
    private static DataComponentType<Object> type(ResourceLocation id) {
        return (DataComponentType<Object>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(id);
    }

    /** Spell ids stored in the container of a book; empty for anything else. */
    public static List<String> spells(ItemStack stack) {
        if (!isBook(stack)) return List.of();
        DataComponentType<Object> type = type(CONTAINER);
        Object container = type == null ? null : stack.get(type);
        if (container == null) return List.of();
        try {
            Object ids = container.getClass().getMethod("spell_ids").invoke(container);
            return ids instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
        } catch (Throwable t) {
            return List.of();
        }
    }

    /** Pool id parts (namespace:path) that suit the style. */
    private static String[] keywords(CombatStyle style, String staff) {
        return switch (style) {
            case MAGE -> new String[]{staff.contains("fire") ? "fire" : staff.contains("frost") ? "frost" : "arcane"};
            case PRIEST -> new String[]{"heal", "holy"};
            case PALADIN -> new String[]{"paladin"};
            case WARRIOR -> new String[]{"warrior"};
            case ARCHER -> new String[]{"archer"};
            case ASSASSIN -> new String[]{"rogue", "assassin"};
            case BERSERKER -> new String[]{"berserk"};
            case WITCHER -> new String[]{"witcher"};
            case DARK_MAGE -> new String[]{"wither", "dark", "soul", "blood"};
            case BARD -> new String[]{"bard", "song", "music"};
            case AIR_MAGE -> new String[]{"wind", "air"};
            case WATER_MAGE -> new String[]{"aqua", "water"};
            case EARTH_MAGE -> new String[]{"terra", "earth"};
        };
    }

    /**
     * A book of a pool matching the style with the lowest-tier spells up to {@code count}.
     * Without a matching pool the book holds the fallback spells that exist in the registry; empty if there are none.
     */
    @SuppressWarnings("unchecked")
    public static ItemStack create(ServerLevel level, CombatStyle style, String staff, int count, RandomSource random,
                                   List<String> fallback) {
        var registry = level.registryAccess().registry(SPELLS).orElse(null);
        var book = BuiltInRegistries.ITEM.get(BOOK);
        DataComponentType<Object> containerType = type(CONTAINER);
        if (registry == null || book == null || containerType == null || !MobSpells.available()) return ItemStack.EMPTY;
        List<TagKey<Object>> pools = new ArrayList<>();
        String[] words = keywords(style, staff);
        registry.getTagNames().forEach(tag -> {
            String id = tag.location().toString();
            if (!tag.location().getPath().startsWith(POOL_PREFIX)) return;
            for (String word : words) {
                System.out.println("MASTERWORD = " + word);
                if (id.contains(word)) {
                    pools.add(tag);
                    return;
                }
            }
        });
        TagKey<Object> pool = pools.isEmpty() ? null : pools.get(random.nextInt(pools.size()));
        List<String> ids = new ArrayList<>();
        if (pool != null) {
            List<Holder<Object>> members = new ArrayList<>();
            registry.getTag(pool).ifPresent(set -> set.forEach(members::add));
            members.sort(Comparator.<Holder<Object>>comparingInt(h -> intField(h.value(), "tier"))
                    .thenComparingInt(h -> intField(h.value(), "sub_tier")));
            for (Holder<Object> holder : members) {
                if (ids.size() >= count) break;
                holder.unwrapKey().ifPresent(key -> ids.add(key.location().toString()));
            }
        }
        if (ids.isEmpty()) {
            pool = null;
            for (String id : fallback) {
                ResourceLocation rl = ResourceLocation.tryParse(id);
                if (ids.size() < count && rl != null && registry.containsKey(rl)) ids.add(id);
            }
        }
        if (ids.isEmpty()) return ItemStack.EMPTY;
        try {
            Class<?> content = Class.forName("net.spell_engine.api.spell.container.SpellContainer$ContentType");
            Class<?> cls = Class.forName("net.spell_engine.api.spell.container.SpellContainer");
            Constructor<?> ctor = cls.getConstructor(content, String.class, String.class, String.class, int.class, List.class, int.class);
            Object none = content.getField("NONE").get(null);
            ItemStack stack = new ItemStack(book);
            stack.set(containerType, ctor.newInstance(none, "", pool == null ? "" : pool.location().toString(), "", ids.size(), ids, 0));
            if (pool != null) {
                DataComponentType<Object> model = type(MODEL);
                if (model != null) {
                    stack.set(model, ResourceLocation.fromNamespaceAndPath(pool.location().getNamespace(), "item/" + pool.location().getPath()));
                }
                String key = "item." + pool.location().getNamespace() + "." + pool.location().getPath();
                if (net.minecraft.locale.Language.getInstance().has(key)) {
                    stack.set(DataComponents.ITEM_NAME, Component.translatable(key));
                }
            }
            return stack;
        } catch (Throwable t) {
            return ItemStack.EMPTY;
        }
    }

    private static int intField(Object spell, String name) {
        try {
            Field f = spell.getClass().getField(name);
            return f.getInt(spell);
        } catch (Throwable t) {
            return 0;
        }
    }
}
