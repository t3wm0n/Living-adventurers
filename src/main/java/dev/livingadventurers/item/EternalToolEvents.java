package dev.livingadventurers.item;

import dev.livingadventurers.ModRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

public final class EternalToolEvents {
    /** Axe: x3 damage to bosses and bleeding for 8 seconds. */
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof Player player) || event.getSource().getDirectEntity() != player) return;
        if (!(player.getMainHandItem().getItem() instanceof EternalAxe) || !EternalAxe.isBoss(event.getEntity())) return;
        event.setAmount(event.getAmount() * 3.0F);
        event.getEntity().addEffect(new MobEffectInstance(ModRegistry.BLEEDING, 160, 0), player);
    }

    /** Shovel: drops of broken blocks are replaced by their furnace result. */
    public static void onDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof Player) || !(event.getTool().getItem() instanceof EternalShovel)) return;
        ServerLevel level = event.getLevel();
        for (ItemEntity drop : event.getDrops()) {
            ItemStack stack = drop.getItem();
            SingleRecipeInput input = new SingleRecipeInput(stack);
            level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level).ifPresent(holder -> {
                ItemStack result = holder.value().assemble(input, level.registryAccess());
                if (result.isEmpty()) return;
                result.setCount(result.getCount() * stack.getCount());
                drop.setItem(result);
                level.sendParticles(ParticleTypes.FLAME, drop.getX(), drop.getY() + 0.2, drop.getZ(), 4, 0.15, 0.15, 0.15, 0.01);
            });
        }
    }

    private EternalToolEvents() {}
}
