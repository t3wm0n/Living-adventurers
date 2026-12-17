package dev.livingadventurers.relic;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.item.curse.SinfulTalismanItem;
import dev.livingadventurers.mob.MimicEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;

/**
 * Unique Curios-native behaviors for all 5 Living Adventurers Relics:
 * 1. relic_lantern (Belt): clears darkness/blindness, reveals hostiles & Mimics within 18 blocks, +25% XP on kills.
 * 2. stoneheart_amulet (Chest Pocket): +4 Armor, +30% Knockback Resistance, emergency Stone Shell below 30% HP (45s CD).
 * 3. ember_heart (Chest Pocket): native fire/lava immunity, 30% melee flame burst (+3 fire dmg), ignites melee attackers.
 * 4. miner_sigil (Hands): +35% mining speed & +1 block reach (AttributeModifiers), 15% chance for bonus ore drops.
 * 5. wayfarer_charm (Charm): +15% move speed & +0.5 step height (AttributeModifiers), -50% fall damage, sprint food saver.
 */
public final class RelicEvents {
    private static final ResourceLocation STONE_ARMOR_ID = LivingAdventurers.id("relic_stone_armor");
    private static final ResourceLocation STONE_KB_ID = LivingAdventurers.id("relic_stone_kb");
    private static final ResourceLocation MINER_SPEED_ID = LivingAdventurers.id("relic_miner_speed");
    private static final ResourceLocation MINER_REACH_ID = LivingAdventurers.id("relic_miner_reach");
    private static final ResourceLocation WAYFARER_SPEED_ID = LivingAdventurers.id("relic_wayfarer_speed");
    private static final ResourceLocation WAYFARER_STEP_ID = LivingAdventurers.id("relic_wayfarer_step");
    private static final String STONE_SHELL_CD = "la_stone_shell_cd";
    private static final String STONE_SHELL_UNTIL = "la_stone_shell_until";

    private static boolean worn(ServerPlayer player, Item item) {
        return SinfulTalismanItem.inCurios(player, item);
    }

    private static void syncModifier(ServerPlayer player, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
                                     ResourceLocation id, double amount, AttributeModifier.Operation op, boolean active) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst == null) return;
        if (active) {
            if (!inst.hasModifier(id)) inst.addTransientModifier(new AttributeModifier(id, amount, op));
        } else {
            inst.removeModifier(id);
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        ServerLevel sl = player.serverLevel();

        // 1. Relic Lantern (Belt): clears blindness/darkness, reveals hostiles & mimics within 18 blocks
        boolean lantern = worn(player, ModRegistry.RELIC_LANTERN.get());
        if (lantern) {
            player.removeEffect(MobEffects.DARKNESS);
            player.removeEffect(MobEffects.BLINDNESS);
            if (player.tickCount % 60 == 0) {
                AABB scan = player.getBoundingBox().inflate(18.0);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, scan,
                        ent -> ent.isAlive() && (ent instanceof Enemy || ent instanceof MimicEntity))) {
                    e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, true, false, false));
                }
                sl.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.1, player.getZ(),
                        2, 0.35, 0.25, 0.35, 0.01);
            }
        }

        // 2. Stoneheart Amulet (Chest Pocket): +4 Armor & +30% Knockback Resistance
        boolean stone = worn(player, ModRegistry.STONEHEART_AMULET.get());
        syncModifier(player, Attributes.ARMOR, STONE_ARMOR_ID, 4.0, AttributeModifier.Operation.ADD_VALUE, stone);
        syncModifier(player, Attributes.KNOCKBACK_RESISTANCE, STONE_KB_ID, 0.30, AttributeModifier.Operation.ADD_VALUE, stone);

        // 3. Ember Heart (Chest Pocket): instant extinguish
        if (worn(player, ModRegistry.EMBER_HEART.get()) && player.isOnFire()) {
            player.clearFire();
        }

        // 4. Miner Sigil (Hands): +35% mining speed & +1.0 block reach
        boolean miner = worn(player, ModRegistry.MINER_SIGIL.get());
        syncModifier(player, Attributes.BLOCK_BREAK_SPEED, MINER_SPEED_ID, 0.35, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, miner);
        syncModifier(player, Attributes.BLOCK_INTERACTION_RANGE, MINER_REACH_ID, 1.0, AttributeModifier.Operation.ADD_VALUE, miner);

        // 5. Wayfarer Charm (Charm): +15% speed, +0.5 step assist, golden sprint dust
        boolean wayfarer = worn(player, ModRegistry.WAYFARER_CHARM.get());
        syncModifier(player, Attributes.MOVEMENT_SPEED, WAYFARER_SPEED_ID, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, wayfarer);
        syncModifier(player, Attributes.STEP_HEIGHT, WAYFARER_STEP_ID, 0.5, AttributeModifier.Operation.ADD_VALUE, wayfarer);
        if (wayfarer && player.isSprinting() && player.onGround() && player.tickCount % 20 == 0) {
            if (player.getFoodData().getSaturationLevel() < 6.0F) {
                player.getFoodData().setSaturation(player.getFoodData().getSaturationLevel() + 0.25F);
            }
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 0.1, player.getZ(),
                    1, 0.2, 0.05, 0.2, 0.0);
        }
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel sl = player.serverLevel();

        // Ember Heart: complete fire & lava immunity without potion icons
        if (event.getSource().is(DamageTypeTags.IS_FIRE) && worn(player, ModRegistry.EMBER_HEART.get())) {
            player.clearFire();
            event.setCanceled(true);
            return;
        }

        // Stoneheart Amulet: active Stone Shell reduces incoming damage by 35%
        long now = sl.getGameTime();
        if (now <= player.getPersistentData().getLong(STONE_SHELL_UNTIL) && worn(player, ModRegistry.STONEHEART_AMULET.get())) {
            event.setAmount(event.getAmount() * 0.65F);
            sl.playSound(null, player.blockPosition(), SoundEvents.DEEPSLATE_HIT, SoundSource.PLAYERS, 0.5F, 0.8F);
        }
    }

    public static void onDamagePost(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) return;
        ServerLevel sl = (ServerLevel) victim.level();

        // Victim effects
        if (victim instanceof ServerPlayer player) {
            // Ember Heart: ignite melee attackers
            if (event.getSource().getDirectEntity() instanceof LivingEntity attacker && worn(player, ModRegistry.EMBER_HEART.get())) {
                attacker.igniteForSeconds(4.0F);
                sl.sendParticles(ParticleTypes.FLAME, attacker.getX(), attacker.getY() + 1.0, attacker.getZ(), 8, 0.3, 0.4, 0.3, 0.05);
            }
            // Stoneheart Amulet: Stone Shell emergency proc below 30% HP (45s cooldown)
            long now = sl.getGameTime();
            if (player.isAlive() && player.getHealth() <= player.getMaxHealth() * 0.30F
                    && now >= player.getPersistentData().getLong(STONE_SHELL_CD)
                    && worn(player, ModRegistry.STONEHEART_AMULET.get())) {
                player.getPersistentData().putLong(STONE_SHELL_CD, now + 900);
                player.getPersistentData().putLong(STONE_SHELL_UNTIL, now + 120);
                player.setAbsorptionAmount(Math.max(player.getAbsorptionAmount(), 6.0F));
                sl.playSound(null, player.blockPosition(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, 0.9F, 0.7F);
                sl.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.5, 0.6, 0.5, 0.1);
            }
        }

        // Attacker effects: Ember Heart 30% flame burst (+3 bonus fire damage)
        if (event.getSource().getEntity() instanceof ServerPlayer attacker
                && event.getSource().getDirectEntity() == attacker
                && victim != attacker && victim.isAlive()
                && worn(attacker, ModRegistry.EMBER_HEART.get())
                && sl.random.nextFloat() < 0.30F) {
            victim.igniteForSeconds(4.0F);
            victim.hurt(sl.damageSources().onFire(), 3.0F);
            sl.sendParticles(ParticleTypes.FLAME, victim.getX(), victim.getY() + 1.0, victim.getZ(), 12, 0.35, 0.4, 0.35, 0.06);
            sl.playSound(null, victim.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.45F, 1.3F);
        }
    }

    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && worn(player, ModRegistry.WAYFARER_CHARM.get())) {
            event.setDamageMultiplier(event.getDamageMultiplier() * 0.5F);
        }
    }

    public static void onXpDrop(LivingExperienceDropEvent event) {
        if (event.getAttackingPlayer() instanceof ServerPlayer player && worn(player, ModRegistry.RELIC_LANTERN.get())) {
            event.setDroppedExperience((int) Math.ceil(event.getDroppedExperience() * 1.25));
        }
    }

    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isCreative()) return;
        if (!worn(player, ModRegistry.MINER_SIGIL.get())) return;
        BlockState state = event.getState();
        if (state.is(Tags.Blocks.ORES) || state.is(BlockTags.COAL_ORES) || state.is(BlockTags.IRON_ORES)
                || state.is(BlockTags.COPPER_ORES) || state.is(BlockTags.GOLD_ORES) || state.is(BlockTags.DIAMOND_ORES)) {
            ServerLevel sl = player.serverLevel();
            if (sl.random.nextFloat() < 0.15F) {
                BlockPos pos = event.getPos();
                List<ItemStack> drops = Block.getDrops(state, sl, pos, sl.getBlockEntity(pos), player, player.getMainHandItem());
                for (ItemStack d : drops) {
                    if (!d.isEmpty()) Block.popResource(sl, pos, d.copyWithCount(1));
                }
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.25, 0.25, 0.25, 0.02);
            }
        }
    }

    private RelicEvents() {}
}
