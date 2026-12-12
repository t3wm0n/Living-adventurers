package dev.livingadventurers.world;

import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.entity.AdventurerEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Taking anything from (or breaking) a camp chest turns that camp's adventurers against the player. */
public final class CampChest {
    private record Opened(UUID base, Map<Item, Integer> items) {}

    private static final Map<UUID, Opened> OPEN = new HashMap<>();

    /** Loot table tier by camp rank: E-D 1, C-B 2, A-S 3, SS-SSS 4. */
    public static int tier(AdventurerRank rank) {
        return rank.ordinal() <= AdventurerRank.D.ordinal() ? 1 : rank.ordinal() <= AdventurerRank.B.ordinal() ? 2
                : rank.ordinal() <= AdventurerRank.S.ordinal() ? 3 : 4;
    }

    private static Map<Item, Integer> snapshot(Container container) {
        Map<Item, Integer> map = new HashMap<>();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty()) map.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        return map;
    }

    private static boolean tookAnything(Map<Item, Integer> before, Map<Item, Integer> after) {
        for (Map.Entry<Item, Integer> entry : before.entrySet()) {
            if (after.getOrDefault(entry.getKey(), 0) < entry.getValue()) return true;
        }
        return false;
    }

    private static WorldProgressionData.Base baseAt(ServerLevel level, BlockPos pos) {
        for (WorldProgressionData.Base base : WorldProgressionData.get(level).bases()) {
            if (pos.equals(base.chest)) return base;
        }
        return null;
    }

    private static WorldProgressionData.Base baseOf(ServerLevel level, Container container) {
        if (!(container instanceof ChestBlockEntity chest)) return null;
        return baseAt(level, chest.getBlockPos());
    }

    private static void markThief(ServerPlayer player, UUID baseId) {
        if (player.isCreative() || player.isSpectator()) return;
        ServerLevel level = player.serverLevel();
        WorldProgressionData data = WorldProgressionData.get(level);
        data.find(baseId).ifPresent(base -> {
            if (!base.thieves.add(player.getUUID())) return;
            data.setDirty();
            player.sendSystemMessage(Component.translatable("camp.livingadventurers.theft"));
            for (AdventurerEntity resident : level.getEntitiesOfClass(AdventurerEntity.class, new AABB(base.pos).inflate(64),
                    a -> a.data().baseId().filter(base.id::equals).isPresent())) {
                resident.setTarget(player);
            }
        });
    }

    public static void onOpen(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getContainer() instanceof ChestMenu menu)) return;
        WorldProgressionData.Base base = baseOf(player.serverLevel(), menu.getContainer());
        if (base != null) OPEN.put(player.getUUID(), new Opened(base.id, snapshot(menu.getContainer())));
    }

    public static void onClose(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getContainer() instanceof ChestMenu menu)) return;
        Opened opened = OPEN.remove(player.getUUID());
        if (opened == null || !tookAnything(opened.items(), snapshot(menu.getContainer()))) return;
        markThief(player, opened.base());
    }

    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        WorldProgressionData.Base base = baseAt(level, event.getPos());
        if (base != null) markThief(player, base.id);
    }

    private CampChest() {}
}
