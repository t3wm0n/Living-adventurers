package dev.livingadventurers.item.bone;

import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.dungeon.BoneSpikeEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

/** Blocks like a normal shield and stores the blocked damage. At 100% Shift+RMB sends bones erupting from the ground. */
public class BoneShieldItem extends ShieldItem {
    public static final float MAX = 80.0F;
    public static final double RADIUS = 3.0;
    private static final double RANGE = 14.0;

    public BoneShieldItem(Properties properties) {
        super(properties);
    }

    public static float charge(ItemStack stack) {
        return stack.getOrDefault(ModRegistry.SHIELD_ABSORB.get(), 0.0F);
    }

    public static void absorb(Player player, ItemStack stack, float blocked) {
        if (blocked <= 0) return;
        boolean wasFull = charge(stack) >= MAX;
        float now = Math.min(MAX, charge(stack) + blocked);
        stack.set(ModRegistry.SHIELD_ABSORB.get(), now);
        if (!wasFull && now >= MAX) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.6F);
            player.displayClientMessage(Component.translatable("tooltip.livingadventurers.bone_shield.ready").withStyle(ChatFormatting.GOLD), true);
        } else {
            player.displayClientMessage(Component.translatable("tooltip.livingadventurers.bone_shield.charge", Math.round(100.0F * now / MAX)), true);
        }
    }

    private static Vec3 aim(Player player) {
        HitResult hit = player.pick(RANGE, 1.0F, false);
        Vec3 at = hit.getLocation();
        BlockPos.MutableBlockPos p = BlockPos.containing(at).mutable();
        if (hit.getType() == HitResult.Type.BLOCK) return at;
        for (int i = 0; i < 14; i++) {
            if (!player.level().getBlockState(p).getCollisionShape(player.level(), p).isEmpty()) return new Vec3(at.x, p.getY() + 1.0, at.z);
            p.move(0, -1, 0);
        }
        return at;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!(entity instanceof ServerPlayer player) || player.tickCount % 3 != 0) return;
        if (!player.isShiftKeyDown() || charge(stack) < MAX) return;
        if (player.getMainHandItem() != stack && player.getOffhandItem() != stack) return;
        ServerLevel sl = player.serverLevel();
        Vec3 c = aim(player);
        DustParticleOptions dust = new DustParticleOptions(new Vector3f(1.0F, 0.85F, 0.35F), 1.3F);
        for (int i = 0; i < 28; i++) {
            double a = i * Math.PI * 2.0 / 28;
            sl.sendParticles(player, dust, true, c.x + Math.cos(a) * RADIUS, c.y + 0.12, c.z + Math.sin(a) * RADIUS, 1, 0, 0, 0, 0);
        }
        for (int i = 0; i < 4; i++) {
            sl.sendParticles(player, dust, true, c.x + (sl.random.nextDouble() - 0.5) * 2, c.y + 0.12, c.z + (sl.random.nextDouble() - 0.5) * 2, 1, 0, 0, 0, 0);
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && charge(stack) >= MAX) {
            if (level instanceof ServerLevel sl) erupt(sl, player, stack);
            return InteractionResultHolder.success(stack);
        }
        return super.use(level, player, hand);
    }

    private void erupt(ServerLevel level, Player player, ItemStack stack) {
        Vec3 c = aim(player);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(RADIUS, 3.0, RADIUS),
                e -> e.isAlive() && !(e instanceof Player) && !e.isAlliedTo(player) && !(e instanceof TamableAnimal t && t.isOwnedBy(player)))) {
            double d = Math.hypot(e.getX() - c.x, e.getZ() - c.z);
            if (d > RADIUS) continue;
            float dmg = (float) (50.0 - 30.0 * (d / RADIUS));
            e.hurt(level.damageSources().playerAttack(player), dmg);
            e.push(0.0, 0.7, 0.0);
            e.hurtMarked = true;
        }
        BoneSpikeEntity.spawn(level, c.x, c.y, c.z, 2.0F, 0);
        BoneSpikeEntity.ring(level, c, 1.4, 6, 1.6F, 2);
        BoneSpikeEntity.ring(level, c, 2.6, 10, 1.3F, 4);
        level.sendParticles(ParticleTypes.CRIT, c.x, c.y + 0.5, c.z, 40, 1.5, 0.7, 1.5, 0.4);
        level.playSound(null, BlockPos.containing(c), SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 2.0F, 0.6F);
        level.playSound(null, BlockPos.containing(c), SoundEvents.SKELETON_DEATH, SoundSource.PLAYERS, 1.5F, 0.5F);
        stack.set(ModRegistry.SHIELD_ABSORB.get(), 0.0F);
        player.getCooldowns().addCooldown(this, 40);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        float now = charge(stack);
        int filled = Math.round(20.0F * now / MAX);
        ChatFormatting color = now >= MAX ? ChatFormatting.GOLD : ChatFormatting.AQUA;
        MutableComponent bar = Component.literal("|".repeat(filled)).withStyle(color)
                .append(Component.literal("|".repeat(20 - filled)).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.livingadventurers.bone_shield.absorbed", Math.round(100.0F * now / MAX)).withStyle(color));
        tooltip.add(bar);
        tooltip.add(Component.translatable("tooltip.livingadventurers.bone_shield.info").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.livingadventurers.bone_shield.strike").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
