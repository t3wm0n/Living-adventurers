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

import java.util.EnumMap;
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
            case ARCHER -> GearScanner.pick(GearScanner.Category.RANGED, rank, random);
            case ASSASSIN -> {
                ItemStack blade = GearScanner.pickNamed(GearScanner.Category.MELEE, rank, random, "dagger", "knife", "sickle", "claw");
                yield blade.isEmpty() ? GearScanner.pick(GearScanner.Category.MELEE, rank, random) : blade;
            }
            default -> magic ? GearScanner.pickForSchools(GearScanner.Category.CASTER_WEAPON, rank, random, schools(style))
                    : ItemStack.EMPTY;
        };
        if (weapon.isEmpty()) {
            weapon = new ItemStack(switch (style) {
                case WARRIOR, ASSASSIN -> Items.IRON_SWORD;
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
        } else if (style == CombatStyle.PALADIN || (style == CombatStyle.WARRIOR && random.nextFloat() < 0.5F + rank.ordinal() * 0.1F)) {
            result.put(EquipmentSlot.OFFHAND, GearScanner.pick(GearScanner.Category.SHIELD, rank, random));
        }
        if (style.caster()) {
            addRobes(result, rank, random, schools(style), style == CombatStyle.DARK_MAGE ? 0x1B1326 : style == CombatStyle.PRIEST ? 0xEDE6D0 : -1);
        } else if (style == CombatStyle.PALADIN) {
            addHeavyArmor(result, rank, random);
        } else if (style == CombatStyle.ASSASSIN) {
            addLightArmor(result, rank, random);
        } else {
            addArmor(result, rank, random);
        }
        return result;
    }

    private static Set<String> schools(CombatStyle style) {
        return switch (style) {
            case PRIEST -> Set.of("healing", "holy");
            case DARK_MAGE -> Set.of("soul", "arcane");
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
        // Sometimes a matching set, otherwise a mix of pieces from different mods.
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
