package dev.livingadventurers.industry.energy;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** BlockItem for RF generators, cells and cables showing capacity, transfer/generation rate, and stored RF. */
public class EnergyBlockItem extends BlockItem {
    private final int maxEnergy;
    private final String detailKey;

    public EnergyBlockItem(Block block, Properties properties, int maxEnergy, String detailKey) {
        super(block, properties);
        this.maxEnergy = maxEnergy;
        this.detailKey = detailKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (maxEnergy > 0) {
            int stored = EnergyUtil.readEnergy(stack);
            tooltip.add(Component.translatable("tooltip.livingadventurers.energy_stored",
                    EnergyUtil.formatRf(stored), EnergyUtil.formatRf(maxEnergy)).withStyle(ChatFormatting.AQUA));
        }
        if (detailKey != null && !detailKey.isEmpty()) {
            tooltip.add(Component.translatable(detailKey).withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
