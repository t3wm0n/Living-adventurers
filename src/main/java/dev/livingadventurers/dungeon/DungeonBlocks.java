package dev.livingadventurers.dungeon;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import dev.livingadventurers.item.Magestone;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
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
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** Utility blocks of the dungeon; none of them can be broken in survival. */
public final class DungeonBlocks {

    /** Burgundy portal; the rank is stored in the state. Portals opened outside close again after a minute. */
    public static class Portal extends Block {
        public static final MapCodec<Portal> CODEC = simpleCodec(Portal::new);
        public static final IntegerProperty RANK = IntegerProperty.create("rank", 0, 4);
        private static final VoxelShape SHAPE = Block.box(0.0, 6.0, 0.0, 16.0, 12.0, 16.0);
        private static final int LIFETIME = 1200;

        public Portal(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(RANK, 0));
        }

        @Override
        protected MapCodec<? extends Block> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(RANK);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
            return ItemStack.EMPTY;
        }

        @Override
        protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
            if (level instanceof ServerLevel server && server.dimension() != DungeonManager.DUNGEON) {
                level.scheduleTick(pos, this, LIFETIME);
            }
        }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            level.removeBlock(pos, false);
        }

        @Override
        protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
            if (level.isClientSide || !(entity instanceof ServerPlayer player) || player.isOnPortalCooldown()) return;
            DungeonManager.use(player, DungeonRank.rank(state.getValue(RANK)));
            player.setPortalCooldown(200);
        }
    }

    public enum FrameStone implements StringRepresentable {
        EMPTY("empty", null), COMMON("common", Magestone.COMMON), PURE("pure", Magestone.PURE), TRUE("true", Magestone.TRUE);

        private final String id;
        public final Magestone stone;

        FrameStone(String id, Magestone stone) {
            this.id = id;
            this.stone = stone;
        }

        @Override
        public String getSerializedName() {
            return id;
        }

        static FrameStone of(ItemStack stack) {
            for (FrameStone value : values()) if (value.stone != null && stack.is(value.stone.item())) return value;
            return EMPTY;
        }
    }

    /** One of the 16 blocks around a 5x5 portal; a magestone is set into it. */
    public static class PortalFrame extends Block {
        public static final MapCodec<PortalFrame> CODEC = simpleCodec(PortalFrame::new);
        public static final EnumProperty<FrameStone> STONE = EnumProperty.create("stone", FrameStone.class);

        public PortalFrame(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(STONE, FrameStone.EMPTY));
        }

        @Override
        protected MapCodec<? extends Block> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(STONE);
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                  InteractionHand hand, BlockHitResult hit) {
            FrameStone stone = FrameStone.of(stack);
            if (stone == FrameStone.EMPTY || state.getValue(STONE) != FrameStone.EMPTY || level.dimension() == DungeonManager.DUNGEON) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            if (level instanceof ServerLevel server) {
                server.setBlock(pos, state.setValue(STONE, stone), 3);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.8F + stone.ordinal() * 0.2F);
                PortalRing.check(server, pos, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level.dimension() == DungeonManager.DUNGEON) return InteractionResult.PASS;
            if (level instanceof ServerLevel server) {
                FrameStone stone = state.getValue(STONE);
                if (stone != FrameStone.EMPTY) {
                    server.setBlock(pos, state.setValue(STONE, FrameStone.EMPTY), 3);
                    player.getInventory().placeItemBackInInventory(stone.stone.stack(1));
                    server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
                } else {
                    PortalRing.help(server, pos, player);
                }
            }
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

    private DungeonBlocks() {}
}
