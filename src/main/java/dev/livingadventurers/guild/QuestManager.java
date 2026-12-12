package dev.livingadventurers.guild;

import dev.livingadventurers.Config;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.core.AdventurerData;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.core.RankSettings;
import dev.livingadventurers.entity.AdventurerEntity;
import dev.livingadventurers.entity.AdventurerSpawner;
import dev.livingadventurers.gear.GearScanner;
import dev.livingadventurers.item.Magestone;
import dev.livingadventurers.journal.JournalManager;
import dev.livingadventurers.party.PartyManager;
import dev.livingadventurers.relic.RelicPool;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class QuestManager {
    public static final int BOARD_SIZE = 6;
    private static final int MAX_BOARD = 3;
    private static final int MAX_ERRANDS = 2;
    private static final String ELITE_OWNER = "LivingAdventurersEliteOwner";

    public static PlayerQuests quests(ServerPlayer player) {
        return player.getData(ModRegistry.PLAYER_QUESTS);
    }

    static void save(ServerPlayer player, PlayerQuests quests) {
        player.setData(ModRegistry.PLAYER_QUESTS, quests);
    }

    public static AdventurerData rankData(ServerPlayer player) {
        return player.getData(ModRegistry.ADVENTURER_DATA);
    }

    // ---- guild ----

    public static void join(ServerPlayer player) {
        if (quests(player).member()) return;
        save(player, quests(player).joined());
        player.sendSystemMessage(Component.translatable("guild.livingadventurers.joined", rankData(player).rank().name())
                .withStyle(ChatFormatting.GOLD));
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, player.getSoundSource(), 1.0F, 1.0F);
        if (!JournalManager.hasJournal(player)) {
            give(player, new ItemStack(ModRegistry.JOURNAL.get()));
            player.sendSystemMessage(Component.translatable("guild.livingadventurers.journal_gift"));
        }
    }

    // ---- board ----

    /** Active board contracts first, then today's offers closest to the player's rank. */
    private static List<QuestDefinition> boardDefinitions(ServerPlayer player) {
        List<QuestDefinition> list = new ArrayList<>();
        PlayerQuests quests = quests(player);
        for (PlayerQuests.Active active : quests.active()) {
            QuestDefinition def = QuestDefinition.get(active.quest());
            if (def != null && !def.exam() && active.giver().isEmpty()) list.add(def);
        }
        AdventurerRank rank = rankData(player).rank();
        long day = player.level().getGameTime() / 24000L;
        int salt = PartyManager.boardSalt(player);
        QuestDefinition.all().stream()
                .filter(d -> !d.exam() && rank.atLeast(d.rank()) && !quests.onCooldown(d.id()))
                .filter(d -> quests.active().stream().noneMatch(a -> a.quest().equals(d.id())))
                .sorted(Comparator.<QuestDefinition>comparingInt(d -> -d.rank().ordinal())
                        .thenComparingInt(d -> (d.id().hashCode() ^ Long.hashCode(day * 31) ^ salt) * 0x9E3779B9))
                .limit(Math.max(0, BOARD_SIZE - list.size()))
                .forEach(list::add);
        return list;
    }

    /** The contracts shown both on the board and by the guildmaster. */
    public static List<QuestBoardMenu.Entry> boardEntries(ServerPlayer player) {
        List<QuestBoardMenu.Entry> entries = new ArrayList<>();
        for (QuestDefinition def : boardDefinitions(player)) {
            Optional<PlayerQuests.Active> active = findBoard(player, def.id());
            int state = QuestBoardMenu.AVAILABLE;
            int progress = 0;
            if (active.isPresent()) {
                progress = progress(player, active.get(), def);
                state = progress >= def.required(active.get()) ? QuestBoardMenu.READY
                        : def.type() == QuestDefinition.Type.ELITE ? QuestBoardMenu.HUNT : QuestBoardMenu.IN_PROGRESS;
            }
            int seed = active.map(PlayerQuests.Active::seed).orElseGet(() -> seedFor(player, def.id()));
            entries.add(new QuestBoardMenu.Entry(def.id(), state, progress, def.total(seed), def.title(), def.rewardText(seed)));
        }
        return entries;
    }

    /** Same for one player, quest and game day, so the board preview matches what is accepted. */
    public static int seedFor(ServerPlayer player, ResourceLocation quest) {
        return Math.floorMod(java.util.Objects.hash(player.getUUID(), quest, player.level().getGameTime() / 24000L), 1000);
    }

    public static void openBoard(ServerPlayer player, BlockPos pos) {
        if (!quests(player).member()) {
            player.displayClientMessage(Component.translatable("guild.livingadventurers.not_member"), false);
            return;
        }
        List<QuestBoardMenu.Entry> entries = boardEntries(player);
        AdventurerData data = rankData(player);
        Component header = data.rank() == AdventurerRank.SSS
                ? Component.translatable("gui.livingadventurers.header_prestige", data.rank().name(), data.prestige(),
                        data.xp(), AdventurerData.prestigeCost(data.prestige()))
                : Component.translatable("gui.livingadventurers.header",
                        data.rank().name(), data.xp(), RankSettings.get(data.rank()).xpToNext());
        QuestBoardMenu.BoardState state = new QuestBoardMenu.BoardState(pos, header, entries);
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new QuestBoardMenu(id, state),
                Component.translatable("block.livingadventurers.quest_board")), state::write);
    }

    private static Optional<PlayerQuests.Active> findBoard(ServerPlayer player, ResourceLocation id) {
        return quests(player).active().stream().filter(a -> a.giver().isEmpty() && a.quest().equals(id)).findFirst();
    }

    /** Server-side handling of a GUI button. */
    public static void boardAction(ServerPlayer player, ResourceLocation id, boolean abandon) {
        QuestDefinition def = QuestDefinition.get(id);
        if (def == null || def.exam() || !quests(player).member()) return;
        Optional<PlayerQuests.Active> found = findBoard(player, id);
        if (abandon) {
            found.ifPresent(a -> save(player, quests(player).remove(a, false)));
            return;
        }
        if (found.isEmpty()) {
            if (!rankData(player).rank().atLeast(def.rank()) || quests(player).onCooldown(id)) return;
            if (quests(player).active().stream().filter(a -> a.giver().isEmpty()).count() >= MAX_BOARD) {
                player.sendSystemMessage(Component.translatable("quest.livingadventurers.limit"));
                return;
            }
            clearTracking(player, def);
            boolean sited = def.type() == QuestDefinition.Type.JOURNEY
                    || def.objectives().stream().anyMatch(o -> o.type() == QuestDefinition.ObjType.DUEL);
            save(player, quests(player).add((sited ? JourneyManager.start(player, id)
                    : new PlayerQuests.Active(id, 0, Optional.empty(), Optional.empty())).withSeed(seedFor(player, id))));
            return;
        }
        PlayerQuests.Active active = found.get();
        if (progress(player, active, def) >= def.required(active)) {
            complete(player, active, def, 0);
        } else if (def.type() == QuestDefinition.Type.ELITE) {
            summonElite(player, active, def);
        }
    }

    /** Drops any active quest, board contract or errand, by id. */
    public static void abandonQuest(ServerPlayer player, ResourceLocation quest) {
        quests(player).active().stream().filter(a -> a.quest().equals(quest)).findFirst()
                .ifPresent(a -> save(player, quests(player).remove(a, false)));
    }

    public static int progress(ServerPlayer player, PlayerQuests.Active active, QuestDefinition def) {
        if (def.type() == QuestDefinition.Type.CONTRACT) {
            int sum = 0;
            for (QuestDefinition.Objective o : def.objectives(active.seed())) {
                sum += Math.min(o.count(), o.type() == QuestDefinition.ObjType.FETCH ? fetchProgress(player, o) : def.stored(active.progress(), o));
            }
            return sum;
        }
        if (def.type() != QuestDefinition.Type.FETCH) return Math.min(def.count(), active.progress());
        int found = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (def.matches(stack)) found += stack.getCount();
        }
        return Math.min(def.count(), found);
    }

    private static int countItems(ServerPlayer player, QuestDefinition.Objective o) {
        int found = 0;
        for (ItemStack stack : player.getInventory().items) if (o.matches(stack)) found += stack.getCount();
        return found;
    }

    /** Distinct objectives count the item kinds of which the player holds at least "each". */
    private static int fetchProgress(ServerPlayer player, QuestDefinition.Objective o) {
        if (!o.distinct()) return countItems(player, o);
        java.util.Map<String, Integer> held = new java.util.HashMap<>();
        for (ItemStack stack : player.getInventory().items) {
            if (o.matches(stack)) held.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum);
        }
        return (int) held.values().stream().filter(n -> n >= o.each()).count();
    }

    private static void takeFetch(ServerPlayer player, QuestDefinition.Objective o) {
        if (!o.distinct()) {
            int remaining = o.count();
            for (ItemStack stack : player.getInventory().items) {
                if (remaining > 0 && o.matches(stack)) {
                    int taken = Math.min(remaining, stack.getCount());
                    stack.shrink(taken);
                    remaining -= taken;
                }
            }
            return;
        }
        java.util.Map<String, Integer> held = new java.util.HashMap<>();
        for (ItemStack stack : player.getInventory().items) {
            if (o.matches(stack)) held.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum);
        }
        java.util.Map<String, Integer> need = new java.util.HashMap<>();
        int kinds = 0;
        for (var e : held.entrySet()) {
            if (e.getValue() >= o.each() && kinds < o.count()) {
                need.put(e.getKey(), o.each());
                kinds++;
            }
        }
        for (ItemStack stack : player.getInventory().items) {
            String key = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            int n = need.getOrDefault(key, 0);
            if (n > 0 && o.matches(stack)) {
                int taken = Math.min(n, stack.getCount());
                stack.shrink(taken);
                need.put(key, n - taken);
            }
        }
    }

    private static void complete(ServerPlayer player, PlayerQuests.Active active, QuestDefinition def, int bonusStones) {
        if (def.type() == QuestDefinition.Type.FETCH) {
            int remaining = def.count();
            for (ItemStack stack : player.getInventory().items) {
                if (remaining > 0 && def.matches(stack)) {
                    int taken = Math.min(remaining, stack.getCount());
                    stack.shrink(taken);
                    remaining -= taken;
                }
            }
        }
        if (def.type() == QuestDefinition.Type.CONTRACT) {
            for (QuestDefinition.Objective o : def.objectives(active.seed())) {
                if (o.type() == QuestDefinition.ObjType.FETCH && o.consume()) takeFetch(player, o);
            }
            clearTracking(player, def);
        }
        save(player, quests(player).remove(active, true));
        if (active.giver().isPresent()) bump(player, QuestDefinition.ObjType.ERRAND, d -> true, o -> true, "");
        for (QuestDefinition.Reward reward : def.rewards()) {
            BuiltInRegistries.ITEM.getOptional(reward.item()).ifPresent(item -> give(player, new ItemStack(item, reward.count())));
        }
        if (bonusStones > 0) give(player, Magestone.COMMON.stack(bonusStones));
        if (def.exam()) {
            passExam(player);
            return;
        }
        if (def.type() == QuestDefinition.Type.ELITE && def.rank().atLeast(AdventurerRank.A)) {
            give(player, new ItemStack(ModRegistry.GUILD_SEAL.get()));
        }
        if (def.type() == QuestDefinition.Type.JOURNEY
                || (def.type() == QuestDefinition.Type.ELITE && player.getRandom().nextDouble() < Config.RELIC_ELITE_CHANCE.get())) {
            ItemStack relic = RelicPool.roll(def.rank(), player.getRandom());
            if (!relic.isEmpty()) {
                give(player, relic);
                player.sendSystemMessage(Component.translatable("relic.livingadventurers.reward", relic.getHoverName())
                        .withStyle(ChatFormatting.GOLD));
            }
        }
        player.sendSystemMessage(Component.translatable("quest.livingadventurers.completed", def.title())
                .withStyle(ChatFormatting.GREEN));
        // Only guild members earn rank experience; errands are worth half.
        if (quests(player).member()) {
            AdventurerData before = rankData(player);
            AdventurerData after = before.addXp(active.giver().isPresent() ? def.rewardXp() / 2 : def.rewardXp());
            while (after.canPrestige()) {
                after = after.prestigeUp();
                prestigeReward(player, after.prestige());
            }
            player.setData(ModRegistry.ADVENTURER_DATA, after);
            if (examReady(player) && before.xp() < RankSettings.get(before.rank()).xpToNext()) {
                player.sendSystemMessage(Component.translatable("guild.livingadventurers.exam_ready").withStyle(ChatFormatting.AQUA));
            }
            if (after.rank() != before.rank()) {
                player.sendSystemMessage(Component.translatable("guild.livingadventurers.rank_up", after.rank().name())
                        .withStyle(after.rank().color()));
                popup(player, Component.translatable("title.livingadventurers.rank_up").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        Component.literal("✦ " + after.rank().name() + " ✦").withStyle(after.rank().color(), ChatFormatting.BOLD));
            }
        }
    }

    public static void popup(ServerPlayer player, Component title, Component subtitle) {
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(10, 70, 25));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(subtitle));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(title));
        player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, player.getSoundSource(), 1.0F, 1.0F);
    }

    private static void prestigeReward(ServerPlayer player, int level) {
        give(player, Magestone.TRUE.stack(4 + level));
        give(player, new ItemStack(ModRegistry.GUILD_SEAL.get(), 2));
        if (level % 5 == 0) {
            ItemStack relic = RelicPool.roll(AdventurerRank.SSS, player.getRandom());
            if (!relic.isEmpty()) give(player, relic);
        }
        player.sendSystemMessage(Component.translatable("guild.livingadventurers.prestige_up", level).withStyle(ChatFormatting.LIGHT_PURPLE));
        player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, player.getSoundSource(), 1.0F, 0.8F);
    }

    // ---- contract tracking ----

    private static final String BIOMES = "LivingAdventurersBiomes_";
    private static final String ENTER = "LivingAdventurersEnter";

    public static void markEntered(ServerPlayer player) {
        player.getPersistentData().putLong(ENTER, player.level().getGameTime());
    }

    private static final String SEEN = "LivingAdventurersSeen_";

    static void clearTracking(ServerPlayer player, QuestDefinition def) {
        player.getPersistentData().remove(BIOMES + def.id().getPath());
        player.getPersistentData().remove(SEEN + def.id().getPath());
    }

    /** Remembers a distinct key for one objective slot and returns how many different keys that slot has seen. */
    private static int see(ServerPlayer player, QuestDefinition def, QuestDefinition.Objective o, String key, boolean add) {
        var root = player.getPersistentData();
        String name = SEEN + def.id().getPath();
        var list = root.getList(name, 8);
        String entry = o.slot() + "|" + key;
        int n = 0;
        boolean known = false;
        for (int i = 0; i < list.size(); i++) {
            String v = list.getString(i);
            if (v.startsWith(o.slot() + "|")) n++;
            known |= v.equals(entry);
        }
        if (add && !known) {
            list.add(net.minecraft.nbt.StringTag.valueOf(entry));
            root.put(name, list);
            n++;
        }
        return n;
    }

    private static void bump(ServerPlayer player, QuestDefinition.ObjType type, java.util.function.Predicate<QuestDefinition> condOk,
                             java.util.function.Predicate<QuestDefinition.Objective> test, String key) {
        for (PlayerQuests.Active active : quests(player).active()) {
            QuestDefinition def = QuestDefinition.get(active.quest());
            if (def == null || def.type() != QuestDefinition.Type.CONTRACT || !condOk.test(def)) continue;
            int packed = active.progress();
            boolean changed = false;
            for (QuestDefinition.Objective o : def.objectives()) {
                if (o.type() != type || !test.test(o)) continue;
                int cur = def.stored(packed, o);
                int next = o.distinct() ? Math.min(o.count(), see(player, def, o, key, true)) : cur + 1;
                if (next > cur && cur < o.count()) {
                    packed = def.withStored(packed, o, next);
                    changed = true;
                }
            }
            if (!changed) continue;
            PlayerQuests.Active updated = active.withProgress(packed);
            save(player, quests(player).replace(active, updated));
            player.displayClientMessage(Component.translatable("quest.livingadventurers.progress",
                    def.title(), progress(player, updated, def), def.required(updated)), true);
        }
    }

    public static void onDungeonCleared(ServerPlayer player, AdventurerRank rank, String boss) {
        long elapsed = player.level().getGameTime() - player.getPersistentData().getLong(ENTER);
        var party = PartyManager.partyOf(player);
        boolean solo = party == null || party.members.size() <= 1;
        bump(player, QuestDefinition.ObjType.DUNGEON,
                d -> (!d.conditions().solo() || solo) && (d.conditions().timeLimit() <= 0 || elapsed <= d.conditions().timeLimit()),
                o -> o.dungeonRankOk(rank) && (o.bosses().isEmpty() || o.bosses().contains(boss)), boss);
    }

    public static void onTrade(ServerPlayer player) {
        bump(player, QuestDefinition.ObjType.TRADE, d -> true, o -> true, "");
    }

    public static void onCache(ServerPlayer player) {
        bump(player, QuestDefinition.ObjType.CACHE, d -> true, o -> true, "");
    }

    public static void onTalk(ServerPlayer player, AdventurerEntity adventurer) {
        int r = adventurer.rank().ordinal();
        bump(player, QuestDefinition.ObjType.TALK, d -> true, o -> r >= Math.max(0, o.rankMin()) && r <= o.rankMax(), "");
    }

    private static void resetContracts(ServerPlayer player, java.util.function.Predicate<QuestDefinition> which) {
        for (PlayerQuests.Active active : quests(player).active()) {
            QuestDefinition def = QuestDefinition.get(active.quest());
            if (def == null || def.type() != QuestDefinition.Type.CONTRACT || !which.test(def) || active.progress() == 0 && !player.getPersistentData().contains(SEEN + def.id().getPath())) continue;
            save(player, quests(player).replace(active, active.withProgress(0)));
            clearTracking(player, def);
            player.sendSystemMessage(Component.translatable("quest.livingadventurers.reset", def.title()).withStyle(ChatFormatting.RED));
        }
    }

    public static void totemUsed(ServerPlayer player) {
        resetContracts(player, d -> d.conditions().noTotem());
    }

    public static void onTotem(net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) resetContracts(player, d -> d.conditions().noTotem());
    }

    public static void tick(net.minecraft.server.MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            for (PlayerQuests.Active active : quests(player).active()) {
                QuestDefinition def = QuestDefinition.get(active.quest());
                if (def == null || def.type() != QuestDefinition.Type.CONTRACT) continue;
                if (active.journey().isPresent() && def.objectives().stream()
                        .anyMatch(o -> o.type() == QuestDefinition.ObjType.DUEL && def.stored(active.progress(), o) == 0)) {
                    spawnDuelist(player, level, active, def);
                    continue;
                }
                if (def.conditions().oneNight() && !level.isNight() && active.progress() != 0) {
                    resetContracts(player, d -> d == def);
                    continue;
                }
                for (QuestDefinition.Objective o : def.objectives()) {
                    if (o.type() != QuestDefinition.ObjType.EXPLORE || def.stored(active.progress(), o) >= o.count()
                            || level.dimension() != net.minecraft.world.level.Level.OVERWORLD
                            || (o.surface() && !level.canSeeSky(player.blockPosition()))) continue;
                    String biome = level.getBiome(player.blockPosition()).unwrapKey().map(k -> k.location().toString()).orElse("");
                    var root = player.getPersistentData();
                    var list = root.getList(BIOMES + def.id().getPath(), 8);
                    boolean known = false;
                    for (int i = 0; i < list.size(); i++) known |= list.getString(i).equals(biome);
                    if (known || biome.isEmpty()) continue;
                    list.add(net.minecraft.nbt.StringTag.valueOf(biome));
                    root.put(BIOMES + def.id().getPath(), list);
                    PlayerQuests.Active updated = active.withProgress(def.withStored(active.progress(), o, list.size()));
                    save(player, quests(player).replace(active, updated));
                    player.displayClientMessage(Component.translatable("quest.livingadventurers.progress",
                            def.title(), progress(player, updated, def), def.required(updated)), true);
                    break;
                }
            }
        }
    }

    private static void spawnDuelist(ServerPlayer player, ServerLevel level, PlayerQuests.Active active, QuestDefinition def) {
        BlockPos site = active.journey().get().site();
        double dx = site.getX() - player.getX();
        double dz = site.getZ() - player.getZ();
        if (dx * dx + dz * dz > 70 * 70 || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        if (active.elite().isPresent() && level.getEntity(active.elite().get()) != null) return;
        if (!level.hasChunkAt(site)) return;
        QuestDefinition.Objective duel = def.objectives().stream().filter(o -> o.type() == QuestDefinition.ObjType.DUEL).findFirst().get();
        int low = Math.max(0, duel.rankMin());
        int high = Math.min(AdventurerRank.SSS.ordinal(), duel.rankMax());
        AdventurerRank rank = AdventurerRank.byIndex(low + level.random.nextInt(Math.max(1, high - low + 1)));
        BlockPos ground = JourneyManager.ground(level, site.getX(), site.getZ());
        AdventurerEntity target = AdventurerSpawner.spawn(level, ground, rank,
                dev.livingadventurers.core.CombatStyle.random(level.random, rank), Optional.empty(), Optional.empty());
        if (target == null) return;
        target.getPersistentData().putUUID(ELITE_OWNER, player.getUUID());
        PlayerQuests.Active updated = active.withElite(target.getUUID())
                .withJourney(active.journey().get().withSite(new BlockPos(ground.getX(), Math.max(1, ground.getY()), ground.getZ())));
        save(player, quests(player).replace(active, updated));
        player.sendSystemMessage(Component.translatable("quest.livingadventurers.duel_found", rank.name()).withStyle(rank.color()));
    }

    // ---- exams ----

    public record Fee(Magestone stone, int count) {}

    public static Fee examFee(AdventurerRank rank) {
        int i = rank.ordinal();
        int base = Config.EXAM_FEE.get();
        if (i <= 2) return new Fee(Magestone.COMMON, base * (i + 1));
        if (i <= 4) return new Fee(Magestone.PURE, Math.max(1, base * (i - 2) / 2));
        return new Fee(Magestone.TRUE, i - 4);
    }

    /** Enough experience for the next rank, which is still to be earned in an exam. */
    public static boolean examReady(ServerPlayer player) {
        AdventurerData data = rankData(player);
        return Config.EXAMS_ENABLED.get() && quests(player).member() && data.rank() != AdventurerRank.SSS
                && data.xp() >= RankSettings.get(data.rank()).xpToNext();
    }

    public static Optional<PlayerQuests.Active> activeExam(ServerPlayer player) {
        return quests(player).active().stream().filter(a -> {
            QuestDefinition def = QuestDefinition.get(a.quest());
            return def != null && def.exam();
        }).findFirst();
    }

    /** Starts, hunts for or hands in the exam; the fee is paid once per rank, so a retry is free. */
    public static void examAction(ServerPlayer player, ResourceLocation choice) {
        if (!examReady(player)) return;
        AdventurerRank rank = rankData(player).rank();
        Optional<PlayerQuests.Active> active = activeExam(player);
        if (active.isPresent()) {
            QuestDefinition current = QuestDefinition.get(active.get().quest());
            if (current == null) return;
            if (progress(player, active.get(), current) >= current.required(active.get())) complete(player, active.get(), current, 0);
            else if (current.type() == QuestDefinition.Type.ELITE) summonElite(player, active.get(), current);
            return;
        }
        List<QuestDefinition> exams = QuestDefinition.examsFor(rank);
        QuestDefinition def = exams.stream().filter(d -> d.id().equals(choice)).findFirst().orElse(exams.isEmpty() ? null : exams.get(0));
        Fee fee = examFee(rank);
        if (!quests(player).examPaid()) {
            if (fee.stone().count(player) < fee.count()) return;
            fee.stone().take(player, fee.count());
            save(player, quests(player).withExamPaid(true));
        }
        if (def == null) {
            passExam(player);
            return;
        }
        clearTracking(player, def);
        boolean sited = def.type() == QuestDefinition.Type.JOURNEY
                || def.objectives().stream().anyMatch(o -> o.type() == QuestDefinition.ObjType.DUEL);
        save(player, quests(player).add((sited ? JourneyManager.start(player, def.id())
                : new PlayerQuests.Active(def.id(), 0, Optional.empty(), Optional.empty())).withSeed(seedFor(player, def.id()))));
    }

    /** Dungeon boss (index into the boss list) that an active contract still needs for this dungeon rank, or -1. */
    public static int requiredBoss(ServerPlayer player, AdventurerRank rank, java.util.function.Function<String, Integer> index) {
        List<Integer> options = new ArrayList<>();
        for (PlayerQuests.Active active : quests(player).active()) {
            QuestDefinition def = QuestDefinition.get(active.quest());
            if (def == null || def.type() != QuestDefinition.Type.CONTRACT) continue;
            for (QuestDefinition.Objective o : def.objectives()) {
                if (o.type() != QuestDefinition.ObjType.DUNGEON || o.bosses().isEmpty() || !o.dungeonRankOk(rank)
                        || def.stored(active.progress(), o) >= o.count()) continue;
                for (String boss : o.bosses()) {
                    if (o.distinct() && seenKey(player, def, o, boss)) continue;
                    int i = index.apply(boss);
                    if (i >= 0 && !options.contains(i)) options.add(i);
                }
            }
        }
        return options.isEmpty() ? -1 : options.get(player.getRandom().nextInt(options.size()));
    }

    private static boolean seenKey(ServerPlayer player, QuestDefinition def, QuestDefinition.Objective o, String key) {
        var list = player.getPersistentData().getList(SEEN + def.id().getPath(), 8);
        for (int i = 0; i < list.size(); i++) if (list.getString(i).equals(o.slot() + "|" + key)) return true;
        return false;
    }

    public static void abandonExam(ServerPlayer player) {
        activeExam(player).ifPresent(a -> save(player, quests(player).remove(a, false)));
    }

    private static void passExam(ServerPlayer player) {
        AdventurerData after = rankData(player).promoted();
        player.setData(ModRegistry.ADVENTURER_DATA, after);
        save(player, quests(player).withExamPaid(false));
        give(player, new ItemStack(ModRegistry.GUILD_SEAL.get()));
        player.sendSystemMessage(Component.translatable("guild.livingadventurers.rank_up", after.rank().name())
                .withStyle(after.rank().color()));
        player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, player.getSoundSource(), 1.0F, 1.0F);
    }

    public static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    // ---- elites ----

    private static void summonElite(ServerPlayer player, PlayerQuests.Active active, QuestDefinition def) {
        ServerLevel level = player.serverLevel();
        if (active.elite().isPresent() && level.getEntity(active.elite().get()) != null) {
            player.sendSystemMessage(Component.translatable("quest.livingadventurers.elite_alive"));
            return;
        }
        Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.stream().filter(def::matches).findFirst();
        if (type.isEmpty()) return;
        for (int attempt = 0; attempt < 24; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2;
            int distance = 20 + level.random.nextInt(16);
            BlockPos pos = AdventurerSpawner.surface(level, player.getBlockX() + (int) (Math.cos(angle) * distance),
                    player.getBlockZ() + (int) (Math.sin(angle) * distance));
            if (pos == null || !level.isPositionEntityTicking(pos)) continue;
            Entity entity = type.get().create(level);
            if (!(entity instanceof Mob mob)) return;
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
            empower(level, mob, def.rank());
            mob.getPersistentData().putUUID(ELITE_OWNER, player.getUUID());
            level.addFreshEntity(mob);
            mob.setTarget(player);
            save(player, quests(player).replace(active, active.withElite(mob.getUUID())));
            player.sendSystemMessage(Component.translatable("quest.livingadventurers.elite_spawned",
                    pos.getX(), pos.getY(), pos.getZ()));
            return;
        }
        player.sendSystemMessage(Component.translatable("quest.livingadventurers.elite_no_space"));
    }

    static void empower(ServerLevel level, Mob mob, AdventurerRank rank) {
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(health.getBaseValue() * (2.0 + rank.ordinal() * 0.5));
        var damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) damage.setBaseValue(damage.getBaseValue() * RankSettings.get(rank).damage());
        mob.setHealth(mob.getMaxHealth());
        ItemStack helmet = GearScanner.pick(GearScanner.Category.HEAD, rank, level.random);
        if (!helmet.isEmpty()) mob.setItemSlot(EquipmentSlot.HEAD, helmet);
        mob.setDropChance(EquipmentSlot.HEAD, 0.0F);
        mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, MobEffectInstance.INFINITE_DURATION));
        mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION));
        mob.setCustomName(Component.translatable("quest.livingadventurers.elite_name", rank.name(), mob.getType().getDescription())
                .withStyle(rank.color()));
        mob.setPersistenceRequired();
    }

    // ---- kill tracking ----

    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;

        if (victim.getPersistentData().hasUUID(ELITE_OWNER)) {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(victim.getPersistentData().getUUID(ELITE_OWNER));
            if (owner != null) {
                for (PlayerQuests.Active active : quests(owner).active()) {
                    if (active.elite().filter(victim.getUUID()::equals).isPresent()) {
                        QuestDefinition duelDef = QuestDefinition.get(active.quest());
                        int packed = 1;
                        if (duelDef != null && duelDef.type() == QuestDefinition.Type.CONTRACT) {
                            for (QuestDefinition.Objective o : duelDef.objectives()) {
                                if (o.type() == QuestDefinition.ObjType.DUEL) packed = duelDef.withStored(active.progress(), o, 1);
                            }
                        }
                        save(owner, quests(owner).replace(active, active.withProgress(packed)));
                        owner.sendSystemMessage(Component.translatable("quest.livingadventurers.objective_done"));
                        break;
                    }
                }
            }
        }

        if (victim instanceof ServerPlayer dead) resetContracts(dead, d -> d.conditions().resetOnDeath());
        JourneyManager.onDeath(victim, event.getSource().getEntity());
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        creditKill(player, victim);
        for (ServerPlayer mate : PartyManager.nearbyMembers(player)) creditKill(mate, victim);
    }

    private static void creditKill(ServerPlayer player, LivingEntity victim) {
        if (victim.level() instanceof ServerLevel level) {
            bump(player, QuestDefinition.ObjType.KILL, d -> true, o -> o.matches(victim) && o.accepts(level, victim.blockPosition()),
                    BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString());
        }
        for (PlayerQuests.Active active : quests(player).active()) {
            QuestDefinition def = QuestDefinition.get(active.quest());
            if (def == null || def.type() != QuestDefinition.Type.KILL || active.progress() >= def.count()
                    || !def.matches(victim.getType())) continue;
            PlayerQuests.Active updated = active.withProgress(active.progress() + 1);
            save(player, quests(player).replace(active, updated));
            player.displayClientMessage(Component.translatable("quest.livingadventurers.progress",
                    def.title(), updated.progress(), def.count()), true);
        }
    }

    // ---- personal errands ----

    public static Optional<PlayerQuests.Active> errandFrom(ServerPlayer player, UUID giver) {
        Optional<PlayerQuests.Active> found = quests(player).active().stream()
                .filter(a -> a.giver().filter(giver::equals).isPresent()).findFirst();
        // Drop errands whose definition vanished with a datapack or mod.
        if (found.isPresent() && QuestDefinition.get(found.get().quest()) == null) {
            save(player, quests(player).remove(found.get(), false));
            return Optional.empty();
        }
        return found;
    }

    public static boolean errandLimitReached(ServerPlayer player) {
        return quests(player).active().stream().filter(a -> a.giver().isPresent()).count() >= MAX_ERRANDS;
    }

    /** Stable for one adventurer during one game day. */
    public static Optional<QuestDefinition> errandOffer(ServerPlayer player, AdventurerEntity giver) {
        List<QuestDefinition> pool = QuestDefinition.all().stream()
                .filter(d -> !d.exam() && d.type() != QuestDefinition.Type.ELITE && d.type() != QuestDefinition.Type.JOURNEY && d.simple() && giver.rank().atLeast(d.rank()) && !quests(player).onCooldown(d.id()))
                .filter(d -> quests(player).active().stream().noneMatch(a -> a.quest().equals(d.id())))
                .sorted(Comparator.<QuestDefinition>comparingInt(d -> -d.rank().ordinal()).thenComparing(d -> d.id().toString()))
                .limit(4).toList();
        if (pool.isEmpty()) return Optional.empty();
        long day = player.level().getGameTime() / 24000L;
        return Optional.of(pool.get((int) Math.floorMod(giver.getUUID().getLeastSignificantBits() + day, (long) pool.size())));
    }

    public static void acceptErrand(ServerPlayer player, AdventurerEntity giver) {
        if (errandFrom(player, giver.getUUID()).isPresent() || errandLimitReached(player)) return;
        errandOffer(player, giver).ifPresent(offer -> save(player, quests(player)
                .add(new PlayerQuests.Active(offer.id(), 0, Optional.of(giver.getUUID()), Optional.empty()).withSeed(seedFor(player, offer.id())))));
    }

    public static void turnInErrand(ServerPlayer player, AdventurerEntity giver) {
        errandFrom(player, giver.getUUID()).ifPresent(active -> {
            QuestDefinition def = QuestDefinition.get(active.quest());
            if (def != null && progress(player, active, def) >= def.required(active)) {
                complete(player, active, def, 2 + giver.rank().ordinal() * 2);
            }
        });
    }

    public static void abandonErrand(ServerPlayer player, UUID giver) {
        errandFrom(player, giver).ifPresent(active -> save(player, quests(player).remove(active, false)));
    }

    public static void reset(ServerPlayer player) {
        save(player, PlayerQuests.EMPTY);
        player.setData(ModRegistry.ADVENTURER_DATA, AdventurerData.DEFAULT);
    }

    private QuestManager() {}
}
