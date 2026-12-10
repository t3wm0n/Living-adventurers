package dev.livingadventurers.abyss;

import dev.livingadventurers.LivingAdventurers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = LivingAdventurers.MOD_ID)
public final class AbyssEvents {
    private AbyssEvents() {}

    @SubscribeEvent
    public static void onItem(PlayerInteractEvent.RightClickItem event) {
        if (tryTake(event.getEntity(), event.getItemStack())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        }
    }

    @SubscribeEvent
    public static void onBlock(PlayerInteractEvent.RightClickBlock event) {
        if (tryTake(event.getEntity(), event.getItemStack())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        }
    }

    private static boolean tryTake(Player player, ItemStack stack) {
        if (!stack.is(Items.GLASS_BOTTLE)) return false;
        AbyssalIchorCloudEntity cloud = find(player);
        if (cloud == null) return false;
        cloud.take(player, stack);
        return true;
    }

    /** The cloud nearest to the point the player looks at, within 4 blocks of it. */
    private static AbyssalIchorCloudEntity find(Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(5.0));
        HitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 point = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
        AbyssalIchorCloudEntity best = null;
        double bestDistance = 16.0;
        for (AbyssalIchorCloudEntity cloud : player.level().getEntitiesOfClass(AbyssalIchorCloudEntity.class, new AABB(point, point).inflate(5.0))) {
            double d = cloud.position().distanceToSqr(point);
            if (cloud.remainingBottles() > 0 && d <= bestDistance && cloud.distanceToSqr(player) <= 49.0) {
                best = cloud;
                bestDistance = d;
            }
        }
        return best;
    }
}
