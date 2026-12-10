package dev.livingadventurers.item.curse;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** x3 experience and Resistance on kills. Cursed: +30% incoming damage and Darkness. */
public class ReaperHelmItem extends ArmorItem {
    public final boolean cleansed;

    public ReaperHelmItem(Holder<ArmorMaterial> material, Properties properties, boolean cleansed) {
        super(material, Type.HELMET, properties);
        this.cleansed = cleansed;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CurseTooltips.add(tooltip, cleansed ? "cleansed_reapers_greed_helm" : "reapers_greed_helm", 2, !cleansed);
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
