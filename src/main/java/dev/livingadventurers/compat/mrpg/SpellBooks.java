package dev.livingadventurers.compat.mrpg;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.core.CombatStyle;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Spell Engine spell books for adventurers, built and read via the registered DataComponentType codecs
 * and the dynamically resolved Spell Engine spell registry.
 */
public final class SpellBooks {
    private static final ResourceLocation BOOK = ResourceLocation.parse("spell_engine:spell_book");
    private static final ResourceLocation CONTAINER = ResourceLocation.parse("spell_engine:spell_container");
    private static final ResourceLocation MODEL = ResourceLocation.parse("spell_engine:item_model");
    private static final String POOL_PREFIX = "spell_book/";
    private static final String[] KNOWN_POOLS = {
            "wizards:spell_book/fire", "wizards:spell_book/frost", "wizards:spell_book/arcane",
            "elemental_wizards_rpg:spell_book/aqua", "elemental_wizards_rpg:spell_book/wind", "elemental_wizards_rpg:spell_book/terra",
            "paladins:spell_book/paladin", "paladins:spell_book/priest",
            "rogues:spell_book/rogue", "rogues:spell_book/warrior",
            "archers:spell_book/archer",
            "berserker_rpg:spell_book/berserker",
            "witcher_rpg:spell_book/witcher"
    };
    private static boolean loggedRegistryDump;

    private SpellBooks() {}

    public static boolean isBook(ItemStack stack) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(BOOK);
    }

    @SuppressWarnings("unchecked")
    private static DataComponentType<Object> type(ResourceLocation id) {
        return (DataComponentType<Object>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(id);
    }

    /** Extracts all spell ids from a spell book, supporting both explicit spell_ids and pool tags. */
    public static List<String> spells(ServerLevel level, ItemStack stack) {
        if (!isBook(stack)) return List.of();
        DataComponentType<Object> containerType = type(CONTAINER);
        Object container = containerType == null ? null : stack.get(containerType);
        if (container == null) return List.of();
        List<String> result = new ArrayList<>();
        String poolStr = "";
        Tag encoded = null;

        var codec = containerType.codec();
        if (codec != null) {
            var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            encoded = codec.encodeStart(ops, container).result().orElse(null);
            if (encoded instanceof CompoundTag tag) {
                if (tag.contains("spell_ids", Tag.TAG_LIST)) {
                    ListTag list = tag.getList("spell_ids", Tag.TAG_STRING);
                    for (int i = 0; i < list.size(); i++) {
                        String id = list.getString(i);
                        if (!id.isEmpty()) result.add(id);
                    }
                }
                if (tag.contains("pool", Tag.TAG_STRING)) {
                    poolStr = tag.getString("pool");
                }
            }
        }
        if (result.isEmpty() && poolStr.isEmpty()) {
            try {
                Object ids = container.getClass().getMethod("spell_ids").invoke(container);
                if (ids instanceof List<?> list) {
                    for (Object o : list) if (o != null && !o.toString().isEmpty()) result.add(o.toString());
                }
            } catch (Throwable ignored) {}
            try {
                Object p = container.getClass().getMethod("pool").invoke(container);
                if (p instanceof String s) poolStr = s;
            } catch (Throwable ignored) {}
        }
        if (result.isEmpty() && !poolStr.isEmpty()) {
            String clean = poolStr.startsWith("#") ? poolStr.substring(1) : poolStr;
            ResourceLocation poolId = ResourceLocation.tryParse(clean);
            Registry<Object> registry = MobSpells.spellRegistry(level);
            if (poolId != null && registry != null) {
                result.addAll(spellsInTag(registry, TagKey.create(registry.key(), poolId)));
            }
        }
        LivingAdventurers.LOGGER.debug("[LA-SPELLS] SpellBooks.spells: encoded={} pool='{}' -> {}", encoded, poolStr, result);
        return result;
    }

    /** Backwards-compatible overload when no ServerLevel is provided. */
    public static List<String> spells(ItemStack stack) {
        if (!isBook(stack)) return List.of();
        DataComponentType<Object> containerType = type(CONTAINER);
        Object container = containerType == null ? null : stack.get(containerType);
        if (container == null) return List.of();
        try {
            Object ids = container.getClass().getMethod("spell_ids").invoke(container);
            return ids instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
        } catch (Throwable t) {
            return List.of();
        }
    }

    private static List<String> spellsInTag(Registry<Object> registry, TagKey<Object> tag) {
        List<Holder<Object>> members = new ArrayList<>();
        registry.getTag(tag).ifPresent(set -> set.forEach(members::add));
        if (members.isEmpty()) return List.of();
        members.sort(Comparator.<Holder<Object>>comparingInt(h -> tierOf(h.value()))
                .thenComparingInt(h -> intField(h.value(), "sub_tier"))
                .thenComparing(h -> h.unwrapKey().map(k -> k.location().toString()).orElse("")));
        List<String> ids = new ArrayList<>(members.size());
        for (Holder<Object> holder : members) {
            holder.unwrapKey().ifPresent(key -> ids.add(key.location().toString()));
        }
        return ids;
    }

    /** Pool/spell keywords strictly bound to each single-school style. */
    private static String[] keywords(CombatStyle style) {
        return switch (style) {
            case FIRE_MAGE -> new String[]{"fire"};
            case FROST_MAGE -> new String[]{"frost", "ice"};
            case ARCANE_MAGE, MAGE -> new String[]{"arcane"};
            case LIGHTNING_MAGE -> new String[]{"lightning", "storm", "thunder"};
            case AIR_MAGE -> new String[]{"wind", "air"};
            case WATER_MAGE -> new String[]{"aqua", "water"};
            case EARTH_MAGE -> new String[]{"terra", "earth"};
            case DARK_MAGE -> new String[]{"wither", "dark", "soul", "blood", "necro"};
            case PRIEST -> new String[]{"priest", "heal", "holy"};
            case PALADIN -> new String[]{"paladin"};
            case WARRIOR -> new String[]{"warrior"};
            case ARCHER -> new String[]{"archer"};
            case ASSASSIN -> new String[]{"rogue", "assassin"};
            case BERSERKER -> new String[]{"berserk"};
            case WITCHER -> new String[]{"witcher", "sign"};
            case BARD -> new String[]{"bard", "song", "music"};
        };
    }

    private static void dumpRegistryOnce(Registry<Object> registry) {
        if (loggedRegistryDump) return;
        loggedRegistryDump = true;
        List<String> allTags = registry.getTagNames().map(t -> t.location().toString()).sorted().toList();
        List<String> sampleSpells = registry.keySet().stream().map(ResourceLocation::toString).sorted().limit(25).toList();
        LivingAdventurers.LOGGER.debug("[LA-SPELLS] Spell registry {}: totalSpells={}, totalTags={}, tags={}, sampleSpells={}",
                registry.key().location(), registry.size(), allTags.size(), allTags, sampleSpells);
    }

    private static List<TagKey<Object>> matchingPools(Registry<Object> registry, String[] words) {
        Set<TagKey<Object>> allBookTags = new LinkedHashSet<>();
        registry.getTagNames().forEach(tag -> {
            if (tag.location().getPath().startsWith(POOL_PREFIX)) {
                if (registry.getTag(tag).map(s -> s.size() > 0).orElse(false)) allBookTags.add(tag);
            }
        });
        for (String known : KNOWN_POOLS) {
            ResourceLocation rl = ResourceLocation.tryParse(known);
            if (rl == null) continue;
            TagKey<Object> key = TagKey.create(registry.key(), rl);
            if (registry.getTag(key).map(s -> s.size() > 0).orElse(false)) allBookTags.add(key);
        }
        List<TagKey<Object>> exact = new ArrayList<>();
        for (TagKey<Object> tag : allBookTags) {
            String suffix = tag.location().getPath().substring(POOL_PREFIX.length());
            for (String word : words) {
                if (suffix.contains(word)) {
                    exact.add(tag);
                    break;
                }
            }
        }
        if (!exact.isEmpty()) return exact;
        List<TagKey<Object>> broad = new ArrayList<>();
        for (TagKey<Object> tag : allBookTags) {
            String full = tag.location().toString();
            for (String word : words) {
                if (full.contains(word)) {
                    broad.add(tag);
                    break;
                }
            }
        }
        return broad;
    }

    /**
     * Creates an authentic Spell Engine spell book strictly matching the adventurer's style/school.
     * Uses the component codecs directly so the output matches /data get of native Spell Engine books.
     */
    public static ItemStack create(ServerLevel level, CombatStyle style, ItemStack weapon, int count, RandomSource random,
                                   List<String> fallback) {
        Registry<Object> registry = MobSpells.spellRegistry(level);
        Item book = BuiltInRegistries.ITEM.get(BOOK);
        DataComponentType<Object> containerType = type(CONTAINER);
        ResourceLocation weaponId = BuiltInRegistries.ITEM.getKey(weapon.getItem());
        String[] words = keywords(style);

        if (registry == null || book == Items.AIR || containerType == null || containerType.codec() == null) {
            LivingAdventurers.LOGGER.warn("[LA-SPELLS] SpellBooks.create aborted: style={}, weapon={}, registry={}, book={}, containerType={}, codec={}",
                    style, weaponId, registry != null, book != Items.AIR, containerType != null,
                    containerType != null && containerType.codec() != null);
            return ItemStack.EMPTY;
        }
        dumpRegistryOnce(registry);

        List<TagKey<Object>> pools = matchingPools(registry, words);
        TagKey<Object> pool = pools.isEmpty() ? null : pools.get(random.nextInt(pools.size()));

        List<String> ids = new ArrayList<>();
        if (pool != null) {
            ids.addAll(spellsInTag(registry, pool));
        }
        if (ids.isEmpty()) {
            pool = null;
            for (String id : fallback) {
                ResourceLocation rl = ResourceLocation.tryParse(id);
                if (ids.size() < count && rl != null && registry.containsKey(rl) && !ids.contains(id)) ids.add(id);
            }
            if (ids.size() < count) {
                for (ResourceLocation rl : registry.keySet()) {
                    if (ids.size() >= count) break;
                    String path = rl.getPath();
                    for (String word : words) {
                        if (path.contains(word) && !ids.contains(rl.toString())) {
                            ids.add(rl.toString());
                            break;
                        }
                    }
                }
            }
        }
        LivingAdventurers.LOGGER.debug("[LA-SPELLS] SpellBooks.create: style={}, weapon={}, keywords={}, matchingPools={}, chosenPool={}, ids={}",
                style, weaponId, Arrays.toString(words),
                pools.stream().map(t -> t.location().toString()).toList(),
                pool == null ? "null" : pool.location().toString(), ids);
        if (ids.isEmpty()) return ItemStack.EMPTY;

        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Object decodedContainer = null;
        if (pool != null) {
            CompoundTag poolTag = new CompoundTag();
            poolTag.putString("pool", pool.location().toString());
            var res = containerType.codec().parse(ops, poolTag);
            res.error().ifPresent(err -> LivingAdventurers.LOGGER.warn("[LA-SPELLS] poolTag codec parse error ({}): {}",
                    poolTag, err.message()));
            decodedContainer = res.result().orElse(null);
        }
        if (decodedContainer == null) {
            CompoundTag explicitTag = new CompoundTag();
            if (pool != null) explicitTag.putString("pool", pool.location().toString());
            ListTag list = new ListTag();
            for (String id : ids) list.add(StringTag.valueOf(id));
            explicitTag.put("spell_ids", list);
            explicitTag.putInt("max_spell_count", ids.size());
            var res = containerType.codec().parse(ops, explicitTag);
            res.error().ifPresent(err -> LivingAdventurers.LOGGER.warn("[LA-SPELLS] explicitTag codec parse error ({}): {}",
                    explicitTag, err.message()));
            decodedContainer = res.result().orElse(null);
        }
        if (decodedContainer == null) {
            LivingAdventurers.LOGGER.warn("[LA-SPELLS] Failed to build Spell Engine spell_container for style {} (pool={})", style, pool);
            return ItemStack.EMPTY;
        }

        ItemStack stack = new ItemStack(book);
        stack.set(containerType, decodedContainer);

        if (pool != null) {
            String ns = pool.location().getNamespace();
            String path = pool.location().getPath();
            DataComponentType<Object> modelType = type(MODEL);
            if (modelType != null) {
                ResourceLocation modelId = ResourceLocation.fromNamespaceAndPath(ns, "item/" + path);
                Object decodedModel = modelType.codec() != null
                        ? modelType.codec().parse(ops, StringTag.valueOf(modelId.toString())).result().orElse(modelId)
                        : modelId;
                stack.set(modelType, decodedModel);
            }
            stack.set(DataComponents.ITEM_NAME, Component.translatable("item." + ns + "." + path));
        }
        return stack;
    }

    private static int tierOf(Object spell) {
        int tier = intField(spell, "tier");
        if (tier > 0) return tier;
        try {
            Field learnField = spell.getClass().getField("learn");
            Object learn = learnField.get(spell);
            if (learn != null) return intField(learn, "tier");
        } catch (Throwable ignored) {}
        return 0;
    }

    private static int intField(Object obj, String name) {
        try {
            Field f = obj.getClass().getField(name);
            return f.getInt(obj);
        } catch (Throwable t) {
            return 0;
        }
    }
}
