package dev.livingadventurers.explore;

import dev.livingadventurers.Config;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.guild.JourneyManager;
import dev.livingadventurers.guild.QuestManager;
import dev.livingadventurers.item.Magestone;
import dev.livingadventurers.relic.RelicPool;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Rumors, hidden caches and map fragments. */
public final class ExploreManager {
    public record Result(boolean ok, Component text) {}

    public static Rumors rumors(ServerPlayer player) {
        return player.getData(ModRegistry.RUMORS);
    }

    private static void save(ServerPlayer player, Rumors rumors) {
        player.setData(ModRegistry.RUMORS, rumors);
    }

    /** Rumors whose cache still exists; stale ones are dropped. */
    public static List<Rumors.Rumor> active(ServerPlayer player) {
        CacheData data = CacheData.get(player.server);
        Rumors rumors = rumors(player);
        Rumors cleaned = rumors.retain(r -> data.get(r.cache()) != null);
        if (cleaned.list().size() != rumors.list().size()) save(player, cleaned);
        return cleaned.list();
    }

    public static int tier(AdventurerRank rank) {
        return rank.ordinal() <= AdventurerRank.D.ordinal() ? 1 : rank.ordinal() <= AdventurerRank.B.ordinal() ? 2 : 3;
    }

    /** Creates a stash somewhere in the overworld and tells the player about it. */
    public static Result giveRumor(ServerPlayer player, int precision) {
        if (player.level().dimension() != Level.OVERWORLD) return new Result(false, Component.translatable("rumor.livingadventurers.not_here"));
        if (active(player).size() >= Config.RUMOR_MAX.get()) return new Result(false, Component.translatable("rumor.livingadventurers.full"));
        double angle = player.getRandom().nextDouble() * Math.PI * 2;
        int distance = 160 + player.getRandom().nextInt(260);
        BlockPos column = new BlockPos(player.getBlockX() + (int) (Math.cos(angle) * distance), 0,
                player.getBlockZ() + (int) (Math.sin(angle) * distance));
        CacheData.Cache cache = CacheData.get(player.server).create(column, tier(QuestManager.rankData(player).rank()));
        Rumors.Rumor rumor = new Rumors.Rumor(cache.id, precision);
        save(player, rumors(player).with(rumor));
        return new Result(true, Component.translatable("rumor.livingadventurers.told", describe(cache, precision)));
    }

    public static Result guildRumor(ServerPlayer player) {
        long day = player.level().getGameTime() / 24000L;
        if (rumors(player).guildDay() == day) return new Result(false, Component.translatable("rumor.livingadventurers.guild_later"));
        Result result = giveRumor(player, 1);
        if (result.ok()) save(player, rumors(player).guildToldOn(day));
        return result;
    }

    public static boolean askedBefore(ServerPlayer player, java.util.UUID adventurer) {
        return rumors(player).asked().contains(adventurer);
    }

    /** Price scales with the rank of the one asked. */
    public static int rumorCost(AdventurerRank rank) {
        return Config.RUMOR_COST.get() + rank.ordinal();
    }

    public static Result adventurerRumor(ServerPlayer player, java.util.UUID adventurer, AdventurerRank rank) {
        if (askedBefore(player, adventurer)) return new Result(false, Component.translatable("rumor.livingadventurers.asked"));
        int cost = rumorCost(rank);
        if (Magestone.COMMON.count(player) < cost) {
            return new Result(false, Component.translatable("rumor.livingadventurers.no_stones", cost));
        }
        Result result = giveRumor(player, 0);
        if (result.ok()) {
            take(player, cost);
            save(player, rumors(player).askedAdventurer(adventurer));
        }
        return result;
    }

    private static void take(ServerPlayer player, int amount) {
        int remaining = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(Magestone.COMMON.item())) {
                int taken = Math.min(remaining, stack.getCount());
                stack.shrink(taken);
                remaining -= taken;
            }
        }
    }

    public static BlockPos approxCenter(CacheData.Cache cache, int precision) {
        int radius = radius(precision);
        if (radius == 0) return cache.pos;
        Random random = new Random(cache.id.getLeastSignificantBits());
        return new BlockPos(cache.pos.getX() + random.nextInt(radius * 2 + 1) - radius, cache.pos.getY(),
                cache.pos.getZ() + random.nextInt(radius * 2 + 1) - radius);
    }

    private static int radius(int precision) {
        return precision >= 2 ? 0 : precision == 1 ? 24 : 80;
    }

    public static Component describe(CacheData.Cache cache, int precision) {
        BlockPos center = approxCenter(cache, precision);
        int radius = radius(precision);
        return radius == 0 ? Component.translatable("rumor.livingadventurers.exact", center.getX(), center.getZ())
                : Component.translatable("rumor.livingadventurers.area", center.getX(), center.getZ(), radius);
    }

    /** Journal lines, one per rumor. */
    public static List<Component> lines(ServerPlayer player) {
        CacheData data = CacheData.get(player.server);
        List<Component> lines = new ArrayList<>();
        for (Rumors.Rumor rumor : active(player)) {
            CacheData.Cache cache = data.get(rumor.cache());
            if (cache != null) lines.add(Component.translatable("rumor.livingadventurers.line", cache.tier, describe(cache, rumor.precision())));
        }
        return lines;
    }

    /** A map fragment narrows the least precise rumor. Returns false if nothing could be improved. */
    public static boolean refine(ServerPlayer player) {
        List<Rumors.Rumor> list = active(player);
        Rumors.Rumor best = null;
        for (Rumors.Rumor rumor : list) {
            if (rumor.precision() < 2 && (best == null || rumor.precision() < best.precision())) best = rumor;
        }
        if (best == null) return false;
        Rumors.Rumor improved = new Rumors.Rumor(best.cache(), best.precision() + 1);
        save(player, rumors(player).replace(best, improved));
        CacheData.Cache cache = CacheData.get(player.server).get(best.cache());
        if (cache != null) player.sendSystemMessage(Component.translatable("rumor.livingadventurers.refined", describe(cache, improved.precision())));
        return true;
    }

    // ---- world ----

    public static void tick(MinecraftServer server) {
        CacheData data = CacheData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator() || player.level().dimension() != Level.OVERWORLD) continue;
            for (Rumors.Rumor rumor : rumors(player).list()) {
                CacheData.Cache cache = data.get(rumor.cache());
                if (cache == null || cache.built) continue;
                double dx = cache.pos.getX() - player.getX();
                double dz = cache.pos.getZ() - player.getZ();
                if (dx * dx + dz * dz <= 64 * 64) place(player.serverLevel(), data, cache);
            }
        }
    }

    private static void place(ServerLevel level, CacheData data, CacheData.Cache cache) {
        if (!level.hasChunkAt(cache.pos)) return;
        BlockPos ground = JourneyManager.ground(level, cache.pos.getX(), cache.pos.getZ());
        BlockPos block = ground.below();
        level.setBlock(block, ModRegistry.HIDDEN_CACHE.get().defaultBlockState(), 3);
        // A small cairn marks the spot.
        BlockPos cairn = ground.east();
        if (level.getBlockState(cairn).isAir()) {
            level.setBlock(cairn, Blocks.COBBLESTONE.defaultBlockState(), 3);
            level.setBlock(cairn.above(), Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState(), 3);
        }
        cache.pos = block;
        cache.built = true;
        data.touch();
    }

    /** Opens a rumored stash: stones by tier, maybe a map fragment and a relic. */
    public static void openCache(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        CacheData data = CacheData.get(player.server);
        CacheData.Cache cache = data.atBlock(pos);
        int tier = cache == null ? 1 : cache.tier;
        level.removeBlock(pos, false);
        if (cache != null) data.remove(cache.id);
        var random = player.getRandom();
        List<ItemStack> loot = new ArrayList<>();
        switch (tier) {
            case 1 -> loot.add(Magestone.COMMON.stack(3 + random.nextInt(4)));
            case 2 -> {
                loot.add(Magestone.COMMON.stack(4 + random.nextInt(5)));
                loot.add(Magestone.PURE.stack(1 + random.nextInt(2)));
            }
            default -> {
                loot.add(Magestone.PURE.stack(2 + random.nextInt(3)));
                loot.add(Magestone.TRUE.stack(1 + random.nextInt(2)));
            }
        }
        if (random.nextDouble() < 0.4D) loot.add(new ItemStack(ModRegistry.MAP_FRAGMENT.get()));
        if (cache != null && random.nextDouble() < 0.2D + tier * 0.15D) {
            ItemStack relic = RelicPool.roll(tier == 1 ? AdventurerRank.D : tier == 2 ? AdventurerRank.B : AdventurerRank.S, random);
            if (!relic.isEmpty()) loot.add(relic);
        }
        for (ItemStack stack : loot) QuestManager.give(player, stack);
        player.sendSystemMessage(Component.translatable("rumor.livingadventurers.found"));
        QuestManager.onCache(player);
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, player.getSoundSource(), 1.0F, 1.0F);
    }

    private ExploreManager() {}
}
