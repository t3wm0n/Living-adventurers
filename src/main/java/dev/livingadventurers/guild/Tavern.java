package dev.livingadventurers.guild;

import dev.livingadventurers.Config;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.entity.GuildTraderEntity;
import dev.livingadventurers.entity.GuildmasterEntity;
import dev.livingadventurers.entity.StaffRole;
import dev.livingadventurers.item.Magestone;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The guild tavern grows with paid upgrades; each level moves a new tradesman in beside the guildmaster. */
public final class Tavern {
    public static final Magestone[] STONES = {Magestone.COMMON, Magestone.PURE, Magestone.TRUE, Magestone.BLACK};
    public static final StaffRole[] ROLES = {StaffRole.TRADER, StaffRole.SMITH, StaffRole.ALCHEMIST, StaffRole.SCHOLAR};

    public static int cost(int level) {
        List<? extends Integer> costs = Config.TAVERN_COSTS.get();
        return costs.get(Math.min(level, costs.size() - 1));
    }

    public static boolean upgrade(ServerPlayer player, GuildmasterEntity master) {
        int level = master.tavernLevel();
        if (level >= ROLES.length || !(master.level() instanceof ServerLevel world)) return false;
        Magestone stone = STONES[level];
        int cost = cost(level);
        if (stone.count(player) < cost) return false;
        stone.take(player, cost);
        master.setTavernLevel(level + 1);
        spawn(world, master, ROLES[level]);
        player.sendSystemMessage(Component.translatable("dialog.livingadventurers.tavern.done",
                Component.translatable("entity.livingadventurers.staff." + ROLES[level].id())));
        return true;
    }

    private static void spawn(ServerLevel world, GuildmasterEntity master, StaffRole role) {
        boolean present = !world.getEntitiesOfClass(GuildTraderEntity.class, master.getBoundingBox().inflate(32.0),
                e -> e.role() == role).isEmpty();
        if (present) return;
        BlockPos origin = master.blockPosition();
        BlockPos spot;
        BlockPos look;
        switch (role) {
            case TRADER -> {
                BlockPos storage = find(world, origin, s -> s.is(Blocks.CHEST) || s.is(Blocks.BARREL), 3, 8, true);
                look = storage;
                spot = storage == null ? null : stand(world, storage, preferred(world.getBlockState(storage)));
            }
            case SCHOLAR -> {
                look = find(world, origin, s -> s.is(Blocks.ENCHANTING_TABLE), 3, 8, false);
                spot = look == null ? null : stand(world, look, null);
            }
            case SMITH -> {
                look = find(world, origin, s -> s.is(Blocks.SMITHING_TABLE), -2, 2, false);
                spot = look == null ? null : stand(world, look, null);
            }
            default -> {
                look = find(world, origin, s -> s.is(Blocks.WATER_CAULDRON), -2, 2, false);
                spot = look == null ? null : stand(world, look, null);
            }
        }
        if (spot == null) {
            spot = fallback(world, origin);
            look = null;
        }
        GuildTraderEntity staff = ModRegistry.GUILD_TRADER.get().create(world);
        if (staff == null) return;
        staff.setRole(role);
        float yaw = world.random.nextFloat() * 360.0F;
        if (look != null) yaw = (float) (Mth.atan2(look.getZ() - spot.getZ(), look.getX() - spot.getX()) * 180.0 / Math.PI) - 90.0F;
        staff.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0.0F);
        staff.setYHeadRot(yaw);
        staff.setPersistenceRequired();
        world.addFreshEntity(staff);
        world.sendParticles(ParticleTypes.HAPPY_VILLAGER, staff.getX(), staff.getY() + 1.0, staff.getZ(), 20, 0.4, 0.6, 0.4, 0.0);
        world.playSound(null, spot, SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    private static Direction preferred(BlockState state) {
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (state.hasProperty(BlockStateProperties.FACING)) return state.getValue(BlockStateProperties.FACING);
        return null;
    }

    /** Matching block within the building at the given height offset; with centre set, the one nearest to the group's centre. */
    private static BlockPos find(ServerLevel world, BlockPos origin, Predicate<BlockState> test, int minDy, int maxDy, boolean centre) {
        List<BlockPos> found = new ArrayList<>();
        for (int dx = -14; dx <= 14; dx++) {
            for (int dz = -14; dz <= 14; dz++) {
                for (int dy = minDy; dy <= maxDy; dy++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (test.test(world.getBlockState(pos))) found.add(pos);
                }
            }
        }
        if (found.isEmpty()) return null;
        double cx = 0, cz = 0;
        for (BlockPos p : found) { cx += p.getX(); cz += p.getZ(); }
        double fx = cx / found.size(), fz = cz / found.size();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (BlockPos p : found) {
            double score = centre ? Math.pow(p.getX() - fx, 2) + Math.pow(p.getZ() - fz, 2) : p.distSqr(origin);
            if (score < bestScore && stand(world, p, preferred(world.getBlockState(p))) != null) {
                bestScore = score;
                best = p;
            }
        }
        return best;
    }

    private static BlockPos stand(ServerLevel world, BlockPos block, Direction first) {
        List<Direction> order = new ArrayList<>();
        if (first != null && first.getAxis().isHorizontal()) order.add(first);
        for (Direction d : Direction.Plane.HORIZONTAL) if (d != first) order.add(d);
        for (Direction d : order) {
            BlockPos pos = block.relative(d);
            BlockPos below = pos.below();
            if (world.getBlockState(below).isFaceSturdy(world, below, Direction.UP)
                    && world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()
                    && world.getBlockState(pos.above()).getCollisionShape(world, pos.above()).isEmpty()
                    && world.getBlockState(pos).getFluidState().isEmpty()) return pos;
        }
        return null;
    }

    private static BlockPos fallback(ServerLevel world, BlockPos origin) {
        List<BlockPos> indoor = new ArrayList<>();
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                BlockPos pos = origin.offset(dx, 0, dz);
                BlockPos below = pos.below();
                if (dx * dx + dz * dz >= 4 && world.getBlockState(below).isFaceSturdy(world, below, Direction.UP)
                        && world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()
                        && world.getBlockState(pos.above()).getCollisionShape(world, pos.above()).isEmpty()) indoor.add(pos);
            }
        }
        return indoor.isEmpty() ? origin : indoor.get(world.random.nextInt(indoor.size()));
    }

    private Tavern() {}
}
