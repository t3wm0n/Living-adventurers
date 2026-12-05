package dev.livingadventurers.guild;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.livingadventurers.core.AdventurerRank;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Loaded from data/<ns>/quests/*.json. Targets are ids or #tags. */
public record QuestDefinition(ResourceLocation id, Type type, AdventurerRank rank, String target, int count,
                              int rewardXp, List<Reward> rewards, List<Stage> stages, boolean exam) {
    public enum Type { KILL, FETCH, ELITE, JOURNEY }

    public enum StageType { REACH, INSPECT, CLUE, RIDDLE, DEFEAT }

    /** One step of a journey. answers are item ids for riddles; target and count are for defeat stages. */
    public record Stage(StageType type, List<String> answers, String target, int count, String riddle) {
        public boolean accepts(ItemStack stack) {
            return !stack.isEmpty() && answers.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        }
    }

    public record Reward(ResourceLocation item, int count) {}

    private static final Map<ResourceLocation, QuestDefinition> ALL = new LinkedHashMap<>();

    public static void reset() {
        ALL.clear();
    }

    public static void read(ResourceLocation id, JsonObject json) {
        List<Reward> rewards = new ArrayList<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "rewards")) {
            JsonObject o = element.getAsJsonObject();
            rewards.add(new Reward(ResourceLocation.parse(GsonHelper.getAsString(o, "item")),
                    GsonHelper.getAsInt(o, "count", 1)));
        }
        Type type = Type.valueOf(GsonHelper.getAsString(json, "type").toUpperCase(Locale.ROOT));
        AdventurerRank rank = AdventurerRank.parse(GsonHelper.getAsString(json, "rank"), AdventurerRank.E);
        int xp = GsonHelper.getAsInt(json, "reward_xp", 0);
        boolean exam = GsonHelper.getAsBoolean(json, "exam", false);
        if (type == Type.JOURNEY) {
            List<Stage> stages = readStages(json);
            if (!stages.isEmpty()) ALL.put(id, new QuestDefinition(id, type, rank, "", stages.size(), xp, List.copyOf(rewards), stages, exam));
            return;
        }
        String target = GsonHelper.getAsString(json, "target");
        ResourceLocation targetId = ResourceLocation.parse(target.startsWith("#") ? target.substring(1) : target);
        // Skip quests that point at content from a mod that is not installed.
        if (!target.startsWith("#") && (type == Type.FETCH
                ? !BuiltInRegistries.ITEM.containsKey(targetId)
                : !BuiltInRegistries.ENTITY_TYPE.containsKey(targetId))) {
            return;
        }
        ALL.put(id, new QuestDefinition(id, type, rank, target, type == Type.ELITE ? 1 : Math.max(1, GsonHelper.getAsInt(json, "count", 1)),
                xp, List.copyOf(rewards), List.of(), exam));
    }

    /** Returns an empty list when a stage needs content that is not installed, so the whole quest is skipped. */
    private static List<Stage> readStages(JsonObject json) {
        List<Stage> stages = new ArrayList<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "stages")) {
            JsonObject o = element.getAsJsonObject();
            StageType stageType = StageType.valueOf(GsonHelper.getAsString(o, "type").toUpperCase(Locale.ROOT));
            List<String> answers = new ArrayList<>();
            if (o.has("answers")) {
                for (JsonElement answer : GsonHelper.getAsJsonArray(o, "answers")) {
                    String item = answer.getAsString();
                    if (BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(item))) answers.add(item);
                }
            }
            String target = GsonHelper.getAsString(o, "target", "");
            if (stageType == StageType.DEFEAT && !BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse(target))) {
                return List.of();
            }
            if (stageType == StageType.RIDDLE && answers.isEmpty()) return List.of();
            stages.add(new Stage(stageType, List.copyOf(answers), target, Math.max(1, GsonHelper.getAsInt(o, "count", 1)),
                    GsonHelper.getAsString(o, "riddle", "")));
        }
        return stages;
    }

    /** The exam that lifts a player out of the given rank. */
    @Nullable
    public static QuestDefinition examFor(AdventurerRank rank) {
        return ALL.values().stream().filter(d -> d.exam && d.rank == rank).findFirst().orElse(null);
    }

    @Nullable
    public static QuestDefinition get(ResourceLocation id) {
        return ALL.get(id);
    }

    public static Collection<QuestDefinition> all() {
        return ALL.values();
    }

    private ResourceLocation targetId() {
        return ResourceLocation.parse(target.startsWith("#") ? target.substring(1) : target);
    }

    public boolean matches(EntityType<?> type) {
        return target.startsWith("#") ? type.is(TagKey.create(Registries.ENTITY_TYPE, targetId()))
                : BuiltInRegistries.ENTITY_TYPE.getKey(type).equals(targetId());
    }

    public boolean matches(ItemStack stack) {
        return target.startsWith("#") ? stack.is(TagKey.create(Registries.ITEM, targetId()))
                : BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(targetId());
    }

    private Component targetName() {
        if (target.startsWith("#")) return Component.translatable("target.livingadventurers." + targetId().getPath().replace('/', '.'));
        return type == Type.FETCH ? BuiltInRegistries.ITEM.get(targetId()).getDescription()
                : BuiltInRegistries.ENTITY_TYPE.get(targetId()).getDescription();
    }

    public Component title() {
        if (type == Type.JOURNEY) return Component.translatable("quest.livingadventurers.journey." + id.getPath());
        return Component.translatable("quest.livingadventurers." + type.name().toLowerCase(Locale.ROOT), count, targetName());
    }

    public Component rewardText() {
        MutableComponent text = Component.literal(exam ? "[" + rank.name() + " > " + rank.next().name() + "] "
                : rankLabel() + " +" + rewardXp + " XP | ");
        for (int i = 0; i < rewards.size(); i++) {
            Reward reward = rewards.get(i);
            if (i > 0) text.append(", ");
            text.append(reward.count() + "x ").append(BuiltInRegistries.ITEM.get(reward.item()).getDescription());
        }
        return text;
    }

    private String rankLabel() {
        return "[" + rank.name() + "]";
    }
}
