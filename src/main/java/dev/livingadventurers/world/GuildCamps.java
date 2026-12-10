package dev.livingadventurers.world;

import dev.livingadventurers.Config;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.entity.AdventurerSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Plants one or two novice camps around a freshly generated guild. */
public final class GuildCamps {
    /** One attempt; returns true when a camp was founded. */
    public static boolean tryPlant(ServerLevel level, BlockPos guild) {
        WorldProgressionData data = WorldProgressionData.get(level);
        double angle = level.random.nextDouble() * Math.PI * 2;
        int distance = 26 + level.random.nextInt(20);
        BlockPos pos = AdventurerSpawner.surface(level, guild.getX() + (int) (Math.cos(angle) * distance),
                guild.getZ() + (int) (Math.sin(angle) * distance));
        if (pos == null || pos.closerThan(guild, 20) || data.bases().stream().anyMatch(b -> b.pos.closerThan(pos, 24))
                || !BaseGenerator.isSuitable(level, pos)) return false;
        data.add(pos, AdventurerRank.E, level.getGameTime());
        return true;
    }

    private GuildCamps() {}
}
