package dev.livingadventurers.gear;

import dev.livingadventurers.Config;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.core.AdventurerRank;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Sorts every registered weapon and armor piece, from any mod, into per-rank buckets by power score.
 * Caster gear is recognised by its attributes (Spell Power / RPG Series and similar magic mods).
 */
public final class GearScanner {
    public enum Category {
        MELEE, RANGED, SHIELD, HEAD, CHEST, LEGS, FEET,
        CASTER_WEAPON, CASTER_HEAD, CASTER_CHEST, CASTER_LEGS, CASTER_FEET
    }

    private record Scored(Item item, double score, Set<String> schools) {}

    /** Picks a themed set: items of a mod (namespace part) whose id has a word, or that grant one of the schools. */
    public record Rule(List<String> mods, List<String> words, Set<String> schools) {
        public static Rule of(String[] mods, String[] words, String... schools) {
            return new Rule(List.of(mods), List.of(words), Set.of(schools));
        }

        boolean matches(ResourceLocation key, Set<String> itemSchools) {
            String ns = key.getNamespace();
            String path = key.getPath();
            boolean named = !(mods.isEmpty() && words.isEmpty())
                    && (mods.isEmpty() || mods.stream().anyMatch(ns::contains))
                    && (words.isEmpty() || words.stream().anyMatch(path::contains));
            return named || !schools.isEmpty() && !Collections.disjoint(schools, itemSchools);
        }
    }

    private static final Set<String> NON_SCHOOLS = Set.of("haste", "critical_chance", "critical_damage");

    /** Rings, necklaces and other trinkets are loot, never weapons or armor. */
    private static boolean isTrinket(ResourceLocation key) {
        String path = key.getPath();
        return key.getNamespace().contains("jewelry") || path.matches(".*(^|_)(ring|necklace|amulet|pendant|talisman)(s)?(_.*|$)");
    }

    private static final Map<Category, List<List<Scored>>> BUCKETS = new EnumMap<>(Category.class);
    private static final Set<String> SPELL_POWER_SCHOOLS =
            Set.of("generic", "arcane", "fire", "frost", "healing", "lightning", "soul");

    private static final TagKey<Item> MELEE_TAG = tag("c", "tools/melee_weapon");
    private static final TagKey<Item> RANGED_TAG = tag("c", "tools/ranged_weapon");
    private static final TagKey<Item> SHIELD_TAG = tag("c", "tools/shield");
    private static final TagKey<Item> ARMOR_TAG = tag("c", "armors");
    private static final TagKey<Item> BLACKLIST = tag(LivingAdventurers.MOD_ID, "gear_blacklist");

    private static final EquipmentSlot[] ARMOR_SLOTS =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static TagKey<Item> tag(String namespace, String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    public static void scan() {
        Map<Category, List<Scored>> found = new EnumMap<>(Category.class);
        for (Category category : Category.values()) found.put(category, new ArrayList<>());
        List<? extends String> excludedMods = Config.EXCLUDED_GEAR_MODS.get();

        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) continue;
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
            if (excludedMods.contains(key.getNamespace()) || isTrinket(key)) continue;
            try {
                ItemStack stack = item.getDefaultInstance();
                if (stack.isEmpty() || stack.is(BLACKLIST)) continue;
                Set<String> schools = schoolsOf(stack);
                Category category = categorize(stack, key, schools);
                if (category == null) continue;
                // Creative-only "instakill" items would otherwise end up on the highest ranks.
                if (sum(stack, Attributes.ATTACK_DAMAGE) > Config.MAX_GEAR_DAMAGE.get()) continue;
                found.get(category).add(new Scored(item, powerScore(stack, category), schools));
            } catch (RuntimeException e) {
                LivingAdventurers.LOGGER.warn("Skipping item {} during gear scan: {}", key, e.toString());
            }
        }

        BUCKETS.clear();
        int ranks = AdventurerRank.values().length;
        found.forEach((category, list) -> {
            list.sort(Comparator.comparingDouble(Scored::score)
                    .thenComparing(s -> BuiltInRegistries.ITEM.getKey(s.item()).toString()));
            List<List<Scored>> buckets = new ArrayList<>();
            for (int i = 0; i < ranks; i++) buckets.add(new ArrayList<>());
            for (int i = 0; i < list.size(); i++) {
                // Quantiles, so one overpowered modded item cannot flatten the whole scale.
                int bucket = list.size() == 1 ? 0 : (int) Math.round(i * (ranks - 1) / (double) (list.size() - 1));
                buckets.get(bucket).add(list.get(i));
            }
            BUCKETS.put(category, buckets);
            LivingAdventurers.LOGGER.info("Gear scan: {} {} items from mods {}", list.size(), category,
                    list.stream().map(s -> BuiltInRegistries.ITEM.getKey(s.item()).getNamespace()).distinct().toList());
        });
    }

    /** Magic schools granted by the stack, e.g. "fire". Empty for non-magic gear. */
    public static Set<String> schoolsOf(ItemStack stack) {
        Set<String> schools = new LinkedHashSet<>();
        for (ItemAttributeModifiers.Entry entry : stack.getAttributeModifiers().modifiers()) {
            if (entry.modifier().amount() <= 0) continue;
            entry.attribute().unwrapKey().ifPresent(key -> {
                ResourceLocation id = key.location();
                String path = id.getPath();
                if (id.getNamespace().equals("spell_power")) {
                    if (SPELL_POWER_SCHOOLS.contains(path) || !NON_SCHOOLS.contains(path)) schools.add(path);
                } else if (path.endsWith("spell_power") || path.endsWith("max_mana")) {
                    // Other magic mods, e.g. "<school>_spell_power".
                    String school = path.replace("_spell_power", "").replace("spell_power", "").replace("max_mana", "");
                    schools.add(school.isEmpty() ? "generic" : school);
                }
            });
        }
        return schools;
    }

    @Nullable
    private static EquipmentSlot armorSlot(ItemStack stack) {
        if (stack.getItem() instanceof ArmorItem armor) return armor.getEquipmentSlot();
        boolean tagged = stack.is(ARMOR_TAG);
        Equipable equipable = Equipable.get(stack);
        if (equipable != null && (tagged || sum(stack, Attributes.ARMOR) > 0)) return equipable.getEquipmentSlot();
        if (!tagged) return null;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            for (ItemAttributeModifiers.Entry entry : stack.getAttributeModifiers().modifiers()) {
                if (entry.attribute().equals(Attributes.ARMOR) && entry.slot().test(slot)
                        && !entry.slot().test(EquipmentSlot.MAINHAND)) return slot;
            }
        }
        return null;
    }

    @Nullable
    private static Category categorize(ItemStack stack, ResourceLocation key, Set<String> schools) {
        Item item = stack.getItem();
        if (item instanceof ShieldItem || stack.is(SHIELD_TAG)) return Category.SHIELD;

        EquipmentSlot slot = armorSlot(stack);
        if (slot != null) {
            // Plate armor with only healing power (paladins) stays regular armor; robes go to casters.
            boolean caster = !schools.isEmpty()
                    && (!schools.equals(Set.of("healing")) || key.getPath().contains("robe"));
            return switch (slot) {
                case HEAD -> caster ? Category.CASTER_HEAD : Category.HEAD;
                case CHEST -> caster ? Category.CASTER_CHEST : Category.CHEST;
                case LEGS -> caster ? Category.CASTER_LEGS : Category.LEGS;
                case FEET -> caster ? Category.CASTER_FEET : Category.FEET;
                default -> null;
            };
        }

        if (item instanceof ProjectileWeaponItem || stack.is(RANGED_TAG)) return Category.RANGED;

        boolean bladed = item instanceof SwordItem || item instanceof AxeItem;
        boolean namedStaff = key.getPath().contains("staff") || key.getPath().contains("wand");
        // Spell blades are still swords; staves and wands are caster weapons.
        if (!bladed && stack.getMaxStackSize() == 1 && (!schools.isEmpty() || (namedStaff && stack.isDamageableItem()))) {
            return Category.CASTER_WEAPON;
        }

        if (bladed || item instanceof TridentItem || item instanceof MaceItem || stack.is(MELEE_TAG)) return Category.MELEE;
        // Custom weapon classes from other mods: unstackable, hits harder than a fist, not a mining tool.
        if (!(item instanceof DiggerItem) && stack.getMaxStackSize() == 1 && sum(stack, Attributes.ATTACK_DAMAGE) >= 2) {
            return Category.MELEE;
        }
        return null;
    }

    private static double sum(ItemStack stack, Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        double total = 0;
        for (ItemAttributeModifiers.Entry entry : stack.getAttributeModifiers().modifiers()) {
            if (entry.attribute().equals(attribute)) total += entry.modifier().amount();
        }
        return total;
    }

    private static double powerScore(ItemStack stack, Category category) {
        double damage = sum(stack, Attributes.ATTACK_DAMAGE);
        double armor = sum(stack, Attributes.ARMOR);
        double toughness = sum(stack, Attributes.ARMOR_TOUGHNESS);
        double durability = Math.log10(1 + stack.getMaxDamage());
        double magic = 0;
        for (ItemAttributeModifiers.Entry entry : stack.getAttributeModifiers().modifiers()) {
            String namespace = entry.attribute().unwrapKey().map(k -> k.location().getNamespace()).orElse("minecraft");
            if (!namespace.equals("minecraft") && !namespace.equals("neoforge")) {
                // Percent bonuses are small numbers, flat ones large.
                double amount = entry.modifier().amount();
                magic += Math.abs(amount) < 1 ? amount * 20 : amount;
            }
        }
        return switch (category) {
            // Player base attack: 1 damage at 4.0 speed.
            case MELEE -> (1 + damage) * Math.sqrt(Math.max(0.5, 4 + sum(stack, Attributes.ATTACK_SPEED))) + durability * 0.5;
            case RANGED, SHIELD -> durability * 3 + damage;
            case CASTER_WEAPON, CASTER_HEAD, CASTER_CHEST, CASTER_LEGS, CASTER_FEET ->
                    magic + armor * 0.5 + toughness + durability;
            default -> armor + toughness * 1.5 + sum(stack, Attributes.KNOCKBACK_RESISTANCE) * 10
                    + sum(stack, Attributes.MAX_HEALTH) * 0.5 + durability * 0.25;
        };
    }

    /** Candidates from this rank and the one below, widening to the nearest non-empty bucket. */
    private static List<Scored> window(Category category, AdventurerRank rank) {
        List<List<Scored>> buckets = BUCKETS.get(category);
        if (buckets == null) return List.of();
        List<Scored> result = new ArrayList<>(buckets.get(rank.ordinal()));
        if (rank.ordinal() > 0) result.addAll(buckets.get(rank.ordinal() - 1));
        for (int offset = 1; result.isEmpty() && offset < buckets.size(); offset++) {
            if (rank.ordinal() - offset >= 0) result.addAll(buckets.get(rank.ordinal() - offset));
            if (result.isEmpty() && rank.ordinal() + offset < buckets.size()) result.addAll(buckets.get(rank.ordinal() + offset));
        }
        return result;
    }

    /** Picks a mod first and then an item, so large mods do not crowd out small ones. */
    private static ItemStack choose(List<Scored> candidates, RandomSource random) {
        if (candidates.isEmpty()) return ItemStack.EMPTY;
        Map<String, List<Scored>> byMod = new LinkedHashMap<>();
        for (Scored s : candidates) {
            byMod.computeIfAbsent(BuiltInRegistries.ITEM.getKey(s.item()).getNamespace(), k -> new ArrayList<>()).add(s);
        }
        List<List<Scored>> groups = new ArrayList<>(byMod.values());
        List<Scored> group = groups.get(random.nextInt(groups.size()));
        return group.get(random.nextInt(group.size())).item().getDefaultInstance().copy();
    }

    public static ItemStack pick(Category category, AdventurerRank rank, RandomSource random) {
        return choose(window(category, rank), random);
    }

    /** Like {@link #pick}, preferring items that share a magic school. */
    public static ItemStack pickForSchools(Category category, AdventurerRank rank, RandomSource random, Set<String> schools) {
        List<Scored> candidates = window(category, rank);
        List<Scored> matching = candidates.stream()
                .filter(s -> !Collections.disjoint(s.schools(), schools)).toList();
        List<Scored> pure = matching.stream().filter(s -> s.schools().size() <= 1).toList();
        return choose(!pure.isEmpty() ? pure : !matching.isEmpty() ? matching : candidates, random);
    }

    /** Items whose id contains one of the words (e.g. "dagger"); empty if the window has none. */
    public static ItemStack pickNamed(Category category, AdventurerRank rank, RandomSource random, String... words) {
        List<Scored> matching = window(category, rank).stream().filter(s -> {
            String path = BuiltInRegistries.ITEM.getKey(s.item()).getPath();
            for (String word : words) if (path.contains(word)) return true;
            return false;
        }).toList();
        return matching.isEmpty() ? ItemStack.EMPTY : choose(matching, random);
    }

    /** Best match of the rule in any of the categories, from the rank's bucket outwards. */
    public static ItemStack pickRule(List<Category> categories, AdventurerRank rank, RandomSource random, Rule rule) {
        for (int offset = 0; offset < AdventurerRank.values().length; offset++) {
            List<Scored> found = new ArrayList<>();
            for (Category category : categories) {
                List<List<Scored>> buckets = BUCKETS.get(category);
                if (buckets == null) continue;
                for (int index : new int[]{rank.ordinal() - offset, rank.ordinal() + offset}) {
                    if (index < 0 || index >= buckets.size() || offset > 0 && index == rank.ordinal()) continue;
                    for (Scored s : buckets.get(index)) {
                        if (rule.matches(BuiltInRegistries.ITEM.getKey(s.item()), s.schools())) found.add(s);
                    }
                }
            }
            if (!found.isEmpty()) {
                List<Scored> pure = found.stream().filter(s -> s.schools().size() <= 1).toList();
                return choose(pure.isEmpty() ? found : pure, random);
            }
        }
        return ItemStack.EMPTY;
    }

    /** A piece of the same set (same mod and armor material) as the anchor, or empty. */
    public static ItemStack matchingPiece(Category category, ItemStack anchor, AdventurerRank rank) {
        List<List<Scored>> buckets = BUCKETS.get(category);
        if (buckets == null || !(anchor.getItem() instanceof ArmorItem anchorArmor)) return ItemStack.EMPTY;
        Holder<ArmorMaterial> material = anchorArmor.getMaterial();
        String namespace = BuiltInRegistries.ITEM.getKey(anchorArmor).getNamespace();
        for (int offset = 0; offset < buckets.size(); offset++) {
            for (int index : new int[]{rank.ordinal() - offset, rank.ordinal() + offset}) {
                if (index < 0 || index >= buckets.size()) continue;
                for (Scored s : buckets.get(index)) {
                    if (s.item() instanceof ArmorItem armor && armor.getMaterial().equals(material)
                            && BuiltInRegistries.ITEM.getKey(armor).getNamespace().equals(namespace)) {
                        return armor.getDefaultInstance().copy();
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    public static String summary(AdventurerRank rank) {
        StringBuilder out = new StringBuilder(rank.name()).append(':');
        BUCKETS.forEach((category, buckets) ->
                out.append(' ').append(category).append('=').append(buckets.get(rank.ordinal()).size()));
        return out.toString();
    }

    private GearScanner() {}
}
