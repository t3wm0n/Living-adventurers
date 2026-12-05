package dev.livingadventurers.dungeon;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** Utility blocks of the dungeon; none of them can be broken in survival. */
public final class DungeonBlocks {

    /** Ruin portal outside, exit portal inside. */
    public static class Portal extends Block {
        public static final MapCodec<Portal> CODEC = simpleCodec(Portal::new);

        public Portal(Properties properties) {
            super(properties);
        }

        @Override
        protected MapCodec<? extends Block> codec() {
            return CODEC;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer serverPlayer) DungeonManager.use(serverPlayer);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    /** Looks like the floor; a one-time trap goes off when stepped on. */
    public static class TrapTile extends Block {
        public static final MapCodec<TrapTile> CODEC = simpleCodec(TrapTile::new);

        public TrapTile(Properties properties) {
            super(properties);
        }

        @Override
        protected MapCodec<? extends Block> codec() {
            return CODEC;
        }

        @Override
        public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
            if (!(level instanceof ServerLevel server) || !(entity instanceof ServerPlayer player)
                    || player.isCreative() || player.isSpectator()) return;
            level.setBlock(pos, Blocks.STONE_BRICKS.defaultBlockState(), 3);
            level.playSound(null, pos, SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON, SoundSource.BLOCKS, 1.0F, 0.8F);
            player.displayClientMessage(Component.translatable("dungeon.livingadventurers.trap"), true);
            switch (Math.floorMod(pos.hashCode(), 5)) {
                case 0 -> {
                    for (int i = 0; i < 3; i++) player.hurt(server.damageSources().magic(), 3.0F);
                    server.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.6, 0.6, 0.6, 0.1);
                    level.playSound(null, pos, SoundEvents.ARROW_HIT, SoundSource.HOSTILE, 1.0F, 1.0F);
                }
                case 1 -> {
                    player.igniteForSeconds(6.0F);
                    server.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.5, player.getZ(), 30, 0.5, 0.3, 0.5, 0.05);
                }
                case 2 -> {
                    player.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 0));
                    player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0));
                    server.sendParticles(ParticleTypes.SNEEZE, player.getX(), player.getY() + 0.5, player.getZ(), 40, 0.8, 0.4, 0.8, 0.02);
                }
                case 3 -> {
                    for (int i = 0; i < 2; i++) {
                        Zombie zombie = EntityType.ZOMBIE.create(server);
                        if (zombie == null) continue;
                        zombie.moveTo(player.getX() + (i == 0 ? 2.0 : -2.0), player.getY(), player.getZ(), 0.0F, 0.0F);
                        zombie.setPersistenceRequired();
                        server.addFreshEntity(zombie);
                    }
                }
                default -> {
                    level.setBlock(pos.above(), Blocks.COBWEB.defaultBlockState(), 3);
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
                }
            }
        }
    }

    /** A hidden passage: use it to open the wall. */
    public static class SecretWall extends Block {
        public static final MapCodec<SecretWall> CODEC = simpleCodec(SecretWall::new);

        public SecretWall(Properties properties) {
            super(properties);
        }

        @Override
        protected MapCodec<? extends Block> codec() {
            return CODEC;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide) {
                Set<BlockPos> seen = new HashSet<>();
                ArrayDeque<BlockPos> queue = new ArrayDeque<>();
                queue.add(pos);
                while (!queue.isEmpty() && seen.size() < 40) {
                    BlockPos next = queue.poll();
                    if (!seen.add(next) || !level.getBlockState(next).is(this)) continue;
                    for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) queue.add(next.relative(d));
                }
                seen.removeIf(p -> !level.getBlockState(p).is(this));
                seen.forEach(p -> level.destroyBlock(p, false));
                player.displayClientMessage(Component.translatable("dungeon.livingadventurers.secret"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    /** Arena mechanism: all three must be pressed to drop the keeper's shield. */
    public static class ArenaSwitch extends Block {
        public static final BooleanProperty PRESSED = BooleanProperty.create("pressed");
        public static final MapCodec<ArenaSwitch> CODEC = simpleCodec(ArenaSwitch::new);

        public ArenaSwitch(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(PRESSED, false));
        }

        @Override
        protected MapCodec<? extends Block> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(PRESSED);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level instanceof ServerLevel server && !state.getValue(PRESSED)) {
                level.setBlock(pos, state.setValue(PRESSED, true), 3);
                level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.0F, 1.2F);
                DungeonManager.pressed(server, pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    private DungeonBlocks() {}
}
