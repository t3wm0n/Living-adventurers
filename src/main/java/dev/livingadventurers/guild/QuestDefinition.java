package dev.livingadventurers.guild;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.dungeon.DungeonData;
import dev.livingadventurers.dungeon.DungeonManager;
import dev.livingadventurers.entity.AdventurerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.enchantment.ItemEnchantments;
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
                              int rewardXp, List<Reward> rewards, List<Stage> stages, boolean exam,
                              List<Objective> objectives, Conditions conditions, List<List<Objective>> variants) {
    public enum Type { KILL, FETCH, ELITE, JOURNEY, CONTRACT }

    public enum ObjType { KILL, FETCH, DUNGEON, EXPLORE, TALK, DUEL, ERRAND, TRADE, CACHE }

    public record Conditions(boolean resetOnDeath, boolean noTotem, boolean solo, boolean oneNight, int timeLimit) {
        public static final Conditions NONE = new Conditions(false, false, false, false, 0);
    }

    /** One part of a contract. Stored objectives keep their counter in 8 bits of the quest progress. */
    public record Objective(ObjType type, List<String> targets, int count, int slot, boolean night, boolean surface,
                            int belowY, int dungeonMin, int dungeonMax, int rankMin, int rankMax,
                            List<String> potions, Map<String, Integer> enchants, int minEnchants, boolean trim,
                            boolean distinct, int each, List<String> bosses, boolean consume) {
        public boolean matches(Entity entity) {
            boolean idOk = false;
            for (String t : targets) {
                if (t.equals("@hostile") ? entity instanceof Enemy
                        : t.startsWith("#") ? entity.getType().is(TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(t.substring(1))))
                        : BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString().equals(t)) {
                    idOk = true;
                    break;
                }
            }
            if (!idOk) return false;
            if (rankMin >= 0 || rankMax != Integer.MAX_VALUE) {
                return entity instanceof AdventurerEntity a && a.rank().ordinal() >= Math.max(0, rankMin) && a.rank().ordinal() <= rankMax;
            }
            return true;
        }

        public boolean matches(ItemStack stack) {
            if (stack.isEmpty()) return false;
            boolean idOk = false;
            for (String t : targets) {
                if (t.startsWith("#") ? stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(t.substring(1))))
                        : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(t)) {
                    idOk = true;
                    break;
                }
            }
            if (!idOk) return false;
            if (!potions.isEmpty()) {
                var contents = stack.get(DataComponents.POTION_CONTENTS);
                if (contents == null || contents.potion().isEmpty()
                        || potions.stream().noneMatch(p -> contents.potion().get().is(ResourceLocation.parse(p)))) return false;
            }
            if (trim && !stack.has(DataComponents.TRIM)) return false;
            if (minEnchants > 0 || !enchants.isEmpty()) {
                ItemEnchantments found = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
                if (found.size() < minEnchants) return false;
                for (Map.Entry<String, Integer> need : enchants.entrySet()) {
                    boolean ok = false;
                    for (var e : found.entrySet()) {
                        if (e.getKey().is(ResourceLocation.parse(need.getKey())) && e.getIntValue() >= need.getValue()) ok = true;
                    }
                    if (!ok) return false;
                }
            }
            return true;
        }

        /** World conditions for kills. */
        public boolean accepts(ServerLevel level, BlockPos pos) {
            if (night && !level.isNight()) return false;
            if (surface && !level.canSeeSky(pos)) return false;
            if (belowY != Integer.MAX_VALUE && pos.getY() >= belowY) return false;
            if (dungeonMin >= 0 || dungeonMax != Integer.MAX_VALUE) {
                if (level.dimension() != DungeonManager.DUNGEON) return false;
                DungeonData.Plot plot = DungeonData.get(level.getServer()).plotAt(pos);
                return plot != null && plot.rank.ordinal() >= Math.max(0, dungeonMin) && plot.rank.ordinal() <= dungeonMax;
            }
            return true;
        }

        public boolean dungeonRankOk(AdventurerRank rank) {
            return rank.ordinal() >= Math.max(0, dungeonMin) && rank.ordinal() <= dungeonMax;
        }
    }

    /** Fixed objectives plus the fetch list this seed picked. */
    public List<Objective> objectives(int seed) {
        if (variants.isEmpty()) return objectives;
        List<Objective> all = new ArrayList<>(objectives);
        all.addAll(variants.get(Math.floorMod(seed, variants.size())));
        return all;
    }

    public int total(int seed) {
        return type == Type.CONTRACT ? objectives(seed).stream().mapToInt(Objective::count).sum() : count;
    }

    public int required(PlayerQuests.Active active) {
        return total(active.seed());
    }

    public Component rewardText(int seed) {
        MutableComponent text = rewardText().copy();
        if (type == Type.CONTRACT && !variants.isEmpty()) {
            text = Component.empty().append(rewardTextBase()).append(" — ").append(Component.translatable("quest.livingadventurers.bring")).append(" ");
            List<Objective> list = variants.get(Math.floorMod(seed, variants.size()));
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) text.append(", ");
                text.append(list.get(i).count() + "x ").append(itemName(list.get(i)));
            }
        }
        return text;
    }

    private static Component itemName(Objective o) {
        MutableComponent name = Component.empty();
        for (int i = 0; i < o.targets().size(); i++) {
            if (i > 0) name.append("/");
            String t = o.targets().get(i);
            name.append(t.startsWith("#") ? Component.literal(t.substring(t.indexOf(':') + 1))
                    : BuiltInRegistries.ITEM.get(ResourceLocation.parse(t)).getDescription());
        }
        if (!o.potions().isEmpty() && o.targets().size() == 1) {
            ResourceLocation item = ResourceLocation.parse(o.targets().get(0));
            return Component.translatable("item." + item.getNamespace() + "." + item.getPath() + ".effect."
                    + ResourceLocation.parse(o.potions().get(0)).getPath());
        }
        return name;
    }

    public int stored(int packed, Objective o) {
        return (packed >>> (8 * o.slot())) & 0xFF;
    }

    public int withStored(int packed, Objective o, int value) {
        int shift = 8 * o.slot();
        return (packed & ~(0xFF << shift)) | (Math.min(255, Math.max(0, value)) << shift);
    }

    /** Contracts a hired errand-giver can hand out: only plain kills and deliveries. */
    public boolean simple() {
        return type != Type.CONTRACT || (conditions == Conditions.NONE
                && objectives.stream().noneMatch(o -> o.type() == ObjType.DUNGEON || o.type() == ObjType.EXPLORE
                || o.type() == ObjType.TALK || o.type() == ObjType.DUEL || o.type() == ObjType.ERRAND || o.type() == ObjType.TRADE || o.type() == ObjType.CACHE || o.dungeonMin() >= 0 || o.dungeonMax() != Integer.MAX_VALUE));
    }

    public enum StageType { REACH, INSPECT, CLUE, RIDDLE, DEFEAT, SQUAD, ESCORT, DEFEND }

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
            if (!stages.isEmpty()) ALL.put(id, new QuestDefinition(id, type, rank, "", stages.size(), xp, List.copyOf(rewards), stages, exam,
                    List.of(), Conditions.NONE, List.of()));
            return;
        }
        if (type == Type.CONTRACT) {
            readContract(id, json, rank, xp, rewards);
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
                xp, List.copyOf(rewards), List.of(), exam, List.of(), Conditions.NONE, List.of()));
    }

    private static void readContract(ResourceLocation id, JsonObject json, AdventurerRank rank, int xp, List<Reward> rewards) {
        List<Objective> list = new ArrayList<>();
        int slot = 0;
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "objectives")) {
            Objective o = parseObjective(element.getAsJsonObject(), slot);
            if (o == SKIP) continue;
            if (o == null) return;
            if (o.slot() >= 0) slot++;
            if (slot > 4) return;
            list.add(o);
        }
        List<List<Objective>> variants = new ArrayList<>();
        if (json.has("fetch_variants")) {
            for (JsonElement variant : GsonHelper.getAsJsonArray(json, "fetch_variants")) {
                List<Objective> part = new ArrayList<>();
                for (JsonElement element : variant.getAsJsonArray()) {
                    Objective o = parseObjective(element.getAsJsonObject(), -1);
                    if (o != null && o != SKIP) part.add(o);
                }
                if (!part.isEmpty()) variants.add(List.copyOf(part));
            }
        }
        if (list.isEmpty() && variants.isEmpty()) return;
        int total = list.stream().mapToInt(Objective::count).sum();
        if (!variants.isEmpty()) total += variants.get(0).stream().mapToInt(Objective::count).sum();
        JsonObject c = json.has("conditions") ? GsonHelper.getAsJsonObject(json, "conditions") : new JsonObject();
        Conditions conditions = new Conditions(GsonHelper.getAsBoolean(c, "reset_on_death", false),
                GsonHelper.getAsBoolean(c, "no_totem", false), GsonHelper.getAsBoolean(c, "solo", false),
                GsonHelper.getAsBoolean(c, "one_night", false), GsonHelper.getAsInt(c, "time_limit", 0));
        ALL.put(id, new QuestDefinition(id, Type.CONTRACT, rank, "", total, xp, List.copyOf(rewards), List.of(), GsonHelper.getAsBoolean(json, "exam", false),
                List.copyOf(list), conditions, List.copyOf(variants)));
    }

    private static final Objective SKIP = new Objective(ObjType.TALK, List.of(), 1, -1, false, false, Integer.MAX_VALUE, -1,
            Integer.MAX_VALUE, -1, Integer.MAX_VALUE, List.of(), Map.of(), 0, false, false, 1, List.of(), true);

    private static Objective parseObjective(JsonObject o, int slot) {
        ObjType type = ObjType.valueOf(GsonHelper.getAsString(o, "type").toUpperCase(Locale.ROOT));
        List<String> targets = new ArrayList<>();
        if (o.has("targets")) {
            for (JsonElement t : GsonHelper.getAsJsonArray(o, "targets")) {
                String name = t.getAsString();
                boolean special = name.startsWith("#") || name.startsWith("@");
                ResourceLocation key = special ? null : ResourceLocation.parse(name);
                if (special || (type == ObjType.FETCH ? BuiltInRegistries.ITEM.containsKey(key)
                        : BuiltInRegistries.ENTITY_TYPE.containsKey(key))) targets.add(name);
            }
            if (targets.isEmpty()) return null;
        }
        if (o.has("if_magic") && GsonHelper.getAsBoolean(o, "if_magic") != dev.livingadventurers.compat.spellengine.SpellEngineCompat.hasMagicMods()) return SKIP;
        List<String> bosses = new ArrayList<>();
        if (o.has("bosses")) {
            for (JsonElement b : GsonHelper.getAsJsonArray(o, "bosses")) {
                if (BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse(b.getAsString()))) bosses.add(b.getAsString());
            }
        }
        boolean distinct = GsonHelper.getAsBoolean(o, "distinct", false);
        int wanted = Math.max(1, GsonHelper.getAsInt(o, "count", 1));
        if (distinct && type == ObjType.DUNGEON && bosses.isEmpty()) distinct = false;
        if (distinct) wanted = Math.min(wanted, type == ObjType.DUNGEON ? bosses.size() : targets.size());
        boolean stored = type != ObjType.FETCH;
        Map<String, Integer> enchants = new LinkedHashMap<>();
        if (o.has("enchants")) {
            for (var e : GsonHelper.getAsJsonObject(o, "enchants").entrySet()) enchants.put(e.getKey(), e.getValue().getAsInt());
        }
        List<String> potions = new ArrayList<>();
        if (o.has("potions")) for (JsonElement p : GsonHelper.getAsJsonArray(o, "potions")) potions.add(p.getAsString());
        return new Objective(type, List.copyOf(targets), wanted, stored ? slot : -1,
                GsonHelper.getAsBoolean(o, "night", false), GsonHelper.getAsBoolean(o, "surface", false),
                o.has("below_y") ? GsonHelper.getAsInt(o, "below_y") : Integer.MAX_VALUE,
                rankField(o, "dungeon_min", -1), rankField(o, "dungeon_max", Integer.MAX_VALUE),
                rankField(o, "rank_min", -1), rankField(o, "rank_max", Integer.MAX_VALUE),
                List.copyOf(potions), Map.copyOf(enchants), GsonHelper.getAsInt(o, "min_enchants", 0),
                GsonHelper.getAsBoolean(o, "trim", false),
                distinct, Math.max(1, GsonHelper.getAsInt(o, "each", 1)), List.copyOf(bosses),
                GsonHelper.getAsBoolean(o, "consume", true));
    }

    private static int rankField(JsonObject o, String key, int fallback) {
        return o.has(key) ? AdventurerRank.parse(GsonHelper.getAsString(o, key), AdventurerRank.E).ordinal() : fallback;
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
            if ((stageType == StageType.DEFEAT || stageType == StageType.DEFEND) && !BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse(target))) {
                return List.of();
            }
            if (stageType == StageType.RIDDLE && answers.isEmpty()) return List.of();
            stages.add(new Stage(stageType, List.copyOf(answers), target, Math.max(1, GsonHelper.getAsInt(o, "count", 1)),
                    GsonHelper.getAsString(o, "riddle", "")));
        }
        return stages;
    }

    /** The exams that lift a player out of the given rank; the player picks one. */
    public static List<QuestDefinition> examsFor(AdventurerRank rank) {
        return ALL.values().stream().filter(d -> d.exam && d.rank == rank).toList();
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
        if (type == Type.CONTRACT) return Component.translatable("quest.livingadventurers.contract." + id.getPath());
        if (type == Type.JOURNEY) return Component.translatable("quest.livingadventurers.journey." + id.getPath());
        return Component.translatable("quest.livingadventurers." + type.name().toLowerCase(Locale.ROOT), count, targetName());
    }

    private MutableComponent rewardTextBase() {
        MutableComponent text = Component.literal(exam ? "[" + rank.name() + " > " + rank.next().name() + "] "
                : rankLabel() + " +" + rewardXp + " XP | ");
        for (int i = 0; i < rewards.size(); i++) {
            Reward reward = rewards.get(i);
            if (i > 0) text.append(", ");
            text.append(reward.count() + "x ").append(BuiltInRegistries.ITEM.get(reward.item()).getDescription());
        }
        return text;
    }

    public Component rewardText() {
        MutableComponent text = rewardTextBase();
        if (type == Type.CONTRACT && variants.isEmpty()) text.append(" — ").append(Component.translatable("quest.livingadventurers.contract." + id.getPath() + ".desc"));
        if (type == Type.JOURNEY) text.append(" — ").append(Component.translatable("quest.livingadventurers.journey." + id.getPath() + ".desc"));
        return text;
    }

    private String rankLabel() {
        return "[" + rank.name() + "]";
    }
}
