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

import java.util.ArrayList;
import java.util.List;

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
        List<BlockPos> indoor = new ArrayList<>();
        List<BlockPos> any = new ArrayList<>();
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (dx * dx + dz * dz < 4) continue;
                    BlockPos below = pos.below();
                    if (!world.getBlockState(below).isFaceSturdy(world, below, Direction.UP)) continue;
                    if (!world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()
                            || !world.getBlockState(pos.above()).getCollisionShape(world, pos.above()).isEmpty()
                            || !world.getBlockState(pos).getFluidState().isEmpty()) continue;
                    any.add(pos);
                    if (!world.canSeeSky(pos)) indoor.add(pos);
                }
            }
        }
        List<BlockPos> pool = indoor.isEmpty() ? any : indoor;
        BlockPos spot = pool.isEmpty() ? origin : pool.get(world.random.nextInt(pool.size()));
        GuildTraderEntity staff = ModRegistry.GUILD_TRADER.get().create(world);
        if (staff == null) return;
        staff.setRole(role);
        staff.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, world.random.nextFloat() * 360.0F, 0.0F);
        staff.setPersistenceRequired();
        world.addFreshEntity(staff);
        world.sendParticles(ParticleTypes.HAPPY_VILLAGER, staff.getX(), staff.getY() + 1.0, staff.getZ(), 20, 0.4, 0.6, 0.4, 0.0);
        world.playSound(null, spot, SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    private Tavern() {}
}
