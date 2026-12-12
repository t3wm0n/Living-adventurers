package dev.livingadventurers.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.core.AdventurerData;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.core.CombatStyle;
import dev.livingadventurers.core.RankSettings;
import dev.livingadventurers.entity.AdventurerSpawner;
import dev.livingadventurers.gear.GearScanner;
import dev.livingadventurers.guild.QuestManager;
import dev.livingadventurers.world.WorldProgressionData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

public final class AdventurerCommand {
    private static final DynamicCommandExceptionType BAD_VALUE =
            new DynamicCommandExceptionType(v -> Component.literal("Unknown value: " + v));

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("adventurer").requires(s -> s.hasPermission(2));

        root.then(Commands.literal("spawn").then(rankArgument()
                .executes(c -> spawn(c, null))
                .then(Commands.argument("style", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                Arrays.stream(CombatStyle.values()).filter(s -> s != CombatStyle.MAGE).map(CombatStyle::getSerializedName), b))
                        .executes(c -> spawn(c, style(c))))));

        root.then(Commands.literal("group").then(rankArgument().executes(c -> {
            AdventurerRank rank = rank(c);
            ServerLevel level = c.getSource().getLevel();
            int count = AdventurerSpawner.spawnGroup(level, BlockPos.containing(c.getSource().getPosition()), rank,
                    RankSettings.get(rank).rollGroupSize(level.random), Optional.empty());
            return reply(c, "Spawned " + count + " adventurers");
        })));

        root.then(Commands.literal("rank")
                .then(Commands.literal("get").executes(c -> {
                    AdventurerData data = QuestManager.rankData(c.getSource().getPlayerOrException());
                    return reply(c, "Rank " + data.rank() + ", XP " + data.xp());
                }))
                .then(Commands.literal("set").then(rankArgument().executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    AdventurerRank rank = rank(c);
                    player.setData(ModRegistry.ADVENTURER_DATA, QuestManager.rankData(player).withRank(rank));
                    return reply(c, "Rank set to " + rank);
                })))
                .then(Commands.literal("addxp").then(Commands.argument("amount", IntegerArgumentType.integer(1)).executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    AdventurerData data = QuestManager.rankData(player).addXp(IntegerArgumentType.getInteger(c, "amount"));
                    player.setData(ModRegistry.ADVENTURER_DATA, data);
                    return reply(c, "Rank " + data.rank() + ", XP " + data.xp());
                }))));

        root.then(Commands.literal("guild").then(Commands.literal("join").executes(c -> {
            QuestManager.join(c.getSource().getPlayerOrException());
            return 1;
        })));

        root.then(Commands.literal("dungeon")
                .then(Commands.literal("enter").executes(c -> {
                    dev.livingadventurers.dungeon.DungeonManager.enter(c.getSource().getPlayerOrException(), dev.livingadventurers.core.AdventurerRank.B, true);
                    return 1;
                }).then(Commands.argument("rank", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
                    dev.livingadventurers.dungeon.DungeonManager.enter(c.getSource().getPlayerOrException(), dev.livingadventurers.core.AdventurerRank.parse(
                            com.mojang.brigadier.arguments.StringArgumentType.getString(c, "rank"), dev.livingadventurers.core.AdventurerRank.B), true);
                    return 1;
                })))
                .then(Commands.literal("leave").executes(c -> {
                    dev.livingadventurers.dungeon.DungeonManager.leave(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("reset").executes(c -> {
                    dev.livingadventurers.dungeon.DungeonManager.reset(c.getSource().getPlayerOrException());
                    return reply(c, "Labyrinth plot regenerated");
                })));

        root.then(Commands.literal("quests").then(Commands.literal("reset").executes(c -> {
            QuestManager.reset(c.getSource().getPlayerOrException());
            return reply(c, "Guild membership, quests and rank reset");
        })));

        root.then(Commands.literal("base")
                .then(Commands.literal("create").then(rankArgument().executes(c -> {
                    ServerLevel level = c.getSource().getServer().overworld();
                    if (c.getSource().getLevel() != level) return reply(c, "Camps exist only in the overworld");
                    // Offset so the camp is not built on top of the caller; terrain checks are skipped on purpose.
                    BlockPos pos = BlockPos.containing(c.getSource().getPosition()).offset(14, 0, 0);
                    WorldProgressionData.Base base = WorldProgressionData.get(level).add(pos, rank(c), level.getGameTime());
                    return reply(c, "Camp (stage " + base.targetStage() + ") queued at " + pos.toShortString()
                            + "; it appears within 5 seconds");
                })))
                .then(Commands.literal("advance").executes(c -> {
                    WorldProgressionData data = WorldProgressionData.get(c.getSource().getLevel());
                    data.bases().forEach(b -> b.rank = b.rank.next());
                    data.setDirty();
                    return reply(c, "Advanced " + data.bases().size() + " camps. Upgrades build once you are 32+ blocks away");
                }))
                .then(Commands.literal("list").executes(c -> {
                    WorldProgressionData data = WorldProgressionData.get(c.getSource().getLevel());
                    data.bases().forEach(b -> reply(c, b.pos.toShortString() + " rank " + b.rank
                            + " stage " + b.builtStage + "/" + b.targetStage()));
                    return reply(c, data.bases().size() + " camps");
                })));

        root.then(Commands.literal("gear").executes(c -> {
            for (AdventurerRank rank : AdventurerRank.values()) reply(c, GearScanner.summary(rank));
            return 1;
        }));

        event.getDispatcher().register(root);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> rankArgument() {
        return Commands.argument("rank", StringArgumentType.word()).suggests((c, b) ->
                SharedSuggestionProvider.suggest(Arrays.stream(AdventurerRank.values()).map(Enum::name), b));
    }

    private static AdventurerRank rank(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String value = StringArgumentType.getString(context, "rank");
        AdventurerRank rank = AdventurerRank.parse(value, null);
        if (rank == null) throw BAD_VALUE.create(value);
        return rank;
    }

    private static CombatStyle style(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String value = StringArgumentType.getString(context, "style");
        if (value.equalsIgnoreCase("mage")) return CombatStyle.ARCANE_MAGE;
        for (CombatStyle style : CombatStyle.values()) {
            if (style.getSerializedName().equalsIgnoreCase(value)) return style;
        }
        throw BAD_VALUE.create(value);
    }

    private static int spawn(CommandContext<CommandSourceStack> context, CombatStyle style) throws CommandSyntaxException {
        ServerLevel level = context.getSource().getLevel();
        AdventurerRank rank = rank(context);
        AdventurerSpawner.spawn(level, BlockPos.containing(context.getSource().getPosition()), rank,
                style != null ? style : CombatStyle.random(level.random, rank), Optional.of(UUID.randomUUID()), Optional.empty());
        return reply(context, "Spawned rank " + rank + " adventurer");
    }

    private static int reply(CommandContext<CommandSourceStack> context, String text) {
        context.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private AdventurerCommand() {}
}
