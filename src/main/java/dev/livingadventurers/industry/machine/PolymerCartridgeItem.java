package dev.livingadventurers.industry.machine;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Cartridge holding a fixed volume (ml) of one of the 3 3D-printer polymers. */
public class PolymerCartridgeItem extends Item {
    private final PolymerType polymer;
    private final int mlAmount;

    public PolymerCartridgeItem(PolymerType polymer, int mlAmount, Properties properties) {
        super(properties);
        this.polymer = polymer;
        this.mlAmount = mlAmount;
    }

    public PolymerType polymer() { return polymer; }
    public int mlAmount() { return mlAmount; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.livingadventurers.polymer.volume",
                mlAmount, Component.translatable("polymer.livingadventurers." + polymer.id())).withStyle(polymer.chatColor()));
        tooltip.add(Component.translatable("tooltip.livingadventurers.polymer.use").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
