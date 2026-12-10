package dev.livingadventurers.alchemy;

import com.mojang.serialization.MapCodec;
import dev.livingadventurers.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.LevelReader;

/** Cauldron holding the grandmother's brew: shakes while brewing, then can be bottled three times. */
public class GrannyCauldron extends Block {
    public static final MapCodec<GrannyCauldron> CODEC = simpleCodec(GrannyCauldron::new);
    public static final IntegerProperty SHAKE = IntegerProperty.create("shake", 0, 2);
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 30);
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 1, 3);
    private static final int STEP = 3;

    public GrannyCauldron(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SHAKE, 0).setValue(AGE, 30).setValue(LEVEL, 3));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAKE, AGE, LEVEL);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(Items.CAULDRON);
    }

    public static void start(ServerLevel level, BlockPos pos) {
        BlockState state = ModRegistry.GRANNY_CAULDRON.get().defaultBlockState().setValue(SHAKE, 1).setValue(AGE, 0).setValue(LEVEL, 3);
        level.setBlock(pos, state, 3);
        level.scheduleTick(pos, state.getBlock(), STEP);
        level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1.0F, 0.6F);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(SHAKE) == 0) return;
        int age = state.getValue(AGE) + 1;
        double x = pos.getX() + 0.5, y = pos.getY() + 1.0, z = pos.getZ() + 0.5;
        if (age >= 30) {
            level.setBlock(pos, state.setValue(SHAKE, 0).setValue(AGE, 30).setValue(LEVEL, 3), 3);
            level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.4F, 1.6F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y, z, 25, 0.3, 0.3, 0.3, 0.1);
            level.sendParticles(ParticleTypes.END_ROD, x, y, z, 12, 0.2, 0.4, 0.2, 0.05);
            return;
        }
        level.setBlock(pos, state.setValue(AGE, age).setValue(SHAKE, state.getValue(SHAKE) == 1 ? 2 : 1), 3);
        level.sendParticles(ParticleTypes.BUBBLE_POP, x, y, z, 4, 0.3, 0.05, 0.3, 0.02);
        level.sendParticles(ParticleTypes.SMOKE, x, y + 0.2, z, 2, 0.25, 0.1, 0.25, 0.01);
        if (age % 4 == 0) level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.8F, 0.8F);
        level.scheduleTick(pos, this, STEP);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.GLASS_BOTTLE)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (state.getValue(SHAKE) != 0) {
            if (level.isClientSide) player.displayClientMessage(Component.translatable("alchemy.livingadventurers.brewing"), true);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level instanceof ServerLevel server) {
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(ModRegistry.GRANNY_ELIXIR.get())));
            server.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            int left = state.getValue(LEVEL) - 1;
            server.setBlock(pos, left <= 0 ? Blocks.CAULDRON.defaultBlockState() : state.setValue(LEVEL, left), 3);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
