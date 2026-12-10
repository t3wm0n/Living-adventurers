package dev.livingadventurers.item.bone;

import dev.livingadventurers.ModRegistry;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;

/** Elytra subtype, repaired with magebones. */
public class BoneWingsItem extends ElytraItem {
    public BoneWingsItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(ModRegistry.MAGEBONE.get());
    }
}
