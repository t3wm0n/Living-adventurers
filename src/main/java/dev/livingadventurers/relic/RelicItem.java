package dev.livingadventurers.relic;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A relic that grants a mild effect while carried in the hotbar or off hand. */
public class RelicItem extends Item {
    private final Holder<MobEffect> effect;

    public RelicItem(Properties properties, Holder<MobEffect> effect) {
        super(properties.stacksTo(1));
        this.effect = effect;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof Player player) || (slot >= 9 && slot != 40)) return;
        if (player.tickCount % 40 == 0) {
            player.addEffect(new MobEffectInstance(effect, 300, 0, true, false, true));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltip,
                                net.minecraft.world.item.TooltipFlag flag) {
        tooltip.add(net.minecraft.network.chat.Component.translatable(getDescriptionId() + ".desc").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
