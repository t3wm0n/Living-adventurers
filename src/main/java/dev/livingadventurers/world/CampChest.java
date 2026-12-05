package dev.livingadventurers.world;

import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.entity.AdventurerEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Taking anything from a camp chest turns that camp's adventurers against the player. */
public final class CampChest {
    private record Opened(UUID base, int items) {}

    private static final Map<UUID, Opened> OPEN = new HashMap<>();

    /** Loot table tier by camp rank: E-D 1, C-B 2, A-S 3, SS-SSS 4. */
    public static int tier(AdventurerRank rank) {
        return rank.ordinal() <= AdventurerRank.D.ordinal() ? 1 : rank.ordinal() <= AdventurerRank.B.ordinal() ? 2
                : rank.ordinal() <= AdventurerRank.S.ordinal() ? 3 : 4;
    }

    private static int count(Container container) {
        int total = 0;
        for (int i = 0; i < container.getContainerSize(); i++) total += container.getItem(i).getCount();
        return total;
    }

    private static WorldProgressionData.Base baseOf(ServerLevel level, Container container) {
        if (!(container instanceof ChestBlockEntity chest)) return null;
        for (WorldProgressionData.Base base : WorldProgressionData.get(level).bases()) {
            if (chest.getBlockPos().equals(base.chest)) return base;
        }
        return null;
    }

    public static void onOpen(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getContainer() instanceof ChestMenu menu)) return;
        WorldProgressionData.Base base = baseOf(player.serverLevel(), menu.getContainer());
        if (base != null) OPEN.put(player.getUUID(), new Opened(base.id, count(menu.getContainer())));
    }

    public static void onClose(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getContainer() instanceof ChestMenu menu)) return;
        Opened opened = OPEN.remove(player.getUUID());
        if (opened == null || count(menu.getContainer()) >= opened.items()) return;
        ServerLevel level = player.serverLevel();
        WorldProgressionData data = WorldProgressionData.get(level);
        data.find(opened.base()).ifPresent(base -> {
            if (!base.thieves.add(player.getUUID())) return;
            data.setDirty();
            player.sendSystemMessage(Component.translatable("camp.livingadventurers.theft"));
            for (AdventurerEntity resident : level.getEntitiesOfClass(AdventurerEntity.class, new AABB(base.pos).inflate(64),
                    a -> a.data().baseId().filter(base.id::equals).isPresent())) {
                resident.setTarget(player);
            }
        });
    }

    private CampChest() {}
}
