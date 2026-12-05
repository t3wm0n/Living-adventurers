package dev.livingadventurers.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** data/<ns>/mine_ores/*.json. Depth is measured in blocks below the camp; modded ores can be added by datapack. */
public final class MineOres {
    public record Entry(Block block, Block deepslate, int minDepth, int maxDepth, int weight, int minVein, int maxVein) {}

    private static final List<Entry> ENTRIES = new ArrayList<>();

    public static void reset() {
        ENTRIES.clear();
    }

    public static void read(ResourceLocation id, JsonObject json) {
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "ores")) {
            JsonObject o = element.getAsJsonObject();
            Optional<Block> block = block(GsonHelper.getAsString(o, "block"));
            if (block.isEmpty()) continue;
            Block deepslate = block(GsonHelper.getAsString(o, "deepslate", GsonHelper.getAsString(o, "block")))
                    .orElse(block.get());
            int minVein = Math.max(1, GsonHelper.getAsInt(o, "min_vein", 2));
            ENTRIES.add(new Entry(block.get(), deepslate, GsonHelper.getAsInt(o, "min_depth", 0),
                    GsonHelper.getAsInt(o, "max_depth", 512), Math.max(1, GsonHelper.getAsInt(o, "weight", 1)),
                    minVein, Math.max(minVein, GsonHelper.getAsInt(o, "max_vein", 4))));
        }
    }

    private static Optional<Block> block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id));
    }

    @Nullable
    static Entry roll(int depth, RandomSource random) {
        List<Entry> fitting = ENTRIES.stream().filter(e -> depth >= e.minDepth() && depth <= e.maxDepth()).toList();
        int total = fitting.stream().mapToInt(Entry::weight).sum();
        if (total <= 0) return null;
        int roll = random.nextInt(total);
        for (Entry entry : fitting) {
            roll -= entry.weight();
            if (roll < 0) return entry;
        }
        return null;
    }

    private MineOres() {}
}
