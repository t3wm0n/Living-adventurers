package dev.livingadventurers.furnace;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

public class CoreBlockItem extends BlockItem {
    private final String element;

    public CoreBlockItem(Block block, Properties properties, String element) {
        super(block, properties);
        this.element = element;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.livingadventurers.core_block." + element).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.livingadventurers.core_block.hint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
