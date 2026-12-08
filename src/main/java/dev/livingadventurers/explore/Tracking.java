package dev.livingadventurers.explore;

import dev.livingadventurers.guild.PlayerQuests;
import dev.livingadventurers.guild.QuestDefinition;
import dev.livingadventurers.guild.QuestManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** What the tracker's compass points at: unfinished journey sites and the areas of rumors. */
public final class Tracking {
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    public record Target(Component label, BlockPos pos) {}

    public static List<Target> targets(ServerPlayer player) {
        List<Target> list = new ArrayList<>();
        for (PlayerQuests.Active active : QuestManager.quests(player).active()) {
            QuestDefinition def = QuestDefinition.get(active.quest());
            if (def == null || active.journey().isEmpty()
                    || (def.type() == QuestDefinition.Type.CONTRACT ? active.progress() > 0
                    : def.type() != QuestDefinition.Type.JOURNEY || active.progress() >= def.count())) continue;
            list.add(new Target(def.title(), active.journey().get().site()));
        }
        CacheData data = CacheData.get(player.server);
        for (Rumors.Rumor rumor : ExploreManager.active(player)) {
            CacheData.Cache cache = data.get(rumor.cache());
            if (cache != null) {
                list.add(new Target(Component.translatable("rumor.livingadventurers.target", cache.tier),
                        ExploreManager.approxCenter(cache, rumor.precision())));
            }
        }
        return list;
    }

    public static void report(ServerPlayer player) {
        if (player.level().dimension() != Level.OVERWORLD) {
            player.displayClientMessage(Component.translatable("relic.livingadventurers.compass.dimension"), true);
            return;
        }
        List<Target> targets = targets(player);
        if (targets.isEmpty()) {
            player.sendSystemMessage(Component.translatable("relic.livingadventurers.compass.none"));
            return;
        }
        for (Target target : targets) {
            double dx = target.pos().getX() + 0.5 - player.getX();
            double dz = target.pos().getZ() + 0.5 - player.getZ();
            float bearing = (float) (Math.atan2(-dx, dz) * 180.0D / Math.PI);
            float relative = Mth.wrapDegrees(bearing - player.getYRot());
            int index = Math.floorMod(Math.round(relative / 45.0F), 8);
            player.sendSystemMessage(Component.literal(ARROWS[index] + " ").append(target.label())
                    .append(Component.literal(" " + (int) Math.sqrt(dx * dx + dz * dz) + " m")));
        }
    }

    private Tracking() {}
}
