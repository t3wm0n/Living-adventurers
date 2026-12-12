package dev.livingadventurers.item.curse;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.List;

/** Mines a 3x3x3 area. Cursed: each neighbour has a 30% chance to drop nothing. */
public class VoidPickaxeItem extends PickaxeItem {
    private static final ThreadLocal<Boolean> MINING = ThreadLocal.withInitial(() -> false);
    private final boolean cleansed;

    public VoidPickaxeItem(Tier tier, Properties properties, boolean cleansed) {
        super(tier, properties);
        this.cleansed = cleansed;
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (!level.isClientSide() && state.getDestroySpeed(level, pos) != 0.0F) {
            stack.hurtAndBreak(2, miner, EquipmentSlot.MAINHAND);
            if (miner instanceof ServerPlayer player && !MINING.get()) {
                MINING.set(true);
                try {
                    area(level, pos, player, stack);
                } finally {
                    MINING.set(false);
                }
            }
        }
        return true;
    }

    private void area(Level level, BlockPos origin, ServerPlayer player, ItemStack stack) {
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            if (stack.isEmpty()) return;
            if (x == 0 && y == 0 && z == 0) continue;
            BlockPos p = origin.offset(x, y, z);
            BlockState s = level.getBlockState(p);
            if (s.isAir() || s.hasBlockEntity() || !isCorrectToolForDrops(stack, s) || s.getDestroySpeed(level, p) < 0) continue;
            if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, p, s, player)).isCanceled()) continue;
            if (cleansed || level.random.nextFloat() >= 0.30F) {
                Block.dropResources(s, level, p, null, player, stack);
            }
            level.removeBlock(p, false);
            stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CurseTooltips.add(tooltip, cleansed ? "cleansed_void_pickaxe" : "void_pickaxe", 1, !cleansed);
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
