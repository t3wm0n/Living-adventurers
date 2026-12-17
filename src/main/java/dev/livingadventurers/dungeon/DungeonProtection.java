package dev.livingadventurers.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;

/**
 * Keeps the labyrinth intact until its keeper falls. Mods that change blocks without firing
 * these events can still get around it.
 */
public final class DungeonProtection {
    public static void register() {
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) -> {
            if (!(e.getLevel() instanceof ServerLevel server) || server.dimension() != DungeonManager.DUNGEON
                    || e.getEntity() instanceof net.minecraft.world.entity.player.Player) return;
            DungeonData.Plot plot = DungeonData.get(server.getServer()).plotAt(e.getEntity().blockPosition());
            if (plot != null && DungeonManager.isStale(e.getEntity(), plot)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((BlockEvent.BreakEvent e) -> {
            if (!e.getPlayer().isCreative() && locked(e.getLevel(), e.getPos())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((BlockEvent.EntityPlaceEvent e) -> {
            boolean creative = e.getEntity() instanceof net.minecraft.world.entity.player.Player p && p.isCreative();
            if (!creative && locked(e.getLevel(), e.getPos()) && (e.getPlacedBlock().getLightEmission() == 0 || !e.getPlacedBlock().getCollisionShape(e.getLevel(), e.getPos()).isEmpty())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((BlockEvent.FluidPlaceBlockEvent e) -> {
            if (locked(e.getLevel(), e.getPos())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ExplosionEvent.Detonate e) -> {
            if (inDungeon(e.getLevel())) e.getAffectedBlocks().removeIf(p -> locked(e.getLevel(), p));
        });
        NeoForge.EVENT_BUS.addListener((PistonEvent.Pre e) -> {
            if (locked(e.getLevel(), e.getPos())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (!e.getEntity().isCreative() && inDungeon(e.getLevel())
                    && e.getItemStack().getItem() instanceof net.minecraft.world.item.BucketItem) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((LivingDestroyBlockEvent e) -> {
            if (locked(e.getEntity().level(), e.getPos())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((EntityMobGriefingEvent e) -> {
            Entity entity = e.getEntity();
            if (entity != null && inDungeon(entity.level())) e.setCanGrief(false);
        });
        NeoForge.EVENT_BUS.addListener((EntityTeleportEvent.EnderPearl e) -> {
            if (inDungeon(e.getEntity().level())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((EntityTeleportEvent.ChorusFruit e) -> {
            if (inDungeon(e.getEntity().level())) e.setCanceled(true);
        });
    }

    private static boolean inDungeon(LevelAccessor level) {
        return level instanceof ServerLevel server && server.dimension() == DungeonManager.DUNGEON;
    }

    /** True inside an uncleared plot (or anywhere in the dungeon outside a plot). */
    public static boolean isLocked(LevelAccessor level, BlockPos pos) { return locked(level, pos); }

    static boolean locked(LevelAccessor level, BlockPos pos) {
        if (!(level instanceof ServerLevel server) || server.dimension() != DungeonManager.DUNGEON) return false;
        DungeonData.Plot plot = DungeonData.get(server.getServer()).plotAt(pos);
        return plot == null || !plot.cleared;
    }

    private DungeonProtection() {}
}

