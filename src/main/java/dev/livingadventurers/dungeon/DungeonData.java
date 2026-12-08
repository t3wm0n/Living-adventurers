package dev.livingadventurers.dungeon;

import dev.livingadventurers.core.AdventurerRank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Dungeon plots (one per group), where players return to and when they last looted the boss. */
public class DungeonData extends SavedData {
    private static final String NAME = "livingadventurers_dungeon";
    static final int SPACING = 128;
    static final int PER_ROW = 32;

    public static final class Plot {
        public final int index;
        public final String owner;
        public long seed;
        public boolean cleared;
        /** Boss index an active guild contract asks for; applied once at generation. */
        public int forcedBoss = -1;
        public AdventurerRank rank = AdventurerRank.B;

        Plot(int index, String owner) {
            this.index = index;
            this.owner = owner;
        }

        public int ox() {
            return (index % PER_ROW) * SPACING + 64;
        }

        public int oz() {
            return (index / PER_ROW) * SPACING + 64;
        }

        public int boss() {
            if (forcedBoss >= 0) return forcedBoss;
            int[] pool = DungeonManager.bossPool(rank);
            return pool[(int) Math.floorMod(seed >>> 9, (long) pool.length)];
        }

        public int levels() {
            return DungeonRank.levels(rank);
        }

        public boolean contains(BlockPos pos) {
            return pos.getX() >= ox() - 2 && pos.getX() <= ox() + DungeonLayout.WIDTH
                    && pos.getZ() >= oz() - 2 && pos.getZ() <= oz() + DungeonLayout.DEPTH
                    && pos.getY() >= 40 && pos.getY() <= 126;
        }
    }

    public record Return(String dimension, BlockPos pos) {}

    private final List<Plot> plots = new ArrayList<>();
    private final Map<String, Plot> byOwner = new HashMap<>();
    private final Map<UUID, Return> returns = new HashMap<>();
    private final Map<UUID, Long> rewarded = new HashMap<>();

    public static DungeonData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(DungeonData::new, DungeonData::load), NAME);
    }

    public Plot plotFor(String owner) {
        Plot plot = byOwner.get(owner);
        if (plot == null) {
            plot = new Plot(plots.size(), owner);
            plots.add(plot);
            byOwner.put(owner, plot);
        }
        setDirty();
        return plot;
    }

    @Nullable
    public Plot plotAt(BlockPos pos) {
        for (Plot plot : plots) if (plot.contains(pos)) return plot;
        return null;
    }

    public void setReturn(UUID player, Return value) {
        returns.put(player, value);
        setDirty();
    }

    @Nullable
    public Return takeReturn(UUID player) {
        Return value = returns.remove(player);
        if (value != null) setDirty();
        return value;
    }

    public long lastReward(UUID player) {
        return rewarded.getOrDefault(player, Long.MIN_VALUE / 2);
    }

    public void markRewarded(UUID player, long time) {
        rewarded.put(player, time);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Plot plot : plots) {
            CompoundTag p = new CompoundTag();
            p.putString("owner", plot.owner);
            p.putLong("seed", plot.seed);
            p.putBoolean("cleared", plot.cleared);
            p.putString("rank", plot.rank.name());
            list.add(p);
        }
        tag.put("plots", list);
        ListTag back = new ListTag();
        returns.forEach((id, r) -> {
            CompoundTag t = new CompoundTag();
            t.putString("player", id.toString());
            t.putString("dim", r.dimension());
            t.putLong("pos", r.pos().asLong());
            back.add(t);
        });
        tag.put("returns", back);
        ListTag paid = new ListTag();
        rewarded.forEach((id, time) -> {
            CompoundTag t = new CompoundTag();
            t.putString("player", id.toString());
            t.putLong("time", time);
            paid.add(t);
        });
        tag.put("rewarded", paid);
        return tag;
    }

    static DungeonData load(CompoundTag tag, HolderLookup.Provider registries) {
        DungeonData data = new DungeonData();
        for (Tag t : tag.getList("plots", Tag.TAG_COMPOUND)) {
            CompoundTag p = (CompoundTag) t;
            Plot plot = new Plot(data.plots.size(), p.getString("owner"));
            plot.seed = p.getLong("seed");
            plot.cleared = p.getBoolean("cleared");
            plot.rank = AdventurerRank.parse(p.getString("rank"), AdventurerRank.B);
            data.plots.add(plot);
            data.byOwner.put(plot.owner, plot);
        }
        for (Tag t : tag.getList("returns", Tag.TAG_COMPOUND)) {
            CompoundTag r = (CompoundTag) t;
            data.returns.put(UUID.fromString(r.getString("player")), new Return(r.getString("dim"), BlockPos.of(r.getLong("pos"))));
        }
        for (Tag t : tag.getList("rewarded", Tag.TAG_COMPOUND)) {
            CompoundTag r = (CompoundTag) t;
            data.rewarded.put(UUID.fromString(r.getString("player")), r.getLong("time"));
        }
        return data;
    }
}
