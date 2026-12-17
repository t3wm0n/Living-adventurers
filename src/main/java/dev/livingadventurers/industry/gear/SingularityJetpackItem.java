package dev.livingadventurers.industry.gear;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/**
 * Endgame Creative-Flight Singularity Grav-Jetpack (20 MRF):
 * - Grants true Creative-style flight (double-tap Space) while worn in Chestplate OR Curios "Back / Pack" slot!
 * - Supports Air Dash (C) and negates fall damage.
 * - Unbreakable & Enchantable.
 */
public class SingularityJetpackItem extends ArmorItem {
    public static final int CAPACITY = 20_000_000;
    public static final int MAX_RECEIVE = 200_000;

    public SingularityJetpackItem(Holder<ArmorMaterial> material, Properties properties) {
        super(material, Type.CHESTPLATE, properties.stacksTo(1).durability(4000));
    }

    @Override public boolean isDamageable(ItemStack stack) { return false; }
    @Override public void setDamage(ItemStack stack, int damage) {}
    @Override public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, Consumer<Item> onBroken) { return 0; }
    @Override public boolean isEnchantable(ItemStack stack) { return true; }
    @Override public int getEnchantmentValue(ItemStack stack) { return 24; }
    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return RfItemUtil.barWidth(stack, CAPACITY); }
    @Override public int getBarColor(ItemStack stack) { return RfItemUtil.barColor(stack, CAPACITY); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        RfItemUtil.appendEnergyTooltip(stack, CAPACITY, tooltip);
        tooltip.add(Component.translatable("tooltip.livingadventurers.singularity_jetpack.1").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.livingadventurers.singularity_jetpack.2").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
