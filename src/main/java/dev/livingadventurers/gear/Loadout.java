package dev.livingadventurers.gear;

import dev.livingadventurers.compat.spellengine.SpellEngineCompat;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.core.CombatStyle;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Decides what an adventurer wears. Enchanting and affixes happen afterwards. */
public final class Loadout {
    private static final EquipmentSlot[] SLOTS =
            {EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final int[] ROBE_COLORS = {0x4B2E83, 0x1F3A93, 0x8B1E1E, 0x1E6F5C, 0x2B2B3A};

    public static Map<EquipmentSlot, ItemStack> create(CombatStyle style, AdventurerRank rank, RandomSource random) {
        Map<EquipmentSlot, ItemStack> result = new EnumMap<>(EquipmentSlot.class);
        boolean magic = SpellEngineCompat.hasMagicMods();
        ItemStack weapon = switch (style) {
            case WARRIOR, PALADIN -> GearScanner.pick(GearScanner.Category.MELEE, rank, random);
            case ARCHER -> first(GearScanner.pickRule(List.of(GearScanner.Category.RANGED), rank, random, MOD_ARCHERS),
                    GearScanner.pick(GearScanner.Category.RANGED, rank, random));
            case BERSERKER -> first(GearScanner.pickRule(List.of(GearScanner.Category.MELEE), rank, random, MOD_BERSERKER),
                    first(GearScanner.pickNamed(GearScanner.Category.MELEE, rank, random, "axe"),
                            GearScanner.pick(GearScanner.Category.MELEE, rank, random)));
            case WITCHER -> first(GearScanner.pickRule(List.of(GearScanner.Category.MELEE), rank, random, MOD_WITCHER),
                    GearScanner.pick(GearScanner.Category.MELEE, rank, random));
            case FIRE_MAGE, FROST_MAGE, ARCANE_MAGE, MAGE, LIGHTNING_MAGE,
                    AIR_MAGE, WATER_MAGE, EARTH_MAGE, DARK_MAGE -> {
                GearScanner.Rule r = rule(style, null);
                ItemStack picked = r == null ? ItemStack.EMPTY
                        : GearScanner.pickRule(List.of(GearScanner.Category.CASTER_WEAPON), rank, random, r);
                if (picked.isEmpty() && magic) {
                    picked = GearScanner.pickForSchools(GearScanner.Category.CASTER_WEAPON, rank, random, schools(style));
                }
                yield picked;
            }
            case ASSASSIN -> {
                ItemStack blade = GearScanner.pickNamed(GearScanner.Category.MELEE, rank, random, "dagger", "knife", "sickle", "claw");
                yield blade.isEmpty() ? GearScanner.pick(GearScanner.Category.MELEE, rank, random) : blade;
            }
            default -> magic ? GearScanner.pickForSchools(GearScanner.Category.CASTER_WEAPON, rank, random, schools(style))
                    : ItemStack.EMPTY;
        };
        if (weapon.isEmpty()) {
            weapon = new ItemStack(switch (style) {
                case WARRIOR, ASSASSIN, WITCHER -> Items.IRON_SWORD;
                case BERSERKER -> Items.IRON_AXE;
                case PALADIN -> rank.atLeast(AdventurerRank.A) ? Items.MACE : Items.IRON_SWORD;
                case ARCHER -> Items.BOW;
                case BARD -> Items.GOAT_HORN;
                case PRIEST -> Items.STICK;
                default -> rank.atLeast(AdventurerRank.A) ? Items.BLAZE_ROD : Items.STICK;
            });
        }
        result.put(EquipmentSlot.MAINHAND, weapon);

        if (style == CombatStyle.ASSASSIN) {
            ItemStack second = GearScanner.pickNamed(GearScanner.Category.MELEE, rank, random, "dagger", "knife", "sickle", "claw");
            result.put(EquipmentSlot.OFFHAND, second.isEmpty() ? weapon.copy() : second);
        } else if (style == CombatStyle.WITCHER) {
            ItemStack second = GearScanner.pickRule(List.of(GearScanner.Category.MELEE), rank, random, MOD_WITCHER);
            result.put(EquipmentSlot.OFFHAND, second.isEmpty() ? weapon.copy() : second);
        } else if (style == CombatStyle.BERSERKER && random.nextBoolean()) {
            result.put(EquipmentSlot.OFFHAND, weapon.copy());
        } else if (style == CombatStyle.PALADIN || (style == CombatStyle.WARRIOR && random.nextFloat() < 0.5F + rank.ordinal() * 0.1F)) {
            result.put(EquipmentSlot.OFFHAND, GearScanner.pick(GearScanner.Category.SHIELD, rank, random));
        }
        GearScanner.Rule rule = rule(style, weapon);
        Map<EquipmentSlot, ItemStack> armor = new EnumMap<>(EquipmentSlot.class);
        if (rule != null) {
            if (rank.atLeast(AdventurerRank.A)) themedSet(armor, style, rank, random, rule);
            else mixedSet(armor, style, rank, random, rule);
        }
        if (armor.size() < SLOTS.length) {
            Map<EquipmentSlot, ItemStack> old = new EnumMap<>(EquipmentSlot.class);
            if (style.caster()) {
                addRobes(old, rank, random, schools(style), robeDye(style));
            } else if (style == CombatStyle.PALADIN) {
                addHeavyArmor(old, rank, random);
            } else if (style == CombatStyle.ASSASSIN) {
                addLightArmor(old, rank, random);
            } else {
                addArmor(old, rank, random);
            }
            old.forEach(armor::putIfAbsent);
        }
        result.putAll(armor);
        return result;
    }

    private static final GearScanner.Rule MOD_ARCHERS = GearScanner.Rule.of(new String[] {"archers"}, new String[] {});
    private static final GearScanner.Rule MOD_BERSERKER = GearScanner.Rule.of(new String[] {"berserker"}, new String[] {});
    private static final GearScanner.Rule MOD_WITCHER = GearScanner.Rule.of(new String[] {"witcher"}, new String[] {});

    private static ItemStack first(ItemStack a, ItemStack b) {
        return a.isEmpty() ? b : a;
    }

    private static int robeDye(CombatStyle style) {
        return switch (style) {
            case FIRE_MAGE -> 0x8B1E1E;
            case FROST_MAGE -> 0x2A6F97;
            case ARCANE_MAGE, MAGE -> 0x4B2E83;
            case LIGHTNING_MAGE -> 0x363A7A;
            case WATER_MAGE -> 0x1B6B82;
            case AIR_MAGE -> 0x7BA7C2;
            case EARTH_MAGE -> 0x5C4930;
            case DARK_MAGE -> 0x1B1326;
            case PRIEST -> 0xEDE6D0;
            default -> -1;
        };
    }

    /** The armor and weapon family a style wears; null if it has no dedicated set. */
    private static GearScanner.Rule rule(CombatStyle style, ItemStack weapon) {
        return switch (style) {
            case WARRIOR -> GearScanner.Rule.of(new String[] {"rogues"}, new String[] {"warrior"});
            case ASSASSIN -> GearScanner.Rule.of(new String[] {"rogues"}, new String[] {"rogue", "assassin"});
            case ARCHER -> MOD_ARCHERS;
            case PALADIN -> GearScanner.Rule.of(new String[] {"paladins"}, new String[] {"paladin", "crusader"});
            case PRIEST -> GearScanner.Rule.of(new String[] {"paladins"}, new String[] {"priest", "prior", "monk"});
            case BERSERKER -> MOD_BERSERKER;
            case WITCHER -> MOD_WITCHER;
            case FIRE_MAGE -> GearScanner.Rule.of(new String[] {"wizards"}, new String[] {"fire", "flame", "pyro"}, "fire");
            case FROST_MAGE -> GearScanner.Rule.of(new String[] {"wizards"}, new String[] {"frost", "ice", "cryo"}, "frost", "ice");
            case ARCANE_MAGE, MAGE -> GearScanner.Rule.of(new String[] {"wizards"}, new String[] {"arcane"}, "arcane");
            case LIGHTNING_MAGE -> GearScanner.Rule.of(new String[] {}, new String[] {"lightning", "thunder", "spark", "storm"}, "lightning");
            case DARK_MAGE -> GearScanner.Rule.of(new String[] {}, new String[] {"dark", "necro", "lich", "soul", "wither"}, "soul");
            case AIR_MAGE -> GearScanner.Rule.of(new String[] {"elemental"}, new String[] {"wind", "air", "hurricane", "gale"}, "air", "wind");
            case WATER_MAGE -> GearScanner.Rule.of(new String[] {"elemental"}, new String[] {"aqua", "water", "ocean", "tide"}, "water");
            case EARTH_MAGE -> GearScanner.Rule.of(new String[] {"elemental"}, new String[] {"terra", "earth", "mountain"}, "earth");
            default -> null;
        };
    }

    private static List<GearScanner.Category> categories(EquipmentSlot slot) {
        return List.of(category(slot, false), category(slot, true));
    }

    /** From A up: one full set of the style (same material), as close to the rank as the installed mods allow. */
    private static void themedSet(Map<EquipmentSlot, ItemStack> out, CombatStyle style, AdventurerRank rank, RandomSource random,
                                  GearScanner.Rule rule) {
        ItemStack anchor = GearScanner.pickRule(categories(EquipmentSlot.CHEST), rank, random, rule);
        if (anchor.isEmpty()) return;
        out.put(EquipmentSlot.CHEST, anchor);
        for (EquipmentSlot slot : SLOTS) {
            if (slot == EquipmentSlot.CHEST) continue;
            ItemStack piece = ItemStack.EMPTY;
            for (GearScanner.Category category : categories(slot)) {
                piece = GearScanner.matchingPiece(category, anchor, rank);
                if (!piece.isEmpty()) break;
            }
            if (piece.isEmpty()) piece = GearScanner.pickRule(categories(slot), rank, random, rule);
            if (!piece.isEmpty()) out.put(slot, piece);
        }
    }

    /** Below A: random pieces, mostly of the style, sometimes plain or from another class. */
    private static void mixedSet(Map<EquipmentSlot, ItemStack> out, CombatStyle style, AdventurerRank rank, RandomSource random,
                                 GearScanner.Rule rule) {
        List<GearScanner.Rule> others = new ArrayList<>();
        for (CombatStyle other : CombatStyle.values()) {
            GearScanner.Rule r = other == style || other == CombatStyle.MAGE ? null : rule(other, null);
            if (r != null && other != CombatStyle.WITCHER) others.add(r);
        }
        for (EquipmentSlot slot : SLOTS) {
            float roll = random.nextFloat();
            ItemStack piece = ItemStack.EMPTY;
            if (roll < 0.55F) {
                piece = GearScanner.pickRule(categories(slot), rank, random, rule);
            } else if (roll >= 0.8F && !others.isEmpty()) {
                piece = GearScanner.pickRule(categories(slot), rank, random, others.get(random.nextInt(others.size())));
            }
            if (piece.isEmpty()) piece = GearScanner.pick(category(slot, false), rank, random);
            if (piece.isEmpty()) piece = GearScanner.pickRule(categories(slot), rank, random, rule);
            if (!piece.isEmpty()) out.put(slot, piece);
        }
    }

    private static Set<String> schools(CombatStyle style) {
        return switch (style) {
            case FIRE_MAGE -> Set.of("fire");
            case FROST_MAGE -> Set.of("frost", "ice");
            case ARCANE_MAGE, MAGE -> Set.of("arcane");
            case LIGHTNING_MAGE -> Set.of("lightning");
            case AIR_MAGE -> Set.of("air", "wind");
            case WATER_MAGE -> Set.of("water");
            case EARTH_MAGE -> Set.of("earth");
            case PRIEST -> Set.of("healing", "holy");
            case DARK_MAGE -> Set.of("soul");
            case BARD -> Set.of("healing", "arcane");
            default -> Set.of();
        };
    }

    /** Paladins always wear a full set, one rank tier heavier than their own. */
    private static void addHeavyArmor(Map<EquipmentSlot, ItemStack> result, AdventurerRank rank, RandomSource random) {
        AdventurerRank tier = AdventurerRank.byIndex(Math.min(AdventurerRank.values().length - 1, rank.ordinal() + 1));
        ItemStack anchor = ItemStack.EMPTY;
        for (EquipmentSlot slot : SLOTS) {
            GearScanner.Category category = category(slot, false);
            ItemStack piece = anchor.isEmpty() ? ItemStack.EMPTY : GearScanner.matchingPiece(category, anchor, tier);
            if (piece.isEmpty()) piece = GearScanner.pick(category, tier, random);
            if (anchor.isEmpty()) anchor = piece;
            if (piece.isEmpty()) {
                piece = new ItemStack(slot == EquipmentSlot.CHEST ? Items.IRON_CHESTPLATE : slot == EquipmentSlot.HEAD ? Items.IRON_HELMET
                        : slot == EquipmentSlot.LEGS ? Items.IRON_LEGGINGS : Items.IRON_BOOTS);
            }
            result.put(slot, piece);
        }
    }

    /** Assassins wear dark leather unless a modded light set is found. */
    private static void addLightArmor(Map<EquipmentSlot, ItemStack> result, AdventurerRank rank, RandomSource random) {
        ItemStack anchor = ItemStack.EMPTY;
        for (EquipmentSlot slot : SLOTS) {
            GearScanner.Category category = category(slot, false);
            ItemStack piece = anchor.isEmpty()
                    ? GearScanner.pickNamed(category, rank, random, "rogue", "assassin", "leather", "hood")
                    : GearScanner.matchingPiece(category, anchor, rank);
            if (!piece.isEmpty() && anchor.isEmpty()) anchor = piece;
            if (piece.isEmpty()) {
                piece = new ItemStack(slot == EquipmentSlot.CHEST ? Items.LEATHER_CHESTPLATE : slot == EquipmentSlot.HEAD ? Items.LEATHER_HELMET
                        : slot == EquipmentSlot.LEGS ? Items.LEATHER_LEGGINGS : Items.LEATHER_BOOTS);
                piece.set(DataComponents.DYED_COLOR, new DyedItemColor(0x22222B, true));
            }
            result.put(slot, piece);
        }
    }

    private static void addArmor(Map<EquipmentSlot, ItemStack> result, AdventurerRank rank, RandomSource random) {
        float chance = 0.35F + rank.ordinal() * 0.12F;
        boolean wantsSet = random.nextBoolean();
        ItemStack anchor = ItemStack.EMPTY;
        for (EquipmentSlot slot : SLOTS) {
            if (random.nextFloat() >= chance) continue;
            GearScanner.Category category = category(slot, false);
            ItemStack piece = wantsSet && !anchor.isEmpty()
                    ? GearScanner.matchingPiece(category, anchor, rank) : ItemStack.EMPTY;
            if (piece.isEmpty()) piece = GearScanner.pick(category, rank, random);
            if (anchor.isEmpty()) anchor = piece;
            result.put(slot, piece);
        }
    }

    /** Mages always dress as mages: modded robes if any exist, otherwise dyed leather. */
    private static void addRobes(Map<EquipmentSlot, ItemStack> result, AdventurerRank rank, RandomSource random,
                                 Set<String> schools, int fixedDye) {
        ItemStack anchor = ItemStack.EMPTY;
        int dye = fixedDye >= 0 ? fixedDye : ROBE_COLORS[random.nextInt(ROBE_COLORS.length)];
        for (EquipmentSlot slot : SLOTS) {
            GearScanner.Category category = category(slot, true);
            ItemStack piece = anchor.isEmpty() ? ItemStack.EMPTY : GearScanner.matchingPiece(category, anchor, rank);
            if (piece.isEmpty()) piece = GearScanner.pickForSchools(category, rank, random, schools);
            if (!piece.isEmpty()) {
                if (anchor.isEmpty()) anchor = piece;
            } else if (slot != EquipmentSlot.HEAD) {
                piece = new ItemStack(slot == EquipmentSlot.CHEST ? Items.LEATHER_CHESTPLATE
                        : slot == EquipmentSlot.LEGS ? Items.LEATHER_LEGGINGS : Items.LEATHER_BOOTS);
                piece.set(DataComponents.DYED_COLOR, new DyedItemColor(dye, true));
            }
            result.put(slot, piece);
        }
    }

    private static GearScanner.Category category(EquipmentSlot slot, boolean caster) {
        return switch (slot) {
            case HEAD -> caster ? GearScanner.Category.CASTER_HEAD : GearScanner.Category.HEAD;
            case CHEST -> caster ? GearScanner.Category.CASTER_CHEST : GearScanner.Category.CHEST;
            case LEGS -> caster ? GearScanner.Category.CASTER_LEGS : GearScanner.Category.LEGS;
            default -> caster ? GearScanner.Category.CASTER_FEET : GearScanner.Category.FEET;
        };
    }

    private Loadout() {}
}
