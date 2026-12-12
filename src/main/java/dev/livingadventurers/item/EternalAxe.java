package dev.livingadventurers.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.common.Tags;

import java.util.List;

/** Triple damage against bosses plus bleeding (see EternalToolEvents). */
public class EternalAxe extends AxeItem {
    public EternalAxe(Tier tier, Properties properties) {
        super(tier, properties);
    }

    public static boolean isBoss(LivingEntity e) {
        return e.getType().is(Tags.EntityTypes.BOSSES)
                || e instanceof dev.livingadventurers.dungeon.KeeperEntity
                || e instanceof dev.livingadventurers.dungeon.BabaYagaHutEntity
                || e instanceof dev.livingadventurers.dungeon.BoneDemonEntity
                || e instanceof dev.livingadventurers.dungeon.AbyssalCoreSlimeEntity
                || e instanceof dev.livingadventurers.mob.CosmicHunterEntity
                || (e instanceof dev.livingadventurers.entity.AdventurerEntity a && a.rank().isBoss())
                || e.getMaxHealth() >= 300.0F;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.livingadventurers.eternal_axe").withStyle(ChatFormatting.AQUA));
        super.appendHoverText(stack, context, tooltip, flag);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
