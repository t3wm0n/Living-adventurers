package dev.livingadventurers.world;

import dev.livingadventurers.core.AdventurerRank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;

public class WorldProgressionData extends SavedData {
    private static final String NAME = "livingadventurers_progression";

    public static class Base {
        public final UUID id;
        public final BlockPos pos;
        public AdventurerRank rank;
        /** 0 until blocks are placed; lags behind the target stage while the area is unloaded or watched. */
        public int builtStage;
        public int residentStage;
        public long lastUpdateTime;
        public BlockPos chest;
        public final Set<UUID> thieves = new HashSet<>();

        Base(UUID id, BlockPos pos, AdventurerRank rank, long time) {
            this.id = id;
            this.pos = pos;
            this.rank = rank;
            this.lastUpdateTime = time;
        }

        public int targetStage() {
            return rank.atLeast(AdventurerRank.A) ? 3 : rank.atLeast(AdventurerRank.C) ? 2 : 1;
        }
    }

    private final List<Base> bases = new ArrayList<>();

    public static WorldProgressionData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(WorldProgressionData::new, WorldProgressionData::load), NAME);
    }

    public List<Base> bases() {
        return bases;
    }

    public Optional<Base> find(UUID id) {
        return bases.stream().filter(b -> b.id.equals(id)).findFirst();
    }

    public Base add(BlockPos pos, AdventurerRank rank, long time) {
        Base base = new Base(UUID.randomUUID(), pos.immutable(), rank, time);
        bases.add(base);
        setDirty();
        return base;
    }

    private static WorldProgressionData load(CompoundTag tag, HolderLookup.Provider registries) {
        WorldProgressionData data = new WorldProgressionData();
        ListTag list = tag.getList("Bases", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            Base base = new Base(entry.getUUID("Id"), BlockPos.of(entry.getLong("Pos")),
                    AdventurerRank.parse(entry.getString("Rank"), AdventurerRank.E), entry.getLong("LastUpdate"));
            base.builtStage = entry.getInt("BuiltStage");
            base.residentStage = entry.getInt("ResidentStage");
            if (entry.contains("Chest")) base.chest = BlockPos.of(entry.getLong("Chest"));
            for (Tag thief : entry.getList("Thieves", Tag.TAG_INT_ARRAY)) base.thieves.add(net.minecraft.nbt.NbtUtils.loadUUID(thief));
            data.bases.add(base);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Base base : bases) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", base.id);
            entry.putLong("Pos", base.pos.asLong());
            entry.putString("Rank", base.rank.name());
            entry.putLong("LastUpdate", base.lastUpdateTime);
            entry.putInt("BuiltStage", base.builtStage);
            entry.putInt("ResidentStage", base.residentStage);
            if (base.chest != null) entry.putLong("Chest", base.chest.asLong());
            ListTag thieves = new ListTag();
            for (UUID thief : base.thieves) thieves.add(net.minecraft.nbt.NbtUtils.createUUID(thief));
            entry.put("Thieves", thieves);
            list.add(entry);
        }
        tag.put("Bases", list);
        return tag;
    }
}
