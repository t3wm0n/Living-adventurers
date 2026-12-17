package dev.livingadventurers.industry;

import dev.livingadventurers.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Centralized industrial soundscape with per-block-instance volume (0..100% set in each machine GUI)
 * multiplied by per-machine-type volume multipliers in Config.
 */
public final class IndustrySounds {
    private static float scale(float base, float blockVol, double configVol) {
        return (float) (base * Math.max(0.0F, blockVol) * Math.max(0.0, configVol));
    }

    // ---- Custom ElevenLabs Fighter-Jet Thruster Engine (Takeoff & Landing one-shots; continuous thrust is looped seamlessly client-side!) ----
    public static void playJetpackTakeoff(ServerLevel sl, BlockPos pos, boolean grav) {
        float m = Config.SOUND_JETPACK.get().floatValue();
        if (m <= 0.005F) return;
        sl.playSound(null, pos, IndustryRegistry.SOUND_JETPACK_TAKEOFF.get(), SoundSource.PLAYERS, 0.46F * m, grav ? 1.14F : 1.00F);
    }

    public static void playJetpackThrust(ServerLevel sl, BlockPos pos, boolean grav) {
        // Handled seamlessly client-side via ClientLoopSounds.JetpackLoopSound (zero stutter!)
    }

    public static void playJetpackHover(ServerLevel sl, BlockPos pos, boolean grav) {
        // Handled seamlessly client-side via ClientLoopSounds.JetpackLoopSound
    }

    public static void playJetpackLanding(ServerLevel sl, BlockPos pos) {
        float m = Config.SOUND_JETPACK.get().floatValue();
        if (m <= 0.005F) return;
        sl.playSound(null, pos, IndustryRegistry.SOUND_JETPACK_LANDING.get(), SoundSource.PLAYERS, 0.40F * m, 1.00F);
    }

    // ---- Custom ElevenLabs Void Drill (idle & active loops are seamless client-side; subtle finish crunch on block break) ----
    public static void playDrillIdle(ServerLevel sl, BlockPos pos, int mode) {
        // Handled seamlessly client-side via ClientLoopSounds.DrillIdleLoopSound
    }

    public static void playDrillMine(ServerLevel sl, BlockPos pos, int mode) {
        // Handled strictly by singleton player-attached ClientLoopSounds.DrillMineLoopSound (zero block-pinned echo or doubling!)
    }

    // ---- Portals ----
    public static void playPortalShot(ServerLevel sl, BlockPos pos, boolean isAnchor) {
        float m = Config.SOUND_PORTAL.get().floatValue();
        if (m <= 0.005F) return;
        sl.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.72F * m, isAnchor ? 0.75F : 1.45F);
        sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.60F * m, isAnchor ? 0.9F : 1.6F);
    }

    public static void playPortalHum(ServerLevel sl, BlockPos pos) {
        float m = Config.SOUND_PORTAL.get().floatValue();
        if (m <= 0.005F) return;
        sl.playSound(null, pos, SoundEvents.PORTAL_AMBIENT, SoundSource.AMBIENT, 0.24F * m, 1.35F);
    }

    public static void playPortalWarp(ServerLevel sl, BlockPos pos) {
        float m = Config.SOUND_PORTAL.get().floatValue();
        if (m <= 0.005F) return;
        sl.playSound(null, pos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.90F * m, 1.15F);
        sl.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.32F * m, 1.65F);
    }

    // ---- Thermal Turbine Spinning Rotors (soft aerodynamic big-blade air sweep, zero harsh wind or metal) ----
    public static void playTurbineRotor(ServerLevel sl, BlockPos pos, float speedFrac, float blockVol) {
        float v = scale(1.0F, blockVol, Config.SOUND_TURBINE.get());
        if (v <= 0.005F) return;
        float clamped = Math.max(0.1F, Math.min(1.0F, speedFrac));
        sl.playSound(null, pos, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.BLOCKS, 0.15F * v, 1.05F + clamped * 0.45F);
        sl.playSound(null, pos, SoundEvents.PHANTOM_FLAP, SoundSource.BLOCKS, 0.20F * v, 0.60F + clamped * 0.35F);
    }

    // ---- Core Furnace Multi-Stage Temperature Audio (smolder / normal / high-temp forge / plasma roar) ----
    public static void playFurnaceSmolder(ServerLevel sl, BlockPos pos, float blockVol) {
        float v = scale(1.0F, blockVol, Config.SOUND_FURNACE.get());
        if (v <= 0.005F) return;
        sl.playSound(null, pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.35F * v, 0.72F);
    }

    public static void playFurnaceBurn(ServerLevel sl, BlockPos pos, float tempC, float blockVol) {
        float v = scale(1.0F, blockVol, Config.SOUND_FURNACE.get());
        if (v <= 0.005F) return;
        if (tempC >= 2500.0F) {
            // Ultra-high plasma superheat roar
            sl.playSound(null, pos, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.65F * v, 1.35F);
            sl.playSound(null, pos, SoundEvents.LAVA_AMBIENT, SoundSource.BLOCKS, 0.40F * v, 1.25F);
            sl.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.20F * v, 0.68F);
        } else if (tempC >= 1200.0F) {
            // High-temp blast forge roar
            sl.playSound(null, pos, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.55F * v, 1.05F);
            sl.playSound(null, pos, SoundEvents.LAVA_AMBIENT, SoundSource.BLOCKS, 0.28F * v, 0.90F);
        } else {
            // Standard warm hearth burn
            sl.playSound(null, pos, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.48F * v, 0.92F);
        }
    }

    // ---- Stage 2-4 Industrial Machines (with per-block volume!) ----
    public static void playInductionMillHum(ServerLevel sl, BlockPos pos, float blockVol) {
        float v = scale(1.0F, blockVol, Config.SOUND_INDUCTION_MILL.get());
        if (v <= 0.005F) return;
        sl.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.16F * v, 1.45F);
        sl.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.18F * v, 1.15F);
    }

    public static void playFragmentatorWork(ServerLevel sl, BlockPos pos, float blockVol) {
        float v = scale(1.0F, blockVol, Config.SOUND_FRAGMENTATOR.get());
        if (v <= 0.005F) return;
        sl.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.30F * v, 0.78F);
        sl.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.14F * v, 0.90F);
    }

    public static void playPolymerizerWork(ServerLevel sl, BlockPos pos, float blockVol) {
        float v = scale(1.0F, blockVol, Config.SOUND_POLYMERIZER.get());
        if (v <= 0.005F) return;
        sl.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.32F * v, 1.35F);
        sl.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.14F * v, 1.75F);
    }

    public static void playAssemblerPrint(ServerLevel sl, BlockPos pos, boolean replication, float blockVol) {
        float v = scale(1.0F, blockVol, Config.SOUND_ASSEMBLER.get());
        if (v <= 0.005F) return;
        sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.22F * v, replication ? 0.85F : 1.65F);
        sl.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.14F * v, replication ? 1.25F : 1.55F);
    }

    public static void playReactorHum(ServerLevel sl, BlockPos pos, float instabilityFrac, float blockVol) {
        float v = scale(1.0F, blockVol, Config.SOUND_REACTOR.get());
        if (v <= 0.005F) return;
        sl.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.38F * v, 0.65F + instabilityFrac * 0.75F);
    }

    public static void playPressHeartbeat(ServerLevel sl, BlockPos pos, float pitch, float blockVol) {
        float v = scale(1.0F, blockVol, Config.SOUND_PRESS.get());
        if (v <= 0.005F) return;
        sl.playSound(null, pos, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 1.25F * v, pitch);
    }

    public static void playExcavatorDig(ServerLevel sl, BlockPos pos, float blockVol) {
        // Handled seamlessly in 3D positional audio client-side via ClientLoopSounds.ExcavatorLoopSound!
    }

    public static void playChargingPad(ServerLevel sl, BlockPos pos) {
        float v = Config.SOUND_CHARGING_PAD.get().floatValue();
        if (v <= 0.005F) return;
        sl.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.25F * v, 1.75F);
    }

    public static void playGeneratorHum(ServerLevel sl, BlockPos pos, float pitch, float blockVol) {
        float v = scale(1.0F, blockVol, Config.SOUND_GENERATORS.get());
        if (v <= 0.005F) return;
        sl.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.14F * v, pitch);
    }

    private IndustrySounds() {}
}
