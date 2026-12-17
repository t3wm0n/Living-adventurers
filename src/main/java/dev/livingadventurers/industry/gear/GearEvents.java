package dev.livingadventurers.industry.gear;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.IndustrySounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles:
 * - Singularity Grav-Jetpack (Chestplate OR Curios back): true Creative-style flight + Dash + jet engine audio
 * - Hunter Jetpack (Chestplate OR Curios back): thrust flight + Hover + Dash + jet engine audio (takeoff/flight/landing)
 * - Hunter Exosuit (NO built-in jetpack; pairs cleanly with Jetpacks in Curios back slot!):
 *   native underwater air, thermal fire/lava shield, +35% speed, high jump, step assist, & 4/4 RF Energy Shield.
 */
public final class GearEvents {
    private static final ResourceLocation EXO_SPEED_ID = LivingAdventurers.id("exo_legs_speed");
    private static final ResourceLocation EXO_STEP_ID = LivingAdventurers.id("exo_boots_step");
    private static final String GRAV_FLIGHT_TAG = "la_grav_flight";

    private static final int SHIELD_RF_PER_HP = 1_500;
    private static final int FIRE_SHIELD_RF = 500;
    private static final int DASH_RF = 2_500;
    private static final int DASH_COOLDOWN_TICKS = 40;

    private static final Map<UUID, Boolean> THRUSTING = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> WAS_AIRBORNE_JET = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> DASH_READY = new ConcurrentHashMap<>();
    private static Method curiosInvM, curiosFindM, slotResultStackM;

    public static ItemStack findCuriosItem(Player player, Item target) {
        if (!ModList.get().isLoaded("curios")) return ItemStack.EMPTY;
        try {
            if (curiosInvM == null) {
                curiosInvM = Class.forName("top.theillusivec4.curios.api.CuriosApi").getMethod("getCuriosInventory", LivingEntity.class);
                curiosFindM = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler").getMethod("findFirstCurio", Item.class);
                slotResultStackM = Class.forName("top.theillusivec4.curios.api.SlotResult").getMethod("stack");
            }
            Optional<?> inv = (Optional<?>) curiosInvM.invoke(null, player);
            if (inv.isEmpty()) return ItemStack.EMPTY;
            Optional<?> found = (Optional<?>) curiosFindM.invoke(inv.get(), target);
            if (found.isPresent()) {
                return (ItemStack) slotResultStackM.invoke(found.get());
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {}
        return ItemStack.EMPTY;
    }

    /** Finds either Singularity Grav-Jetpack or Hunter Jetpack in Curios back slot (used by Induction Charging Pad). */
    public static ItemStack findCuriosJetpack(Player player) {
        ItemStack grav = findCuriosItem(player, IndustryRegistry.SINGULARITY_JETPACK.get());
        if (!grav.isEmpty()) return grav;
        return findCuriosItem(player, IndustryRegistry.HUNTER_JETPACK.get());
    }

    /** Finds equipped Singularity Grav-Jetpack (Chestplate OR Curios back). */
    public static ItemStack findSingularityJetpack(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof SingularityJetpackItem) return chest;
        return findCuriosItem(player, IndustryRegistry.SINGULARITY_JETPACK.get());
    }

    /** Finds equipped Hunter Jetpack (Chestplate OR Curios back; Exosuit Chestplate no longer includes a jetpack). */
    public static ItemStack findHunterJetpack(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof HunterJetpackItem) return chest;
        return findCuriosItem(player, IndustryRegistry.HUNTER_JETPACK.get());
    }

    public static ItemStack findAnyJetpack(Player player) {
        ItemStack grav = findSingularityJetpack(player);
        return !grav.isEmpty() ? grav : findHunterJetpack(player);
    }

    public static boolean hasJetpackEquipped(Player player) {
        return !findAnyJetpack(player).isEmpty();
    }

    public static boolean hasFullExosuit(ServerPlayer player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof HunterExosuitItem
                && player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof HunterExosuitItem
                && player.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof HunterExosuitItem
                && player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof HunterExosuitItem;
    }

    public static void handleJetpackPacket(ServerPlayer player, boolean thrusting, boolean dash, boolean toggleHover) {
        ItemStack pack = findAnyJetpack(player);
        if (pack.isEmpty()) {
            THRUSTING.remove(player.getUUID());
            return;
        }
        boolean grav = pack.getItem() instanceof SingularityJetpackItem;
        boolean prevThrust = THRUSTING.getOrDefault(player.getUUID(), false);
        THRUSTING.put(player.getUUID(), thrusting);

        // Takeoff jet ignition roar on rising edge of Space thrust
        if (!grav && thrusting && !prevThrust && RfItemUtil.getEnergy(pack) >= 120) {
            IndustrySounds.playJetpackTakeoff(player.serverLevel(), player.blockPosition(), false);
        }

        if (toggleHover && !grav) {
            boolean next = !HunterJetpackItem.isHoverEnabled(pack);
            HunterJetpackItem.setHoverEnabled(pack, next);
            player.displayClientMessage(Component.translatable("msg.livingadventurers.jetpack.hover",
                    Component.translatable(next ? "gui.livingadventurers.reactor.btn_on" : "gui.livingadventurers.reactor.btn_off"))
                    .withStyle(next ? ChatFormatting.AQUA : ChatFormatting.GRAY), true);
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.6F, next ? 1.4F : 0.9F);
        }

        if (dash) {
            long now = player.serverLevel().getGameTime();
            long readyAt = DASH_READY.getOrDefault(player.getUUID(), 0L);
            if (now >= readyAt && RfItemUtil.consume(pack, DASH_RF)) {
                DASH_READY.put(player.getUUID(), now + DASH_COOLDOWN_TICKS);
                Vec3 look = player.getLookAngle().normalize();
                double power = grav ? 1.95 : 1.40;
                player.setDeltaMovement(look.x * power, Math.max(0.25, look.y * power * 0.75 + 0.15), look.z * power);
                player.hurtMarked = true;
                player.resetFallDistance();
                ServerLevel sl = player.serverLevel();
                IndustrySounds.playJetpackTakeoff(sl, player.blockPosition(), grav);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.0, player.getZ(), 18, 0.35, 0.4, 0.35, 0.15);
                sl.sendParticles(grav ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.SOUL_FIRE_FLAME,
                        player.getX(), player.getY() + 0.8, player.getZ(), 14, 0.25, 0.3, 0.25, 0.08);
            }
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        ServerLevel sl = player.serverLevel();
        UUID uid = player.getUUID();

        // 1A. Singularity Grav-Jetpack (True Creative Flight!)
        ItemStack gravPack = findSingularityJetpack(player);
        boolean canGravFly = !gravPack.isEmpty() && RfItemUtil.getEnergy(gravPack) >= 250;
        boolean hadGravFlight = player.getPersistentData().getBoolean(GRAV_FLIGHT_TAG);

        if (!player.isCreative()) {
            if (canGravFly) {
                if (!player.getAbilities().mayfly) {
                    player.getAbilities().mayfly = true;
                    player.onUpdateAbilities();
                }
                player.getPersistentData().putBoolean(GRAV_FLIGHT_TAG, true);
                if (player.getAbilities().flying) {
                    boolean moving = player.getDeltaMovement().lengthSqr() > 0.004;
                    int cost = moving ? 250 : 40;
                    if (RfItemUtil.consume(gravPack, cost)) {
                        if (!WAS_AIRBORNE_JET.getOrDefault(uid, false)) {
                            IndustrySounds.playJetpackTakeoff(sl, player.blockPosition(), true);
                            WAS_AIRBORNE_JET.put(uid, true);
                        }
                        player.resetFallDistance();
                        if (player.tickCount % 3 == 0) {
                            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 0.2, player.getZ(),
                                    2, 0.18, 0.05, 0.18, 0.03);
                            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 0.15, player.getZ(),
                                    1, 0.15, 0.05, 0.15, 0.02);
                        }
                        if (moving && player.tickCount % 4 == 0) {
                            IndustrySounds.playJetpackThrust(sl, player.blockPosition(), true);
                        } else if (!moving && player.tickCount % 14 == 0) {
                            IndustrySounds.playJetpackHover(sl, player.blockPosition(), true);
                        }
                    } else {
                        player.getAbilities().flying = false;
                        player.getAbilities().mayfly = false;
                        player.onUpdateAbilities();
                        player.getPersistentData().putBoolean(GRAV_FLIGHT_TAG, false);
                    }
                } else if (WAS_AIRBORNE_JET.getOrDefault(uid, false) && player.onGround()) {
                    WAS_AIRBORNE_JET.put(uid, false);
                    IndustrySounds.playJetpackLanding(sl, player.blockPosition());
                }
            } else if (hadGravFlight) {
                player.getAbilities().flying = false;
                player.getAbilities().mayfly = false;
                player.onUpdateAbilities();
                player.getPersistentData().putBoolean(GRAV_FLIGHT_TAG, false);
            }
        }

        // 1B. Standard Hunter Jetpack (Thrust + Hover + Takeoff/Cruise/Landing jet audio)
        ItemStack hunterPack = gravPack.isEmpty() ? findHunterJetpack(player) : ItemStack.EMPTY;
        if (!hunterPack.isEmpty()) {
            boolean thrust = THRUSTING.getOrDefault(uid, false);
            boolean hover = HunterJetpackItem.isHoverEnabled(hunterPack);

            if (thrust && !player.getAbilities().flying) {
                if (RfItemUtil.consume(hunterPack, 120)) {
                    WAS_AIRBORNE_JET.put(uid, true);
                    Vec3 mv = player.getDeltaMovement();
                    double ny = Math.min(0.48, Math.max(mv.y + 0.12, 0.12));
                    player.setDeltaMovement(mv.x, ny, mv.z);
                    player.hurtMarked = true;
                    player.resetFallDistance();
                    if (player.tickCount % 2 == 0) {
                        sl.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.2, player.getZ(),
                                3, 0.18, 0.05, 0.18, 0.03);
                    }
                    if (player.tickCount % 4 == 0) {
                        IndustrySounds.playJetpackThrust(sl, player.blockPosition(), false);
                    }
                }
            } else if (hover && !player.onGround() && !player.isInWater() && !player.getAbilities().flying) {
                if (RfItemUtil.consume(hunterPack, 60)) {
                    WAS_AIRBORNE_JET.put(uid, true);
                    Vec3 mv = player.getDeltaMovement();
                    double ny = player.isShiftKeyDown() ? Math.max(-0.35, mv.y) : Math.max(-0.04, mv.y * 0.65);
                    player.setDeltaMovement(mv.x, ny, mv.z);
                    player.hurtMarked = true;
                    player.resetFallDistance();
                    if (player.tickCount % 4 == 0) {
                        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 0.15, player.getZ(),
                                1, 0.12, 0.04, 0.12, 0.01);
                    }
                    if (player.tickCount % 14 == 0) {
                        IndustrySounds.playJetpackHover(sl, player.blockPosition(), false);
                    }
                }
            } else if (WAS_AIRBORNE_JET.getOrDefault(uid, false) && player.onGround()) {
                WAS_AIRBORNE_JET.put(uid, false);
                IndustrySounds.playJetpackLanding(sl, player.blockPosition());
            }
        } else if (gravPack.isEmpty()) {
            THRUSTING.remove(uid);
            WAS_AIRBORNE_JET.remove(uid);
        }

        // 2. Exosuit Helmet: Native Underwater Air Refill & Darkness/Blindness immunity
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (head.getItem() instanceof HunterExosuitItem && RfItemUtil.getEnergy(head) >= 50) {
            if (player.getAirSupply() < player.getMaxAirSupply() && RfItemUtil.consume(head, 40)) {
                player.setAirSupply(player.getMaxAirSupply());
            }
            if (player.hasEffect(MobEffects.BLINDNESS)) player.removeEffect(MobEffects.BLINDNESS);
            if (player.hasEffect(MobEffects.DARKNESS)) player.removeEffect(MobEffects.DARKNESS);
        }

        // 3. Exosuit Chestplate: Native Fire Extinguish
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof HunterExosuitItem && player.isOnFire() && RfItemUtil.consume(chest, 100)) {
            player.clearFire();
        }

        // 4. Exosuit Leggings: +35% Speed (AttributeModifier)
        ItemStack legs = player.getItemBySlot(EquipmentSlot.LEGS);
        AttributeInstance speedAttr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        boolean legsPowered = legs.getItem() instanceof HunterExosuitItem && RfItemUtil.getEnergy(legs) >= 20;
        if (speedAttr != null) {
            if (legsPowered) {
                if (!speedAttr.hasModifier(EXO_SPEED_ID)) {
                    speedAttr.addTransientModifier(new AttributeModifier(EXO_SPEED_ID, 0.35, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
                if (player.tickCount % 20 == 0 && player.getDeltaMovement().horizontalDistanceSqr() > 0.002) {
                    RfItemUtil.consume(legs, 300);
                }
            } else {
                speedAttr.removeModifier(EXO_SPEED_ID);
            }
        }

        // 5. Exosuit Boots: Step Assist (+0.5 block)
        ItemStack feet = player.getItemBySlot(EquipmentSlot.FEET);
        AttributeInstance stepAttr = player.getAttribute(Attributes.STEP_HEIGHT);
        boolean feetPowered = feet.getItem() instanceof HunterExosuitItem && RfItemUtil.getEnergy(feet) >= 100;
        if (stepAttr != null) {
            if (feetPowered) {
                if (!stepAttr.hasModifier(EXO_STEP_ID)) {
                    stepAttr.addTransientModifier(new AttributeModifier(EXO_STEP_ID, 0.5, AttributeModifier.Operation.ADD_VALUE));
                }
            } else {
                stepAttr.removeModifier(EXO_STEP_ID);
            }
        }
    }

    /** Exosuit Boots: Native High Jump boost. */
    public static void onLivingJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.isShiftKeyDown()) return;
        ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
        if (boots.getItem() instanceof HunterExosuitItem && RfItemUtil.getEnergy(boots) >= 150) {
            Vec3 mv = player.getDeltaMovement();
            player.setDeltaMovement(mv.x, mv.y + 0.22, mv.z);
            if (player instanceof ServerPlayer sp) {
                RfItemUtil.consume(boots, 150);
                sp.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, sp.getX(), sp.getY() + 0.1, sp.getZ(),
                        5, 0.2, 0.05, 0.2, 0.03);
            }
        }
    }

    public static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getDistance() < 3.0F) return;
        ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
        ItemStack pack = findAnyJetpack(player);
        int cost = Math.max(100, (int) (event.getDistance() * 100.0F));
        if ((boots.getItem() instanceof HunterExosuitItem && RfItemUtil.consume(boots, cost))
                || (!pack.isEmpty() && RfItemUtil.consume(pack, cost))) {
            event.setDamageMultiplier(0.0F);
        }
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        ServerLevel sl = player.serverLevel();

        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (event.getSource().is(DamageTypeTags.IS_FIRE) && chest.getItem() instanceof HunterExosuitItem
                && RfItemUtil.consume(chest, FIRE_SHIELD_RF)) {
            player.clearFire();
            event.setCanceled(true);
            return;
        }

        float dmg = event.getAmount();
        if (dmg <= 2.0F || !hasFullExosuit(player)) return;

        float excess = dmg - 2.0F;
        int rfNeeded = Math.max(1, Math.round(excess * SHIELD_RF_PER_HP));

        ItemStack[] pieces = {
                player.getItemBySlot(EquipmentSlot.CHEST),
                player.getItemBySlot(EquipmentSlot.LEGS),
                player.getItemBySlot(EquipmentSlot.HEAD),
                player.getItemBySlot(EquipmentSlot.FEET)
        };
        int totalAvail = 0;
        for (ItemStack s : pieces) totalAvail += RfItemUtil.getEnergy(s);
        if (totalAvail <= 0) return;

        int rfToSpend = Math.min(totalAvail, rfNeeded);
        float absorbed = (float) rfToSpend / SHIELD_RF_PER_HP;
        int rem = rfToSpend;
        for (ItemStack s : pieces) {
            if (rem <= 0) break;
            int has = RfItemUtil.getEnergy(s);
            int take = Math.min(has, rem);
            if (take > 0) {
                RfItemUtil.consume(s, take);
                rem -= take;
            }
        }

        event.setAmount(Math.max(2.0F, dmg - absorbed));
        sl.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.7F, 1.45F);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.1, player.getZ(), 14, 0.45, 0.6, 0.45, 0.08);
    }

    private GearEvents() {}
}
