package dev.livingadventurers.industry.gear;

import dev.livingadventurers.industry.IndustryRegistry;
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
 * Unbreakable, enchantable RF Hunter Jetpack:
 * Can be worn EITHER in the Chestplate slot OR in the Curios "Back / Pack" slot!
 */
public class HunterJetpackItem extends ArmorItem {
    public static final int CAPACITY = 2_000_000;
    public static final int MAX_RECEIVE = 20_000;

    public HunterJetpackItem(Holder<ArmorMaterial> material, Properties properties) {
        super(material, Type.CHESTPLATE, properties.stacksTo(1).durability(1000));
    }

    public static boolean isHoverEnabled(ItemStack stack) {
        return stack.getOrDefault(IndustryRegistry.JETPACK_HOVER.get(), false);
    }

    public static void setHoverEnabled(ItemStack stack, boolean value) {
        stack.set(IndustryRegistry.JETPACK_HOVER.get(), value);
    }

    @Override public boolean isDamageable(ItemStack stack) { return false; }
    @Override public void setDamage(ItemStack stack, int damage) {}
    @Override public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, Consumer<Item> onBroken) { return 0; }
    @Override public boolean isEnchantable(ItemStack stack) { return true; }
    @Override public int getEnchantmentValue(ItemStack stack) { return 18; }
    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return RfItemUtil.barWidth(stack, CAPACITY); }
    @Override public int getBarColor(ItemStack stack) { return RfItemUtil.barColor(stack, CAPACITY); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        RfItemUtil.appendEnergyTooltip(stack, CAPACITY, tooltip);
        tooltip.add(Component.translatable("tooltip.livingadventurers.jetpack.hover_state",
                Component.translatable(isHoverEnabled(stack) ? "gui.livingadventurers.reactor.btn_on" : "gui.livingadventurers.reactor.btn_off"))
                .withStyle(isHoverEnabled(stack) ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.livingadventurers.jetpack.controls").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
