package dev.livingadventurers.item;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public class EternalPickaxe extends PickaxeItem {
    public EternalPickaxe(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> lookup) {
        ItemEnchantments.Mutable result = new ItemEnchantments.Mutable(super.getAllEnchantments(stack, lookup));
        lookup.get(Enchantments.SILK_TOUCH).ifPresent(holder -> {
            if (result.getLevel(holder) < 1) result.set(holder, 1);
        });
        return result.toImmutable();
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
