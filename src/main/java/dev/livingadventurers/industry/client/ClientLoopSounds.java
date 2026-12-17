package dev.livingadventurers.industry.client;

import dev.livingadventurers.Config;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.excavator.RotaryExcavatorBlockEntity;
import dev.livingadventurers.industry.gear.GearEvents;
import dev.livingadventurers.industry.gear.HunterJetpackItem;
import dev.livingadventurers.industry.gear.RfItemUtil;
import dev.livingadventurers.industry.gear.SingularityJetpackItem;
import dev.livingadventurers.industry.gear.VoidDrillItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages smooth, click-free, looping custom ElevenLabs audio on the client:
 * - Jetpack / Singularity Grav-Jetpack continuous fighter-jet thrust & hover (player-relative, -30% balanced volume)
 * - Void Drill strictly singleton player-relative idle hum & mining loop (zero sound from blocks, zero overlapping!)
 * - Bucket-Wheel Rotary Excavator 3D positional machinery rumble tracking the descending wheel + per-block volume!
 */
public final class ClientLoopSounds {
    private static JetpackLoopSound jetpackSound;
    private static DrillIdleLoopSound drillIdleSound;
    private static DrillMineLoopSound drillMineSound;
    private static int drillMineGraceTicks = 0;
    private static final Map<BlockPos, ExcavatorLoopSound> EXCAVATOR_SOUNDS = new ConcurrentHashMap<>();

    public static void tickClient(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !player.isAlive() || player.isSpectator()) {
            stopPlayerSounds();
            return;
        }

        // 1. Jetpack / Singularity Grav-Jetpack seamless loop
        if (isJetpackActive(mc, player) && Config.SOUND_JETPACK.get() > 0.005) {
            if (jetpackSound == null || jetpackSound.isStopped()) {
                jetpackSound = new JetpackLoopSound(player);
                mc.getSoundManager().play(jetpackSound);
            }
        }

        // 2. Void Drill strictly singleton player-relative idle & active mining loops
        ItemStack drill = findHeldChargedDrill(player);
        boolean holdingDrill = !drill.isEmpty() && Config.SOUND_DRILL.get() > 0.005;
        boolean attackingBlock = holdingDrill && mc.screen == null && (
                (mc.gameMode != null && mc.gameMode.isDestroying())
                || (mc.options.keyAttack.isDown() && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK)
        );
        if (attackingBlock) {
            drillMineGraceTicks = 6; // smooth 0.3s bridge across instant block-to-block mining!
        } else if (drillMineGraceTicks > 0) {
            drillMineGraceTicks--;
        }

        boolean miningWithDrill = holdingDrill && drillMineGraceTicks > 0;
        if (miningWithDrill) {
            if (drillIdleSound != null && !drillIdleSound.isStopped()) {
                drillIdleSound.forceStop();
                drillIdleSound = null;
            }
            if (drillMineSound == null || drillMineSound.isStopped()) {
                drillMineSound = new DrillMineLoopSound(player);
                mc.getSoundManager().play(drillMineSound);
            }
        } else if (holdingDrill) {
            if (drillMineSound != null && !drillMineSound.isStopped()) {
                drillMineSound.forceStop();
                drillMineSound = null;
            }
            if (drillIdleSound == null || drillIdleSound.isStopped()) {
                drillIdleSound = new DrillIdleLoopSound(player);
                mc.getSoundManager().play(drillIdleSound);
            }
        } else {
            drillMineGraceTicks = 0;
            if (drillMineSound != null) { drillMineSound.forceStop(); drillMineSound = null; }
            if (drillIdleSound != null) { drillIdleSound.forceStop(); drillIdleSound = null; }
        }

        EXCAVATOR_SOUNDS.entrySet().removeIf(e -> e.getValue().isStopped());
    }

    /** Called by RotaryExcavatorRenderer whenever a formed excavator is actively digging. */
    public static void ensureExcavatorLoop(RotaryExcavatorBlockEntity be) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !be.clientWorking() || be.volumeFraction() <= 0.005F || Config.SOUND_EXCAVATOR.get() <= 0.005) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        ExcavatorLoopSound cur = EXCAVATOR_SOUNDS.get(pos);
        if (cur == null || cur.isStopped()) {
            ExcavatorLoopSound created = new ExcavatorLoopSound(be);
            EXCAVATOR_SOUNDS.put(pos, created);
            mc.getSoundManager().play(created);
        }
    }

    private static void stopPlayerSounds() {
        drillMineGraceTicks = 0;
        if (jetpackSound != null) { jetpackSound.forceStop(); jetpackSound = null; }
        if (drillIdleSound != null) { drillIdleSound.forceStop(); drillIdleSound = null; }
        if (drillMineSound != null) { drillMineSound.forceStop(); drillMineSound = null; }
    }

    private static boolean isJetpackActive(Minecraft mc, LocalPlayer player) {
        ItemStack pack = GearEvents.findAnyJetpack(player);
        if (pack.isEmpty() || RfItemUtil.getEnergy(pack) < 60) return false;
        if (pack.getItem() instanceof SingularityJetpackItem) {
            return player.getAbilities().flying;
        }
        boolean thrust = mc.options.keyJump.isDown() && !player.isInWater() && !player.getAbilities().flying;
        boolean hover = HunterJetpackItem.isHoverEnabled(pack) && !player.onGround() && !player.isInWater() && !player.getAbilities().flying;
        return thrust || hover;
    }

    private static ItemStack findHeldChargedDrill(LocalPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof VoidDrillItem && RfItemUtil.getEnergy(main) >= 150) return main;
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof VoidDrillItem && RfItemUtil.getEnergy(off) >= 150) return off;
        return ItemStack.EMPTY;
    }

    // ---- 1. Jetpack Loop Sound (player-relative, -30% quieter!) ----
    private static final class JetpackLoopSound extends AbstractTickableSoundInstance {
        private final LocalPlayer player;

        JetpackLoopSound(LocalPlayer player) {
            super(IndustryRegistry.SOUND_JETPACK_THRUST.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.player = player;
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
            this.volume = 0.04F;
            this.pitch = 0.90F;
        }

        void forceStop() { stop(); }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            float cfg = Config.SOUND_JETPACK.get().floatValue();
            if (!player.isAlive() || player.isRemoved() || cfg <= 0.005F || !isJetpackActive(mc, player)) {
                stop();
                return;
            }

            ItemStack pack = GearEvents.findAnyJetpack(player);
            boolean grav = pack.getItem() instanceof SingularityJetpackItem;
            boolean fullThrust = grav
                    ? player.getDeltaMovement().lengthSqr() > 0.006
                    : (mc.options.keyJump.isDown() && !player.isInWater());

            float targetVol = (fullThrust ? 0.45F : 0.19F) * cfg;
            float targetPitch = grav
                    ? (fullThrust ? 1.15F : 0.92F)
                    : (fullThrust ? 1.00F : 0.76F);
            this.volume += (targetVol - this.volume) * 0.25F;
            this.pitch += (targetPitch - this.pitch) * 0.20F;
        }
    }

    // ---- 2. Void Drill Idle Hum Loop (strictly player-relative, never from blocks!) ----
    private static final class DrillIdleLoopSound extends AbstractTickableSoundInstance {
        private final LocalPlayer player;

        DrillIdleLoopSound(LocalPlayer player) {
            super(IndustryRegistry.SOUND_DRILL_IDLE.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.player = player;
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
            this.volume = 0.05F;
            this.pitch = 1.0F;
        }

        void forceStop() { stop(); }

        @Override
        public void tick() {
            float cfg = Config.SOUND_DRILL.get().floatValue();
            ItemStack drill = findHeldChargedDrill(player);
            if (!player.isAlive() || player.isRemoved() || drill.isEmpty() || drillMineGraceTicks > 0 || cfg <= 0.005F) {
                stop();
                return;
            }
            int mode = VoidDrillItem.mode(drill);
            float targetVol = 0.38F * cfg;
            float targetPitch = 1.05F - mode * 0.10F;
            this.volume += (targetVol - this.volume) * 0.25F;
            this.pitch += (targetPitch - this.pitch) * 0.25F;
        }
    }

    // ---- 3. Void Drill Active Mining Loop (strictly singleton & player-relative, zero doubling!) ----
    private static final class DrillMineLoopSound extends AbstractTickableSoundInstance {
        private final LocalPlayer player;

        DrillMineLoopSound(LocalPlayer player) {
            super(IndustryRegistry.SOUND_DRILL_MINE.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.player = player;
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
            this.volume = 0.42F;
            this.pitch = 1.0F;
        }

        void forceStop() { stop(); }

        @Override
        public void tick() {
            float cfg = Config.SOUND_DRILL.get().floatValue();
            ItemStack drill = findHeldChargedDrill(player);
            if (!player.isAlive() || player.isRemoved() || drill.isEmpty() || drillMineGraceTicks <= 0 || cfg <= 0.005F) {
                stop();
                return;
            }
            int mode = VoidDrillItem.mode(drill);
            this.volume = 0.52F * cfg;
            this.pitch = 1.06F - mode * 0.08F;
        }
    }

    // ---- 4. Bucket-Wheel Rotary Excavator 3D Positional Loop ----
    private static final class ExcavatorLoopSound extends AbstractTickableSoundInstance {
        private final RotaryExcavatorBlockEntity be;

        ExcavatorLoopSound(RotaryExcavatorBlockEntity be) {
            super(IndustryRegistry.SOUND_EXCAVATOR_WORK.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.be = be;
            this.looping = true;
            this.delay = 0;
            this.attenuation = Attenuation.LINEAR;
            updatePosAndVolume();
        }

        private void updatePosAndVolume() {
            Direction front = be.facing();
            BlockPos origin = be.getBlockPos();
            this.x = origin.getX() + 0.5 + front.getStepX() * RotaryExcavatorBlockEntity.PIT_CENTER_FORWARD;
            this.y = origin.getY() - be.targetDescentBlocks() + 1.5;
            this.z = origin.getZ() + 0.5 + front.getStepZ() * RotaryExcavatorBlockEntity.PIT_CENTER_FORWARD;
            float cfg = Config.SOUND_EXCAVATOR.get().floatValue();
            float targetVol = 0.85F * be.volumeFraction() * cfg;
            this.volume = Math.max(0.01F, targetVol);
            this.pitch = 0.94F + be.speedAddonCount() * 0.08F;
        }

        @Override
        public void tick() {
            if (be.isRemoved() || be.getLevel() == null || !be.clientWorking()
                    || be.volumeFraction() <= 0.005F || Config.SOUND_EXCAVATOR.get() <= 0.005) {
                stop();
                return;
            }
            updatePosAndVolume();
        }
    }

    private ClientLoopSounds() {}
}
