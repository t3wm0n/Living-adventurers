package dev.livingadventurers.item;

import dev.livingadventurers.item.curse.SinfulTalismanItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Curios "charm" accessory. The logic lives in the static handlers below and runs while the item is worn:
 * keeper_head_charm - resistance; demon_heart_charm - slow regeneration; oak_root_charm - grows nearby crops;
 * swamp_silt_charm - melee attackers are mired; wolf_claw_charm - bleeding hits and a speed rush on kills;
 * water_tear_charm - tidal regeneration in water/rain; traveler_dust_charm - ash escape at low health, no fall damage.
 */
public class CharmItem extends Item {
    private static final List<CharmItem> ALL = new ArrayList<>();
    private static final String ASH_CD = "charm_ash_cd";
    private final String id;

    public CharmItem(String id) {
        super(new Properties().stacksTo(1).rarity(Rarity.RARE));
        this.id = id;
        ALL.add(this);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.livingadventurers.charm." + id).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.livingadventurers.charm." + id + ".extra").withStyle(ChatFormatting.DARK_AQUA));
        super.appendHoverText(stack, context, tooltip, flag);
    }

    private static boolean worn(Player player, String id) {
        if (!ModList.get().isLoaded("curios")) return false;
        for (CharmItem charm : ALL) {
            if (charm.id.equals(id)) return SinfulTalismanItem.inCurios(player, charm);
        }
        return false;
    }

    private static void effect(Player p, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e, int ticks, int amp) {
        p.addEffect(new MobEffectInstance(e, ticks, amp, true, false, true));
    }

    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0 || !ModList.get().isLoaded("curios")) return;
        ServerLevel level = player.serverLevel();
        if (worn(player, "keeper_head_charm")) effect(player, MobEffects.DAMAGE_RESISTANCE, 100, 0);
        if (worn(player, "demon_heart_charm") && player.tickCount % 60 == 0 && player.getHealth() < player.getMaxHealth()) player.heal(1.0F);
        if (worn(player, "oak_root_charm") && player.tickCount % 100 == 0) grow(level, player);
        if (worn(player, "water_tear_charm") && player.isInWaterOrRain()) {
            effect(player, MobEffects.REGENERATION, 80, 1);
            effect(player, MobEffects.DOLPHINS_GRACE, 80, 0);
            effect(player, MobEffects.WATER_BREATHING, 80, 0);
            if (player.isOnFire()) player.clearFire();
        }
    }

    /** Oak roots: bone-meals one random crop or sapling within 5 blocks. */
    private static void grow(ServerLevel level, Player player) {
        for (int i = 0; i < 10; i++) {
            BlockPos pos = player.blockPosition().offset(level.random.nextInt(11) - 5, level.random.nextInt(3) - 1, level.random.nextInt(11) - 5);
            if (BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), level, pos)) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.0);
                return;
            }
        }
    }

    public static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) return;
        if (victim instanceof Player player && event.getSource().getEntity() instanceof LivingEntity attacker && event.getSource().getDirectEntity() == attacker) {
            if (worn(player, "swamp_silt_charm")) {
                attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                if (player.getRandom().nextFloat() < 0.25F) attacker.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
            }
        }
        if (victim instanceof ServerPlayer player && player.isAlive() && player.getHealth() < player.getMaxHealth() * 0.35F
                && player.serverLevel().getGameTime() >= player.getPersistentData().getLong(ASH_CD) && worn(player, "traveler_dust_charm")) {
            ashEscape(player);
        }
        if (event.getSource().getEntity() instanceof Player attacker && event.getSource().getDirectEntity() == attacker
                && attacker.getRandom().nextFloat() < 0.15F && worn(attacker, "wolf_claw_charm")) {
            victim.addEffect(new MobEffectInstance(dev.livingadventurers.ModRegistry.BLEEDING, 80, 0), attacker);
        }
    }

    public static void onKill(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide() || !(event.getSource().getEntity() instanceof Player player) || !worn(player, "wolf_claw_charm")) return;
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 1));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 120, 0));
    }

    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide() && worn(player, "traveler_dust_charm")) {
            event.setDamageMultiplier(0.0F);
        }
    }

    /** Ashes: blinds nearby mobs, drops their aggro and blinks the player 8-12 blocks away. 60 s cooldown. */
    private static void ashEscape(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 from = player.position();
        Vec3 dest = null;
        for (int i = 0; i < 24 && dest == null; i++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            double r = 8 + level.random.nextDouble() * 4;
            for (int dy = 4; dy >= -6; dy--) {
                Vec3 v = new Vec3(from.x + Math.cos(a) * r, from.y + dy, from.z + Math.sin(a) * r);
                var box = player.getBoundingBox().move(v.subtract(from));
                if (level.isLoaded(BlockPos.containing(v)) && level.noCollision(player, box) && !level.noCollision(player, box.move(0, -0.6, 0))) {
                    dest = v;
                    break;
                }
            }
        }
        if (dest == null) return;
        player.getPersistentData().putLong(ASH_CD, level.getGameTime() + 1200);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(5.0), e -> e != player)) {
            e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
            if (e instanceof Mob mob && mob.getTarget() == player) mob.setTarget(null);
        }
        level.sendParticles(ParticleTypes.ASH, from.x, from.y + 1.0, from.z, 60, 1.0, 1.0, 1.0, 0.05);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, from.x, from.y + 1.0, from.z, 20, 0.8, 0.8, 0.8, 0.02);
        player.teleportTo(dest.x, dest.y, dest.z);
        level.sendParticles(ParticleTypes.WHITE_ASH, dest.x, dest.y + 1.0, dest.z, 40, 0.6, 1.0, 0.6, 0.05);
        level.playSound(null, BlockPos.containing(dest), SoundEvents.ENDERMAN_TELEPORT, player.getSoundSource(), 1.0F, 1.2F);
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60, 0));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 1));
    }
}
