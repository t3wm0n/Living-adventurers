package dev.livingadventurers.world;

import dev.livingadventurers.Config;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.core.RankSettings;
import dev.livingadventurers.entity.AdventurerEntity;
import dev.livingadventurers.entity.AdventurerSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;
import java.util.Optional;

public final class WorldTicker {
    private static final long DAY = 24000L;
    private static final int WATCH_DISTANCE = 32;

    public static void onServerTick(ServerTickEvent.Post event) {
        int tick = event.getServer().getTickCount();
        if (tick % 100 != 0) return;
        ServerLevel level = event.getServer().overworld();
        if (level.players().isEmpty()) return;

        if (Config.BASES.get()) updateBases(level);

        if (tick % (Config.SPAWN_INTERVAL.get() * 20) < 100) {
            ServerPlayer player = level.players().get(level.random.nextInt(level.players().size()));
            if (player.isSpectator()) return;
            if (Config.NATURAL_SPAWN.get() && level.random.nextDouble() < Config.SPAWN_CHANCE.get()) spawnWanderers(level, player);
            if (Config.BASES.get() && level.random.nextInt(3) == 0) foundBase(level, player);
        }
    }

    private static void updateBases(ServerLevel level) {
        WorldProgressionData data = WorldProgressionData.get(level);
        long now = level.getGameTime();
        long step = Config.DAYS_PER_RANK.get() * DAY;
        for (WorldProgressionData.Base base : data.bases()) {
            // Time based, so camps advance even while their chunks are unloaded.
            while (now - base.lastUpdateTime >= step) {
                base.lastUpdateTime += step;
                advance(base, level.random);
                data.setDirty();
            }
        }
        for (WorldProgressionData.Base base : data.bases()) {
            int target = base.targetStage();
            if (!level.isPositionEntityTicking(base.pos) || !BaseGenerator.isAreaLoaded(level, base.pos, base.builtStage < target ? target : 1)) continue;
            if (base.builtStage < target) {
                boolean watched = level.players().stream().anyMatch(p -> p.blockPosition().closerThan(base.pos, WATCH_DISTANCE));
                if (base.builtStage > 0 && watched) continue;
                base.chest = BaseGenerator.build(level, base.pos, target, base.id.getLeastSignificantBits(), base.rank);
                base.builtStage = target;
                data.setDirty();
            }
            if (base.residentStage < base.builtStage) {
                populate(level, base);
                base.residentStage = base.builtStage;
                data.setDirty();
            }
        }
    }

    private static void advance(WorldProgressionData.Base base, RandomSource random) {
        if (!base.rank.atLeast(AdventurerRank.S) || random.nextDouble() < Config.ELITE_BASE_CHANCE.get()) {
            base.rank = base.rank.next();
        }
    }

    /** First visit spawns the residents; each later stage brings one recruit if there is room. */
    private static void populate(ServerLevel level, WorldProgressionData.Base base) {
        int residents = level.getEntitiesOfClass(AdventurerEntity.class, new AABB(base.pos).inflate(48),
                a -> a.data().baseId().filter(base.id::equals).isPresent()).size();
        int wanted = base.residentStage == 0 ? Math.max(1, RankSettings.get(base.rank).rollGroupSize(level.random))
                : residents < 4 ? 1 : 0;
        if (wanted > 0) {
            AdventurerSpawner.spawnGroup(level, base.pos.offset(1, 0, 1), base.rank, wanted, Optional.of(base.id));
        }
    }

    private static void spawnWanderers(ServerLevel level, ServerPlayer player) {
        List<AdventurerEntity> nearby = level.getEntitiesOfClass(AdventurerEntity.class, player.getBoundingBox().inflate(128));
        if (nearby.size() >= Config.NEARBY_CAP.get()) return;
        BlockPos pos = randomSurface(level, player, 32, 64);
        if (pos == null) return;
        AdventurerRank rank = RankSettings.roll(level.random);
        AdventurerSpawner.spawnGroup(level, pos, rank, RankSettings.get(rank).rollGroupSize(level.random), Optional.empty());
    }

    private static void foundBase(ServerLevel level, ServerPlayer player) {
        WorldProgressionData data = WorldProgressionData.get(level);
        if (data.bases().size() >= Config.MAX_BASES.get()) return;
        BlockPos pos = randomSurface(level, player, 72, 128);
        if (pos == null || pos.closerThan(level.getSharedSpawnPos(), 96)
                || data.bases().stream().anyMatch(b -> b.pos.closerThan(pos, 256))
                || !BaseGenerator.isSuitable(level, pos)) return;
        data.add(pos, level.random.nextInt(4) == 0 ? AdventurerRank.D : AdventurerRank.E, level.getGameTime());
    }

    private static BlockPos randomSurface(ServerLevel level, ServerPlayer player, int min, int max) {
        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2;
            int distance = min + level.random.nextInt(max - min + 1);
            int x = player.getBlockX() + (int) (Math.cos(angle) * distance);
            int z = player.getBlockZ() + (int) (Math.sin(angle) * distance);
            if (!level.isPositionEntityTicking(new BlockPos(x, player.getBlockY(), z))) continue;
            BlockPos pos = AdventurerSpawner.surface(level, x, z);
            if (pos != null) return pos;
        }
        return null;
    }

    private WorldTicker() {}
}
