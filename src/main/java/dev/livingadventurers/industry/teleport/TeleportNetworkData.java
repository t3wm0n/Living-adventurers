package dev.livingadventurers.industry.teleport;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Persists all placed Teleport Anchors across all dimensions for the Portal Manipulator network. */
public class TeleportNetworkData extends SavedData {
    private static final String NAME = "livingadventurers_teleports";

    public record Entry(BlockPos pos, ResourceLocation dimension, String name) {
        public String key() {
            return dimension + "|" + pos.asLong();
        }
    }

    private final Map<String, Entry> anchors = new LinkedHashMap<>();

    public static TeleportNetworkData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(TeleportNetworkData::new, TeleportNetworkData::load), NAME);
    }

    public void put(BlockPos pos, ResourceLocation dimension, String name) {
        String clean = (name == null || name.isBlank()) ? "Anchor (" + pos.getX() + ", " + pos.getZ() + ")" : name.trim();
        Entry entry = new Entry(pos.immutable(), dimension, clean);
        anchors.put(entry.key(), entry);
        setDirty();
    }

    public void remove(BlockPos pos, ResourceLocation dimension) {
        if (anchors.remove(dimension + "|" + pos.asLong()) != null) {
            setDirty();
        }
    }

    public List<Entry> allSorted() {
        List<Entry> list = new ArrayList<>(anchors.values());
        list.sort(Comparator.comparing(Entry::name, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    public Entry find(BlockPos pos, ResourceLocation dimension) {
        return anchors.get(dimension + "|" + pos.asLong());
    }

    private static TeleportNetworkData load(CompoundTag tag, HolderLookup.Provider registries) {
        TeleportNetworkData data = new TeleportNetworkData();
        ListTag list = tag.getList("Anchors", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            BlockPos pos = BlockPos.of(e.getLong("Pos"));
            ResourceLocation dim = ResourceLocation.parse(e.getString("Dim"));
            String name = e.getString("Name");
            Entry entry = new Entry(pos, dim, name);
            data.anchors.put(entry.key(), entry);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Entry e : anchors.values()) {
            CompoundTag c = new CompoundTag();
            c.putLong("Pos", e.pos().asLong());
            c.putString("Dim", e.dimension().toString());
            c.putString("Name", e.name());
            list.add(c);
        }
        tag.put("Anchors", list);
        return tag;
    }
}
