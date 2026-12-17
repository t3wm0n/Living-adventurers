package dev.livingadventurers.industry.energy;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Generates atmospheric & storm energy:
 * - 64 RF/t at Y >= 90 under open sky
 * - 128 RF/t in rain
 * - 256 RF/t in thunderstorm
 * - Captures nearby lightning bolts within 32 blocks for an instant +50,000 RF surge!
 */
public class StormGeneratorBlockEntity extends EnergyMachineBlockEntity {
    public static final int CAPACITY = 100_000;
    public static final int MAX_OUT = 1_000;
    public static final int LIGHTNING_SURGE = 50_000;
    private static final int CAPTURE_RADIUS_SQ = 32 * 32;

    private static final Map<ResourceKey<Level>, Set<BlockPos>> TRACKED = new ConcurrentHashMap<>();

    private final IEnergyStorage extractOnly;
    private boolean registered;

    public StormGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.STORM_GENERATOR_BE.get(), pos, state, CAPACITY, 0, MAX_OUT);
        this.extractOnly = energy.view(false, true);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.storm_generator");
    }

    @Nullable
    @Override
    public IEnergyStorage energyForSide(@Nullable Direction side) {
        return extractOnly;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide()) {
            Set<BlockPos> set = TRACKED.get(level.dimension());
            if (set != null) set.remove(worldPosition);
        }
        registered = false;
    }

    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof LightningBolt bolt) || !(event.getLevel() instanceof ServerLevel sl)) return;
        if (bolt.getPersistentData().getBoolean("LA_Captured")) return;

        Set<BlockPos> candidates = TRACKED.get(sl.dimension());
        if (candidates == null || candidates.isEmpty()) return;

        BlockPos nearest = null;
        double bestDistSq = CAPTURE_RADIUS_SQ;
        for (BlockPos p : Set.copyOf(candidates)) {
            if (!sl.isLoaded(p) || !(sl.getBlockEntity(p) instanceof StormGeneratorBlockEntity)) {
                candidates.remove(p);
                continue;
            }
            if (!sl.canSeeSky(p.above())) continue;
            double dx = bolt.getX() - (p.getX() + 0.5);
            double dz = bolt.getZ() - (p.getZ() + 0.5);
            double dSq = dx * dx + dz * dz;
            if (dSq <= bestDistSq) {
                bestDistSq = dSq;
                nearest = p;
            }
        }
        if (nearest != null && sl.getBlockEntity(nearest) instanceof StormGeneratorBlockEntity gen) {
            bolt.getPersistentData().putBoolean("LA_Captured", true);
            bolt.setVisualOnly(true);
            bolt.moveTo(nearest.getX() + 0.5, nearest.getY() + 1.0, nearest.getZ() + 0.5);
            gen.energy.addEnergyInternal(LIGHTNING_SURGE);
            sl.playSound(null, nearest, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.BLOCKS, 0.9F, 1.25F);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, nearest.getX() + 0.5, nearest.getY() + 1.15, nearest.getZ() + 0.5,
                    24, 0.4, 0.4, 0.4, 0.15);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StormGeneratorBlockEntity be) {
        if (level.isClientSide()) return;
        if (!be.registered) {
            TRACKED.computeIfAbsent(level.dimension(), k -> ConcurrentHashMap.newKeySet()).add(pos.immutable());
            be.registered = true;
        }
        boolean sky = level.dimensionType().hasSkyLight() && level.canSeeSky(pos.above());
        int gen = 0;
        if (!sky) {
            be.statusCode = STATUS_SOLAR_BLOCKED;
        } else if (level.isThundering()) {
            gen = 256;
            be.statusCode = STATUS_STORM_THUNDER;
        } else if (level.isRaining()) {
            gen = 128;
            be.statusCode = STATUS_STORM_RAIN;
        } else if (pos.getY() >= 90) {
            gen = 64;
            be.statusCode = STATUS_STORM_ALTITUDE;
        } else {
            be.statusCode = STATUS_STORM_LOW;
        }
        be.currentRate = gen;
        be.extraInfo = pos.getY();
        if (gen > 0) {
            be.energy.addEnergyInternal(gen);
            if (level.getGameTime() % 36 == 0 && level instanceof net.minecraft.server.level.ServerLevel sl) {
                dev.livingadventurers.industry.IndustrySounds.playGeneratorHum(sl, pos, 1.45F, be.volumeFraction());
            }
            if (level instanceof ServerLevel sl && level.getGameTime() % 12 == 0) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                        gen >= 256 ? 4 : 2, 0.25, 0.15, 0.25, 0.04);
            }
        }
        if (be.energy.getEnergyStored() > 0) {
            EnergyUtil.pushEnergy(level, pos, be.energy, MAX_OUT, d -> true);
        }
    }
}
