package dev.livingadventurers.explore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Rumored stashes. A cache is placed in the world only once a player with its rumor comes near. */
public class CacheData extends SavedData {
    private static final String NAME = "livingadventurers_caches";

    public static final class Cache {
        public final UUID id;
        public BlockPos pos;
        public final int tier;
        public boolean built;

        Cache(UUID id, BlockPos pos, int tier, boolean built) {
            this.id = id;
            this.pos = pos;
            this.tier = tier;
            this.built = built;
        }
    }

    private final Map<UUID, Cache> caches = new LinkedHashMap<>();

    public static CacheData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(CacheData::new, CacheData::load), NAME);
    }

    public Cache create(BlockPos column, int tier) {
        Cache cache = new Cache(UUID.randomUUID(), column, tier, false);
        caches.put(cache.id, cache);
        setDirty();
        return cache;
    }

    @Nullable
    public Cache get(UUID id) {
        return caches.get(id);
    }

    @Nullable
    public Cache atBlock(BlockPos pos) {
        for (Cache cache : caches.values()) {
            if (cache.built && cache.pos.equals(pos)) return cache;
        }
        return null;
    }

    public void remove(UUID id) {
        if (caches.remove(id) != null) setDirty();
    }

    public void touch() {
        setDirty();
    }

    private static CacheData load(CompoundTag tag, HolderLookup.Provider registries) {
        CacheData data = new CacheData();
        for (Tag entry : tag.getList("caches", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) entry;
            Cache cache = new Cache(c.getUUID("id"), new BlockPos(c.getInt("x"), c.getInt("y"), c.getInt("z")),
                    c.getInt("tier"), c.getBoolean("built"));
            data.caches.put(cache.id, cache);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Cache cache : new ArrayList<>(caches.values())) {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", cache.id);
            c.putInt("x", cache.pos.getX());
            c.putInt("y", cache.pos.getY());
            c.putInt("z", cache.pos.getZ());
            c.putInt("tier", cache.tier);
            c.putBoolean("built", cache.built);
            list.add(c);
        }
        tag.put("caches", list);
        return tag;
    }
}
