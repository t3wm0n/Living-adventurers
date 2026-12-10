package dev.livingadventurers.compat.mrpg;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.entity.AdventurerEntity;
import dev.livingadventurers.mob.elemental.ElementalBeast;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Reflection bridge to More RPG Library: real Spell Engine spells for mobs, no compile dependency. */
public final class MobSpells {
    private static final String GOAL = "com.mrpg_lib.compat.spell_engine.MobSpellCastGoal";
    private static final String CASTER = "com.mrpg_lib.entity.ISpellCasterEntity";
    private static final String RELATIONS = "net.spell_engine.internals.target.EntityRelations";
    private static final ResourceKey<net.minecraft.core.Registry<Object>> SPELLS =
            ResourceKey.createRegistryKey(ResourceLocation.parse("spell_engine:spell"));

    private static final java.util.Map<Mob, Caster> CASTERS = new java.util.WeakHashMap<>();
    private static int state;
    private static Class<?> casterClass;
    private static Constructor<?> goalCtor;
    private static Method intelligent;

    private MobSpells() {}

    public static synchronized boolean available() {
        if (state == 0) {
            state = -1;
            try {
                if (ModList.get().isLoaded("mrpg_lib") && ModList.get().isLoaded("spell_engine")) {
                    casterClass = Class.forName(CASTER);
                    Class<?> goal = Class.forName(GOAL);
                    goalCtor = goal.getConstructor(casterClass, String.class, List.class);
                    try {
                        intelligent = goal.getMethod("withIntelligentSpellcasting");
                    } catch (NoSuchMethodException ignored) {
                    }
                    registerRelations();
                    state = 1;
                }
            } catch (Throwable t) {
                LivingAdventurers.LOGGER.warn("More RPG Library bridge disabled: {}", t.toString());
            }
        }
        return state == 1;
    }

    /** Adds one library goal per existing spell. Returns how many were added. */
    public static int install(Mob mob, GoalSelector selector, int priority, Collection<String> spells, double power) {
        if (!available() || mob.level().isClientSide) return 0;
        var registry = mob.level().registryAccess().registry(SPELLS).orElse(null);
        if (registry == null) return 0;
        Caster caster = new Caster(mob);
        CASTERS.put(mob, caster);
        List<Object> shared = new ArrayList<>();
        int added = 0;
        for (String id : spells) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl == null || !registry.containsKey(rl)) continue;
            try {
                Object goal = goalCtor.newInstance(caster.proxy, id, shared);
                if (intelligent != null) goal = intelligent.invoke(goal);
                shared.add(goal);
                selector.addGoal(priority, (Goal) goal);
                added++;
            } catch (Throwable t) {
                LivingAdventurers.LOGGER.warn("Spell goal {} failed: {}", id, t.toString());
            }
        }
        if (added > 0) empower(mob, power);
        return added;
    }

    public static boolean isCasting(Mob mob) {
        Caster caster = CASTERS.get(mob);
        return caster != null && mob.tickCount < caster.castEnd;
    }

    public static boolean has(Mob mob, String id) {
        if (!available()) return false;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        var registry = mob.level().registryAccess().registry(SPELLS).orElse(null);
        return rl != null && registry != null && registry.containsKey(rl);
    }

    /** Spell damage scales with school attributes, which mobs lack. */
    private static void empower(Mob mob, double power) {
        ResourceLocation modifierId = ResourceLocation.fromNamespaceAndPath(LivingAdventurers.MOD_ID, "mob_spell_power");
        for (ResourceLocation id : BuiltInRegistries.ATTRIBUTE.keySet()) {
            String ns = id.getNamespace();
            String path = id.getPath();
            if (!(ns.equals("spell_power") || ns.contains("elemental"))) continue;
            if (path.contains("haste") || path.contains("critical") || path.contains("generic") || path.contains("crit")) continue;
            var holder = BuiltInRegistries.ATTRIBUTE.getHolder(id);
            if (holder.isEmpty()) continue;
            AttributeInstance instance = mob.getAttributes().getInstance(holder.get());
            if (instance == null) continue;
            instance.removeModifier(modifierId);
            instance.addPermanentModifier(new AttributeModifier(modifierId, power, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    // ---- caster adapter ----

    private static final class Caster implements InvocationHandler {
        final Mob mob;
        final Object proxy;
        long castEnd;

        Caster(Mob mob) {
            this.mob = mob;
            this.proxy = Proxy.newProxyInstance(casterClass.getClassLoader(), new Class<?>[]{casterClass}, this);
        }

        @Override
        public Object invoke(Object self, Method method, Object[] args) {
            switch (method.getName()) {
                case "startSpellCast" -> castEnd = mob.tickCount + Math.max(1, (Integer) args[0]);
                case "stopSpellCast" -> castEnd = 0;
                case "isMobCasting" -> {
                    return mob.tickCount < castEnd;
                }
                case "asMobEntity" -> {
                    return mob;
                }
                case "hashCode" -> {
                    return System.identityHashCode(self);
                }
                case "equals" -> {
                    return self == args[0];
                }
                case "toString" -> {
                    return "LACaster[" + mob + "]";
                }
                default -> {
                }
            }
            return null;
        }
    }

    // ---- Spell Engine relations: guild members never hit each other or the player ----

    private static void registerRelations() throws Exception {
        Class<?> relations = Class.forName(RELATIONS);
        Class<?> matcher = Class.forName(RELATIONS + "$TeamMatcher");
        Class<?> relation = Class.forName(RELATIONS + "$TeamRelation");
        Constructor<?> make = relation.getConstructor(boolean.class, boolean.class);
        Object ally = make.newInstance(true, false);
        Object foe = make.newInstance(false, false);
        Object proxy = Proxy.newProxyInstance(matcher.getClassLoader(), new Class<?>[]{matcher}, (p, m, a) -> {
            if (!m.getName().equals("getRelation")) return m.getName().equals("hashCode") ? 0 : null;
            Entity attacker = (Entity) a[0];
            Entity target = (Entity) a[1];
            if (attacker instanceof AdventurerEntity adv) {
                if (target instanceof AdventurerEntity) return ally;
                if (target instanceof Player) return adv.getTarget() == target ? foe : ally;
                if (target instanceof ElementalBeast) return foe;
                return null;
            }
            if (attacker instanceof ElementalBeast) {
                if (target instanceof ElementalBeast) return ally;
                if (target instanceof Player || target instanceof AdventurerEntity) return foe;
                if (target instanceof LivingEntity) return null;
            }
            return null;
        });
        relations.getMethod("registerTeamMatcher", String.class, matcher).invoke(null, "livingadventurers", proxy);
    }
}
