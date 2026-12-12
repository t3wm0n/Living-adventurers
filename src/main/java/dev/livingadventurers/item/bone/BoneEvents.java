package dev.livingadventurers.item.bone;

import dev.livingadventurers.ModRegistry;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;

public final class BoneEvents {
    private static final float LOW_HEALTH = 0.35F;
    private static final int WEAR = 5;

    public static void onShieldBlock(LivingShieldBlockEvent e) {
        if (e.getEntity() instanceof Player p && p.getUseItem().getItem() instanceof BoneShieldItem) {
            BoneShieldItem.absorb(p, p.getUseItem(), e.getBlockedDamage());
        }
    }

    /** At low health a held bone blade soaks post-armor/shield damage and loses 5 durability per point. */
    public static void onDamage(LivingDamageEvent.Pre e) {
        if (!(e.getEntity() instanceof Player p) || p.level().isClientSide()) return;
        if (e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (p.getHealth() > p.getMaxHealth() * LOW_HEALTH) return;
        float amount = e.getNewDamage();
        if (amount <= 0.0F) return;
        EquipmentSlot slot;
        ItemStack blade;
        if (p.getMainHandItem().is(ModRegistry.BONE_BLADE.get())) {
            slot = EquipmentSlot.MAINHAND;
            blade = p.getMainHandItem();
        } else if (p.getOffhandItem().is(ModRegistry.BONE_BLADE.get())) {
            slot = EquipmentSlot.OFFHAND;
            blade = p.getOffhandItem();
        } else {
            return;
        }
        int cost = (int) Math.ceil(amount * WEAR);
        int left = blade.getMaxDamage() - blade.getDamageValue();
        if (cost <= left) {
            e.setNewDamage(0.0F);
            blade.hurtAndBreak(cost, p, slot);
        } else {
            e.setNewDamage(Math.max(0.0F, amount - left / (float) WEAR));
            blade.hurtAndBreak(left, p, slot);
        }
    }

    private BoneEvents() {}
}
