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
 * Unbreakable, enchantable Endgame RF Hunter Exosuit with native suit abilities (zero vanilla potion icons!):
 * - Helmet: Underwater Air Supply + Darkness/Blindness immunity
 * - Chestplate: Integrated High-Power Jetpack + Direct Fire/Lava Thermal Shield
 * - Leggings: +35% Movement Speed (pure AttributeModifier)
 * - Boots: No Fall Damage + High Jump (native jump boost) + Step Assist
 * - Full 4/4 Set: RF Energy Shield absorbing all damage above 1 heart (1,500 RF/HP)
 */
public class HunterExosuitItem extends ArmorItem {
    public static final int PIECE_CAPACITY = 2_000_000;
    public static final int CHEST_CAPACITY = 5_000_000;
    public static final int MAX_RECEIVE = 50_000;

    public HunterExosuitItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties.stacksTo(1).durability(2000));
    }

    public int capacity() {
        return getType() == Type.CHESTPLATE ? CHEST_CAPACITY : PIECE_CAPACITY;
    }

    @Override public boolean isDamageable(ItemStack stack) { return false; }
    @Override public void setDamage(ItemStack stack, int damage) {}
    @Override public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, Consumer<Item> onBroken) { return 0; }
    @Override public boolean isEnchantable(ItemStack stack) { return true; }
    @Override public int getEnchantmentValue(ItemStack stack) { return 22; }
    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return RfItemUtil.barWidth(stack, capacity()); }
    @Override public int getBarColor(ItemStack stack) { return RfItemUtil.barColor(stack, capacity()); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        RfItemUtil.appendEnergyTooltip(stack, capacity(), tooltip);
        String key = switch (getType()) {
            case HELMET -> "tooltip.livingadventurers.exo.helmet";
            case CHESTPLATE -> "tooltip.livingadventurers.exo.chest";
            case LEGGINGS -> "tooltip.livingadventurers.exo.legs";
            case BOOTS -> "tooltip.livingadventurers.exo.boots";
            default -> "tooltip.livingadventurers.exo.set";
        };
        tooltip.add(Component.translatable(key).withStyle(ChatFormatting.AQUA));

        tooltip.add(Component.translatable("tooltip.livingadventurers.exo.set").withStyle(ChatFormatting.LIGHT_PURPLE));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
