package dev.livingadventurers.item;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.ItemStack;

public class EternalSword extends SwordItem {
    public EternalSword(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> lookup) {
        ItemEnchantments.Mutable result = new ItemEnchantments.Mutable(super.getAllEnchantments(stack, lookup));
        lookup.get(Enchantments.SHARPNESS).ifPresent(holder -> {
            if (result.getLevel(holder) < 5) result.set(holder, 5);
        });
        return result.toImmutable();
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
