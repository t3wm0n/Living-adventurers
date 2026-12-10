package dev.livingadventurers.compat.spellengine;

import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.gear.GearScanner;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

import java.util.Set;

/**
 * Soft integration with Spell Engine / RPG Series. No foreign class is referenced: gear is recognised by its
 * spell power attributes, and mages cast a bolt themed after the school of the staff they hold.
 */
public final class SpellEngineCompat {
    public static boolean hasMagicMods() {
        ModList mods = ModList.get();
        return mods.isLoaded("spell_engine") || mods.isLoaded("spell_power") || mods.isLoaded("irons_spellbooks");
    }

    /** @return false if the held item grants no magic school, so the caller should use vanilla magic. */
    public static boolean tryCast(LivingEntity caster, LivingEntity target, AdventurerRank rank) {
        if (!(caster.level() instanceof ServerLevel level)) return false;
        Set<String> schools = GearScanner.schoolsOf(caster.getMainHandItem());
        if (schools.isEmpty()) return false;
        // Multi-school staves pick a school per cast.
        String school = schools.stream().skip(caster.getRandom().nextInt(schools.size())).findFirst().orElse("generic");
        bolt(caster, target, school, 4.0F + rank.ordinal() * 1.5F);
        return true;
    }

    /** A bolt themed after a school: fire, frost/ice, lightning, soul/blood, healing/holy or generic. */
    public static void bolt(LivingEntity caster, LivingEntity target, String school, float damage) {
        if (!(caster.level() instanceof ServerLevel level)) return;
        ParticleOptions particle = switch (school) {
            case "fire" -> ParticleTypes.FLAME;
            case "frost", "ice" -> ParticleTypes.SNOWFLAKE;
            case "healing", "holy" -> ParticleTypes.END_ROD;
            case "lightning" -> ParticleTypes.ELECTRIC_SPARK;
            case "soul", "blood" -> ParticleTypes.SOUL_FIRE_FLAME;
            case "arcane" -> ParticleTypes.REVERSE_PORTAL;
            case "air", "wind" -> ParticleTypes.CLOUD;
            case "water" -> ParticleTypes.SPLASH;
            case "earth" -> new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
            default -> ParticleTypes.WITCH;
        };
        Vec3 from = caster.getEyePosition();
        Vec3 delta = target.getEyePosition().subtract(from);
        for (int i = 1; i <= 16; i++) {
            Vec3 p = from.add(delta.scale(i / 16.0));
            level.sendParticles(particle, p.x, p.y, p.z, 3, 0.08, 0.08, 0.08, 0.01);
        }
        caster.playSound(SoundEvents.EVOKER_CAST_SPELL, 1.0F, 1.2F);
        if (target.hurt(caster.damageSources().indirectMagic(caster, caster), damage)) {
            switch (school) {
                case "fire" -> target.igniteForSeconds(4);
                case "frost", "ice" -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1), caster);
                case "lightning" -> target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0), caster);
                case "soul", "blood" -> target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0), caster);
                case "arcane" -> target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), caster);
                case "air", "wind" -> {
                    target.knockback(0.8, caster.getX() - target.getX(), caster.getZ() - target.getZ());
                    target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 20, 0), caster);
                }
                case "water" -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), caster);
                case "earth" -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2), caster);
                default -> {}
            }
        }
    }

    private SpellEngineCompat() {}
}
