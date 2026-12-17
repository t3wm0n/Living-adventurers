package dev.livingadventurers.industry.teleport;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.gear.RfItemUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/**
 * Dual-Mode Portal Gun:
 * - LMB: Shoot Cyan Portal A (paired with Portal B, 5,000 RF)
 * - RMB: Shoot Emerald Portal B (paired with Portal A, 5,000 RF)
 * - Shift+RMB: Open 3D Anchor Rift Portal to your bound Teleport Anchor (or open Anchor menu if none bound)
 * - Shift+LMB (or Keybind): Open Anchor Network GUI to bind/select any Teleport Anchor
 */
public class PortalManipulatorItem extends Item {
    public static final int CAPACITY = 5_000_000;
    public static final int MAX_RECEIVE = 100_000;

    public PortalManipulatorItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override public boolean isDamageable(ItemStack stack) { return false; }
    @Override public void setDamage(ItemStack stack, int damage) {}
    @Override public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, Consumer<Item> onBroken) { return 0; }
    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return RfItemUtil.barWidth(stack, CAPACITY); }
    @Override public int getBarColor(ItemStack stack) { return RfItemUtil.barColor(stack, CAPACITY); }

    public static void openAnchorMenu(ServerPlayer sp, ItemStack stack) {
        List<TeleportNetworkData.Entry> all = TeleportNetworkData.get(sp.server).allSorted();
        int rf = RfItemUtil.getEnergy(stack);
        var playerPos = sp.blockPosition();
        var playerDim = sp.serverLevel().dimension().location();

        List<PortalManipulatorMenu.Target> targets = all.stream()
                .map(e -> new PortalManipulatorMenu.Target(
                        e.pos(), e.dimension(), e.name(),
                        TeleportHelper.computeCost(playerPos, playerDim, e.pos(), e.dimension())))
                .toList();

        sp.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new PortalManipulatorMenu(id, rf, targets),
                Component.translatable("item.livingadventurers.portal_manipulator")),
                buf -> PortalManipulatorMenu.write(buf, rf, targets));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            if (player.isShiftKeyDown()) {
                BlockPos boundPos = stack.get(IndustryRegistry.BOUND_ANCHOR_POS.get());
                ResourceLocation boundDim = stack.get(IndustryRegistry.BOUND_ANCHOR_DIM.get());
                if (boundPos != null && boundDim != null) {
                    TeleportHelper.openAnchorRift(sp, boundPos, boundDim);
                } else {
                    openAnchorMenu(sp, stack);
                }
            } else {
                // Mode 1 RMB: shoot Emerald Portal B!
                TeleportHelper.shootPairedPortal(sp, RiftPortalEntity.KIND_B);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        RfItemUtil.appendEnergyTooltip(stack, CAPACITY, tooltip);
        String bound = stack.get(IndustryRegistry.BOUND_ANCHOR_NAME.get());
        if (bound != null && !bound.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.livingadventurers.portal.bound", bound).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        tooltip.add(Component.translatable("tooltip.livingadventurers.portal.mode1").withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.livingadventurers.portal.mode2").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.livingadventurers.portal.select").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
