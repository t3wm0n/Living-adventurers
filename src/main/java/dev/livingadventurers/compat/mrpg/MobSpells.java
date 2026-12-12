package dev.livingadventurers.compat.mrpg;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.entity.AdventurerEntity;
import dev.livingadventurers.mob.elemental.ElementalBeast;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import javax.annotation.Nullable;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Reflection bridge to More RPG Library: real Spell Engine spells for mobs, no compile dependency. */
public final class MobSpells {
    private static final String GOAL = "com.mrpg_lib.compat.spell_engine.MobSpellCastGoal";
    private static final String CASTER = "com.mrpg_lib.entity.ISpellCasterEntity";
    private static final String RELATIONS = "net.spell_engine.internals.target.EntityRelations";
    private static final String SPELL_REGISTRY_CLASS = "net.spell_engine.api.spell.registry.SpellRegistry";
    private static final int GLOBAL_CAST_COOLDOWN = 30;
    private static final double MAX_CAST_RANGE_SQ = 36.0D * 36.0D;
    private static final double CLOSE_COMBAT_RANGE_SQ = 10.0D * 10.0D;

    private static final java.util.Map<Mob, Caster> CASTERS = new java.util.WeakHashMap<>();
    private static final Set<String> LOGGED_UNKNOWN_METHODS = new HashSet<>();
    private static int state;
    private static String failReason = "uninitialized";
    private static Class<?> casterClass;
    private static Constructor<?> goalCtor;
    private static Method intelligent;
    @Nullable
    private static ResourceKey<Registry<Object>> resolvedSpellKey;

    private MobSpells() {}

    public static String status() {
        available();
        return state == 1 ? "AVAILABLE" : "DISABLED (" + failReason + ")";
    }

    /**
     * Dynamically resolves Spell Engine's spell registry via SpellRegistry.from(...) / SpellRegistry.KEY
     * or by scanning RegistryAccess, so it works regardless of the exact registry key path.
     */
    @SuppressWarnings("unchecked")
    @Nullable
    public static Registry<Object> spellRegistry(@Nullable Level level) {
        if (level == null) return null;
        RegistryAccess access = level.registryAccess();
        if (resolvedSpellKey != null) {
            Registry<Object> cached = access.registry(resolvedSpellKey).orElse(null);
            if (cached != null) return cached;
        }

        try {
            Class<?> sr = Class.forName(SPELL_REGISTRY_CLASS);
            for (Method m : sr.getMethods()) {
                if (!m.getName().equals("from") || m.getParameterCount() != 1) continue;
                Class<?> param = m.getParameterTypes()[0];
                Object res = null;
                if (param.isAssignableFrom(level.getClass())) res = m.invoke(null, level);
                else if (param.isAssignableFrom(access.getClass())) res = m.invoke(null, access);
                if (res instanceof Registry<?> reg) {
                    resolvedSpellKey = (ResourceKey<Registry<Object>>) reg.key();
                    return (Registry<Object>) reg;
                }
            }
            for (Field f : sr.getDeclaredFields()) {
                if (!ResourceKey.class.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
                Object val = f.get(null);
                if (val instanceof ResourceKey<?> rk) {
                    Registry<Object> reg = access.registry((ResourceKey<Registry<Object>>) rk).orElse(null);
                    if (reg != null) {
                        resolvedSpellKey = (ResourceKey<Registry<Object>>) rk;
                        return reg;
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        RegistryAccess.RegistryEntry<?> best = null;
        for (RegistryAccess.RegistryEntry<?> entry : access.registries().toList()) {
            ResourceLocation id = entry.key().location();
            if (id.getNamespace().equals("spell_engine") && id.getPath().contains("spell")) {
                best = entry;
                break;
            }
            if (best == null && (id.getPath().equals("spell") || id.getPath().equals("spells"))) {
                best = entry;
            }
        }
        if (best != null) {
            resolvedSpellKey = (ResourceKey<Registry<Object>>) best.key();
            return (Registry<Object>) best.value();
        }
        return null;
    }

    public static synchronized boolean available() {
        if (state == 0) {
            state = -1;
            ModList mods = ModList.get();
            boolean hasMrpg = mods.isLoaded("mrpg_lib");
            boolean hasSpellEngine = mods.isLoaded("spell_engine");
            if (!hasMrpg || !hasSpellEngine) {
                failReason = "missing mod(s): mrpg_lib=" + hasMrpg + ", spell_engine=" + hasSpellEngine;
                return false;
            }
            try {
                casterClass = Class.forName(CASTER);
                Class<?> goal = Class.forName(GOAL);
                goalCtor = goal.getConstructor(casterClass, String.class, List.class);
                try {
                    intelligent = goal.getMethod("withIntelligentSpellcasting");
                } catch (NoSuchMethodException ignored) {
                }
                try {
                    registerRelations();
                } catch (Throwable t) {
                    LivingAdventurers.LOGGER.warn("Spell Engine team relations bridge disabled: {}", t.toString());
                }
                failReason = "ok";
                state = 1;
            } catch (Throwable t) {
                failReason = t.getClass().getSimpleName() + ": " + t.getMessage();
                LivingAdventurers.LOGGER.warn("More RPG Library bridge disabled: {}", t.toString());
            }
        }
        return state == 1;
    }

    /** Adds one combat-gated library goal per existing spell. Returns how many were added. */
    public static int install(Mob mob, GoalSelector selector, int priority, Collection<String> spells, double power) {
        if (!available() || mob.level().isClientSide) return 0;
        Registry<Object> registry = spellRegistry(mob.level());
        if (registry == null) return 0;
        Caster previous = CASTERS.remove(mob);
        if (previous != null) {
            for (Goal oldGoal : previous.goals) selector.removeGoal(oldGoal);
        }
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
                Goal wrapped = new CombatOnlyGoal(mob, caster, (Goal) goal);
                selector.addGoal(priority, wrapped);
                caster.goals.add(wrapped);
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
        Registry<Object> registry = spellRegistry(mob.level());
        return rl != null && registry != null && registry.containsKey(rl);
    }

    private static boolean inCombat(Mob mob, boolean starting) {
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive() || target.isRemoved()) return false;
        if (target instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        double distSq = mob.distanceToSqr(target);
        if (distSq > MAX_CAST_RANGE_SQ) return false;
        if (mob instanceof AdventurerEntity adv) {
            if (adv.isDrinking() || adv.getTradingPlayer() != null) return false;
            if (starting && distSq > CLOSE_COMBAT_RANGE_SQ && !mob.getSensing().hasLineOfSight(target)) return false;
        }
        return true;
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

    // ---- combat gate wrapper ----

    /** Prevents MobSpellCastGoal from firing out of combat or chaining spells back-to-back with zero delay. */
    private static final class CombatOnlyGoal extends Goal {
        private final Mob mob;
        private final Caster caster;
        private final Goal delegate;
        private boolean active;

        CombatOnlyGoal(Mob mob, Caster caster, Goal delegate) {
            this.mob = mob;
            this.caster = caster;
            this.delegate = delegate;
            EnumSet<Flag> flags = delegate.getFlags();
            if (flags != null && !flags.isEmpty()) setFlags(flags);
        }

        @Override
        public EnumSet<Flag> getFlags() {
            return delegate.getFlags();
        }

        @Override
        public boolean canUse() {
            if (mob.tickCount < caster.nextCastTick || !inCombat(mob, true)) return false;
            return delegate.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            if (!inCombat(mob, false)) return false;
            return delegate.canContinueToUse();
        }

        @Override
        public boolean isInterruptable() {
            return delegate.isInterruptable();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return delegate.requiresUpdateEveryTick();
        }

        @Override
        public void start() {
            active = true;
            delegate.start();
        }

        @Override
        public void tick() {
            delegate.tick();
        }

        @Override
        public void stop() {
            delegate.stop();
            if (active) {
                active = false;
                caster.castEnd = 0;
                caster.nextCastTick = mob.tickCount + GLOBAL_CAST_COOLDOWN;
            }
        }
    }

    // ---- caster adapter ----

    private static final class Caster implements InvocationHandler {
        final Mob mob;
        final Object proxy;
        final List<Goal> goals = new ArrayList<>();
        long castEnd;
        long nextCastTick;

        Caster(Mob mob) {
            this.mob = mob;
            this.proxy = Proxy.newProxyInstance(casterClass.getClassLoader(), new Class<?>[]{casterClass}, this);
        }

        @Override
        public Object invoke(Object self, Method method, Object[] args) {
            switch (method.getName()) {
                case "startSpellCast" -> {
                    int dur = args != null && args.length > 0 && args[0] instanceof Integer i ? i : 20;
                    castEnd = mob.tickCount + Math.max(1, dur);
                }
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
                    if (LOGGED_UNKNOWN_METHODS.add(method.toString())) {
                        LivingAdventurers.LOGGER.debug("Unhandled ISpellCasterEntity method called: {} args={}",
                                method, Arrays.toString(args));
                    }
                    Class<?> ret = method.getReturnType();
                    if (ret == boolean.class) return false;
                    if (ret == int.class) return 0;
                    if (ret == long.class) return 0L;
                    if (ret == float.class) return 0.0F;
                    if (ret == double.class) return 0.0D;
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
