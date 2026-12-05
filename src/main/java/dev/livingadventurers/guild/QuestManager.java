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
                .filter(d -> !d.exam() && rank.atLeast(d.rank()))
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
                state = progress >= def.count() ? QuestBoardMenu.READY
                        : def.type() == QuestDefinition.Type.ELITE ? QuestBoardMenu.HUNT : QuestBoardMenu.IN_PROGRESS;
            }
            entries.add(new QuestBoardMenu.Entry(def.id(), state, progress, def.count(), def.title(), def.rewardText()));
        }
        return entries;
    }

    public static void openBoard(ServerPlayer player, BlockPos pos) {
        if (!quests(player).member()) {
            player.displayClientMessage(Component.translatable("guild.livingadventurers.not_member"), false);
            return;
        }
        List<QuestBoardMenu.Entry> entries = boardEntries(player);
        AdventurerData data = rankData(player);
        Component header = Component.translatable("gui.livingadventurers.header",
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
            if (!rankData(player).rank().atLeast(def.rank())) return;
            if (quests(player).active().stream().filter(a -> a.giver().isEmpty()).count() >= MAX_BOARD) {
                player.sendSystemMessage(Component.translatable("quest.livingadventurers.limit"));
                return;
            }
            save(player, quests(player).add(def.type() == QuestDefinition.Type.JOURNEY
                    ? JourneyManager.start(player, id)
                    : new PlayerQuests.Active(id, 0, Optional.empty(), Optional.empty())));
            return;
        }
        PlayerQuests.Active active = found.get();
        if (progress(player, active, def) >= def.count()) {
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
        if (def.type() != QuestDefinition.Type.FETCH) return Math.min(def.count(), active.progress());
        int found = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (def.matches(stack)) found += stack.getCount();
        }
        return Math.min(def.count(), found);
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
        save(player, quests(player).remove(active, true));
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
            player.setData(ModRegistry.ADVENTURER_DATA, after);
            if (examReady(player) && before.xp() < RankSettings.get(before.rank()).xpToNext()) {
                player.sendSystemMessage(Component.translatable("guild.livingadventurers.exam_ready").withStyle(ChatFormatting.AQUA));
            }
            if (after.rank() != before.rank()) {
                player.sendSystemMessage(Component.translatable("guild.livingadventurers.rank_up", after.rank().name())
                        .withStyle(after.rank().color()));
                player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, player.getSoundSource(), 1.0F, 1.0F);
            }
        }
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
    public static void examAction(ServerPlayer player) {
        if (!examReady(player)) return;
        AdventurerRank rank = rankData(player).rank();
        QuestDefinition def = QuestDefinition.examFor(rank);
        Optional<PlayerQuests.Active> active = activeExam(player);
        if (active.isPresent()) {
            QuestDefinition current = QuestDefinition.get(active.get().quest());
            if (current == null) return;
            if (progress(player, active.get(), current) >= current.count()) complete(player, active.get(), current, 0);
            else if (current.type() == QuestDefinition.Type.ELITE) summonElite(player, active.get(), current);
            return;
        }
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
        save(player, quests(player).add(def.type() == QuestDefinition.Type.JOURNEY
                ? JourneyManager.start(player, def.id())
                : new PlayerQuests.Active(def.id(), 0, Optional.empty(), Optional.empty())));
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
                        save(owner, quests(owner).replace(active, active.withProgress(1)));
                        owner.sendSystemMessage(Component.translatable("quest.livingadventurers.objective_done"));
                        break;
                    }
                }
            }
        }

        JourneyManager.onDeath(victim, event.getSource().getEntity());
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        creditKill(player, victim);
        for (ServerPlayer mate : PartyManager.nearbyMembers(player)) creditKill(mate, victim);
    }

    private static void creditKill(ServerPlayer player, LivingEntity victim) {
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
                .filter(d -> !d.exam() && d.type() != QuestDefinition.Type.ELITE && d.type() != QuestDefinition.Type.JOURNEY && giver.rank().atLeast(d.rank()))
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
                .add(new PlayerQuests.Active(offer.id(), 0, Optional.of(giver.getUUID()), Optional.empty()))));
    }

    public static void turnInErrand(ServerPlayer player, AdventurerEntity giver) {
        errandFrom(player, giver.getUUID()).ifPresent(active -> {
            QuestDefinition def = QuestDefinition.get(active.quest());
            if (def != null && progress(player, active, def) >= def.count()) {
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
