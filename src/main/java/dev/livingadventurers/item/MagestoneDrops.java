package dev.livingadventurers.item;

import dev.livingadventurers.Config;
import dev.livingadventurers.entity.AdventurerEntity;
import dev.livingadventurers.entity.GuildmasterEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Hostile mobs drop stones by strength. Spawner mobs and mobs nobody hit recently drop none. */
public final class MagestoneDrops {
    private static final String SPAWNER_TAG = "LivingAdventurersSpawner";

    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        MobSpawnType type = event.getSpawnType();
        if (type == MobSpawnType.SPAWNER || type == MobSpawnType.TRIAL_SPAWNER) {
            event.getEntity().getPersistentData().putBoolean(SPAWNER_TAG, true);
        }
    }

    public static double strength(LivingEntity entity) {
        double value = entity.getMaxHealth();
        if (entity.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)) {
            value += 3.0D * entity.getAttributeValue(Attributes.ATTACK_DAMAGE);
        }
        return value;
    }

    public static void onDrops(LivingDropsEvent event) {
        LivingEntity victim = event.getEntity();
        if (!Config.STONES_ENABLED.get() || !(victim.level() instanceof ServerLevel level)) return;
        if (!(victim instanceof Enemy) || victim instanceof AdventurerEntity || victim instanceof GuildmasterEntity) return;
        if (!event.isRecentlyHit() || victim.getPersistentData().getBoolean(SPAWNER_TAG)) return;
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString();
        if (Config.STONE_EXCLUDED.get().contains(id)) return;

        double strength = strength(victim);
        if (strength < Config.STONE_MIN_STRENGTH.get()) return;
        var random = victim.getRandom();
        double base = Config.STONE_CHANCE.get();
        boolean trueTier = strength >= Config.STONE_TRUE_STRENGTH.get();
        boolean pureTier = strength >= Config.STONE_PURE_STRENGTH.get();

        if (trueTier) {
            add(event, victim, Magestone.TRUE.stack(1));
            add(event, victim, Magestone.PURE.stack(1 + random.nextInt(2)));
        } else if (pureTier && random.nextDouble() < Math.min(1.0D, base * 1.6D)) {
            add(event, victim, Magestone.PURE.stack(1));
            add(event, victim, Magestone.COMMON.stack(1 + random.nextInt(3)));
        } else if (random.nextDouble() < base) {
            add(event, victim, Magestone.COMMON.stack(strength >= 40.0D ? 1 + random.nextInt(2) : 1));
        }

        boolean nether = level.dimension() == Level.NETHER;
        if ((nether || victim.getType() == EntityType.WITHER) && strength >= Config.STONE_MIN_STRENGTH.get()) {
            double chance = trueTier ? 1.0D : pureTier ? 0.25D : Config.BLACK_CHANCE.get();
            if (random.nextDouble() < chance) add(event, victim, Magestone.BLACK.stack(1));
        }
    }

    private static void add(LivingDropsEvent event, LivingEntity victim, ItemStack stack) {
        event.getDrops().add(new ItemEntity(victim.level(), victim.getX(), victim.getY(), victim.getZ(), stack));
    }

    private MagestoneDrops() {}
}
