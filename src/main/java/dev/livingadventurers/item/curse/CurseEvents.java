package dev.livingadventurers.item.curse;

import dev.livingadventurers.ModRegistry;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;

public final class CurseEvents {
    private static boolean reaper(Player p) {
        return p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof ReaperHelmItem;
    }

    public static void onDeath(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof Player killer && reaper(killer)) {
            killer.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 2, false, true, true));
            killer.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80, 2, false, true, true));
        }
    }

    public static void onDamage(LivingDamageEvent.Pre e) {
        float amount = e.getNewDamage();
        if (e.getSource().getEntity() instanceof Player attacker && SinfulTalismanItem.any(attacker)) {
            if (amount > 0) attacker.heal(amount * 0.05F);
            if (attacker.getRandom().nextFloat() < 0.20F) e.getEntity().addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 0));
        }
        if (e.getEntity() instanceof Player victim && victim.getItemBySlot(EquipmentSlot.HEAD).is(ModRegistry.REAPER_HELM.get())) {
            if (victim.getRandom().nextFloat() < 0.30F) victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0));
            e.setNewDamage(amount * 1.3F);
        }
    }

    public static void onXp(PlayerXpEvent.PickupXp e) {
        if (reaper(e.getEntity())) e.getEntity().giveExperiencePoints(e.getOrb().getValue() * 2);
    }

    public static void onShieldBlock(LivingShieldBlockEvent e) {
        if (e.getEntity() instanceof Player p) {
            ItemStack use = p.getUseItem();
            if (use.getItem() instanceof CurseShieldItem) CurseShieldItem.onBlock(p, e.getBlockedDamage());
        }
    }

    private CurseEvents() {}
}
