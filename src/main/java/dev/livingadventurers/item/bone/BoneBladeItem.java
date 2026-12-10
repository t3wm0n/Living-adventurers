package dev.livingadventurers.item.bone;

import dev.livingadventurers.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Netherite-durability sword with extra reach. Every hit stretches the blade and pierces what stands behind the target. */
public class BoneBladeItem extends SwordItem {
    public BoneBladeItem(Properties properties) {
        super(Tiers.NETHERITE, properties);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean result = super.hurtEnemy(stack, target, attacker);
        if (attacker instanceof Player player && attacker.level() instanceof ServerLevel level) {
            Vec3 start = target.getBoundingBox().getCenter();
            Vec3 dir = start.subtract(player.getEyePosition()).normalize();
            double reach = 3.5;
            AABB box = new AABB(start, start.add(dir.scale(reach))).inflate(1.0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != target && e != player && e.isAlive() && !e.isAlliedTo(player))) {
                Vec3 rel = e.getBoundingBox().getCenter().subtract(start);
                double along = rel.dot(dir);
                if (along < 0 || along > reach || rel.subtract(dir.scale(along)).length() > 1.2) continue;
                e.hurt(level.damageSources().playerAttack(player), 6.0F);
            }
            ItemParticleOption bone = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModRegistry.DEMON_BONE.get()));
            for (double d = 0.0; d <= reach; d += 0.5) {
                level.sendParticles(bone, start.x + dir.x * d, start.y + dir.y * d, start.z + dir.z * d, 2, 0.05, 0.05, 0.05, 0.0);
                level.sendParticles(ParticleTypes.CRIT, start.x + dir.x * d, start.y + dir.y * d, start.z + dir.z * d, 1, 0, 0, 0, 0);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.SKELETON_HURT, SoundSource.PLAYERS, 0.8F, 0.6F);
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.livingadventurers.bone_blade.reach").withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.livingadventurers.bone_blade.pierce").withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.livingadventurers.bone_blade.absorb").withStyle(ChatFormatting.AQUA));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
