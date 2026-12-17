package dev.livingadventurers.industry.gear;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.IndustrySounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/** Unbreakable, enchantable (Efficiency / Fortune / Silk Touch) RF Void Drill with 1x1 / 3x3 / 5x5 modes & rotary drill audio. */
public class VoidDrillItem extends Item {
    public static final int CAPACITY = 5_000_000;
    public static final int MAX_RECEIVE = 50_000;
    public static final int MODE_1X1 = 0;
    public static final int MODE_3X3 = 1;
    public static final int MODE_5X5 = 2;

    private static final ThreadLocal<Boolean> EXCAVATING = ThreadLocal.withInitial(() -> false);

    public VoidDrillItem(Properties properties) {
        super(properties.stacksTo(1).durability(2000));
    }

    public static int mode(ItemStack stack) {
        return Math.floorMod(stack.getOrDefault(IndustryRegistry.DRILL_MODE.get(), MODE_1X1), 3);
    }

    public static int energyCostForMode(int m) {
        return switch (m) {
            case MODE_3X3 -> 1_200;
            case MODE_5X5 -> 3_500;
            default -> 150;
        };
    }

    public static String modeLabel(int m) {
        return switch (m) {
            case MODE_3X3 -> "3x3";
            case MODE_5X5 -> "5x5";
            default -> "1x1";
        };
    }

    @Override public boolean isDamageable(ItemStack stack) { return false; }
    @Override public void setDamage(ItemStack stack, int damage) {}
    @Override public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, Consumer<Item> onBroken) { return 0; }
    @Override public boolean isEnchantable(ItemStack stack) { return true; }
    @Override public int getEnchantmentValue(ItemStack stack) { return 22; }
    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return RfItemUtil.barWidth(stack, CAPACITY); }
    @Override public int getBarColor(ItemStack stack) { return RfItemUtil.barColor(stack, CAPACITY); }

    /** Continuous quiet electric drill motor hum whenever the player holds the charged Void Drill. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level instanceof ServerLevel sl && entity instanceof Player player) {
            boolean held = selected || player.getOffhandItem() == stack;
            if (held && player.tickCount % 12 == 0 && RfItemUtil.getEnergy(stack) >= 150) {
                IndustrySounds.playDrillIdle(sl, player.blockPosition(), mode(stack));
            }
        }
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        return RfItemUtil.getEnergy(stack) >= 150 && (state.is(BlockTags.MINEABLE_WITH_PICKAXE)
                || state.is(BlockTags.MINEABLE_WITH_SHOVEL)
                || state.is(BlockTags.MINEABLE_WITH_AXE)
                || state.is(BlockTags.MINEABLE_WITH_HOE)
                || !state.requiresCorrectToolForDrops());
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        int m = mode(stack);
        if (RfItemUtil.getEnergy(stack) < energyCostForMode(m)) return 1.0F;
        return m == MODE_5X5 ? 12.0F : m == MODE_3X3 ? 16.0F : 22.0F;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                int next = (mode(stack) + 1) % 3;
                stack.set(IndustryRegistry.DRILL_MODE.get(), next);
                level.playSound(null, player.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.75F, 1.1F + next * 0.2F);
                player.displayClientMessage(Component.translatable("msg.livingadventurers.drill.mode",
                        modeLabel(next), energyCostForMode(next)).withStyle(ChatFormatting.AQUA), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (!level.isClientSide() && state.getDestroySpeed(level, pos) != 0.0F && miner instanceof ServerPlayer player) {
            int m = mode(stack);
            int cost = energyCostForMode(m);
            if (!RfItemUtil.consume(stack, cost)) {
                player.displayClientMessage(Component.translatable("msg.livingadventurers.drill.no_energy")
                        .withStyle(ChatFormatting.RED), true);
                return true;
            }
            IndustrySounds.playDrillMine((ServerLevel) level, pos, m);
            if (m > MODE_1X1 && !EXCAVATING.get()) {
                EXCAVATING.set(true);
                try {
                    excavateArea((ServerLevel) level, pos, player, stack, m == MODE_5X5 ? 2 : 1);
                } finally {
                    EXCAVATING.set(false);
                }
            }
        }
        return true;
    }

    private void excavateArea(ServerLevel level, BlockPos origin, ServerPlayer player, ItemStack stack, int radius) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        Direction face = hit.getType() == HitResult.Type.BLOCK ? hit.getDirection() : player.getDirection().getOpposite();
        Direction.Axis axis = face.getAxis();

        for (int a = -radius; a <= radius; a++) {
            for (int b = -radius; b <= radius; b++) {
                if (a == 0 && b == 0) continue;
                BlockPos p = switch (axis) {
                    case Y -> origin.offset(a, 0, b);
                    case Z -> origin.offset(a, b, 0);
                    case X -> origin.offset(0, b, a);
                };
                BlockState s = level.getBlockState(p);
                if (s.isAir() || s.hasBlockEntity() || s.getDestroySpeed(level, p) < 0.0F || !isCorrectToolForDrops(stack, s)) {
                    continue;
                }
                if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, p, s, player)).isCanceled()) {
                    continue;
                }
                List<ItemStack> drops = Block.getDrops(s, level, p, null, player, stack);
                level.removeBlock(p, false);
                for (ItemStack drop : drops) {
                    if (!player.getInventory().add(drop)) {
                        Block.popResource(level, player.blockPosition(), drop);
                    }
                }
            }
        }
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, origin.getX() + 0.5, origin.getY() + 0.5, origin.getZ() + 0.5,
                14, radius * 0.6, radius * 0.6, radius * 0.6, 0.06);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int m = mode(stack);
        RfItemUtil.appendEnergyTooltip(stack, CAPACITY, tooltip);
        tooltip.add(Component.translatable("tooltip.livingadventurers.drill.mode", modeLabel(m), energyCostForMode(m))
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.livingadventurers.drill.hint").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
