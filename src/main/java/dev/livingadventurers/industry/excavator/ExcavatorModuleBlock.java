package dev.livingadventurers.industry.excavator;

import dev.livingadventurers.industry.energy.IWrenchable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/**
 * Attachable Excavator configuration module placed adjacent to the 5x4x7 chassis:
 * - Fluid Pump Module: automatically drains Water/Lava/modded fluids from the 21x21 quarry into internal 64,000 mB tank
 * - Ore Filter Module: unlocks "Ores Only" filtering mode in the Excavator GUI
 */
public class ExcavatorModuleBlock extends Block implements IWrenchable {
    public enum Kind {
        FLUID_PUMP("tooltip.livingadventurers.excavator.module_fluid"),
        ORE_FILTER("tooltip.livingadventurers.excavator.module_ores");

        private final String tooltipKey;
        Kind(String tooltipKey) { this.tooltipKey = tooltipKey; }
        public String tooltipKey() { return tooltipKey; }
    }

    private final Kind kind;

    public ExcavatorModuleBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public Kind kind() { return kind; }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !state.is(oldState.getBlock())) ExcavatorCasingBlock.notifyNearby(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!level.isClientSide() && !state.is(newState.getBlock())) ExcavatorCasingBlock.notifyNearby(level, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            RotaryExcavatorBlockEntity owner = ExcavatorCasingBlock.findOwnerOrAdjacent(level, pos);
            if (owner != null) {
                owner.recount(level);
                if (owner.formed()) {
                    player.openMenu(owner);
                    return InteractionResult.CONSUME;
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(kind.tooltipKey()).withStyle(ChatFormatting.AQUA));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
