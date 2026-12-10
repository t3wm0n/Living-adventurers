package dev.livingadventurers.abyss;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class EternalCauldronBlock extends BaseEntityBlock {
    public static final MapCodec<EternalCauldronBlock> CODEC = simpleCodec(EternalCauldronBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(
            Shapes.join(box(0.5, 3, 0.5, 15.5, 16, 15.5), box(2.5, 4, 2.5, 13.5, 16, 13.5), BooleanOp.ONLY_FIRST),
            box(1, 0, 1, 4, 3, 4), box(12, 0, 1, 15, 3, 4), box(1, 0, 12, 4, 3, 15), box(12, 0, 12, 15, 3, 15));

    public EternalCauldronBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EternalCauldronBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, AbyssRegistry.ETERNAL_CAULDRON_BE.get(), EternalCauldronBlockEntity::serverTick);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(level.getBlockEntity(pos) instanceof EternalCauldronBlockEntity be) || be.amount() <= 0) return;
        if (entity.getY() > pos.getY() + (4.0 + 2.5 * be.amount()) / 16.0) return;
        switch (be.fluid()) {
            case LAVA -> entity.lavaHurt();
            case WATER -> {
                if (entity.isOnFire() && !level.isClientSide) entity.clearFire();
            }
            case ICHOR, FLUX, SNOW -> entity.makeStuckInBlock(state, new Vec3(0.75, 0.9, 0.75));
            default -> { }
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof EternalCauldronBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!interact(stack, level, pos, player, hand, be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean interact(ItemStack stack, Level level, BlockPos pos, Player player, InteractionHand hand, EternalCauldronBlockEntity be) {
        CauldronFluid fluid = be.fluid();
        int amount = be.amount();
        if (stack.is(Items.BUCKET)) {
            if (amount < EternalCauldronBlockEntity.MAX || fluid == CauldronFluid.EMPTY || fluid == CauldronFluid.ICHOR) return false;
            if (be.ichorAdded() > 0) {
                player.displayClientMessage(Component.translatable("msg.livingadventurers.cauldron.busy"), true);
                return true;
            }
            ItemStack filled = switch (fluid) {
                case WATER -> new ItemStack(Items.WATER_BUCKET);
                case LAVA -> new ItemStack(Items.LAVA_BUCKET);
                case SNOW -> new ItemStack(Items.POWDER_SNOW_BUCKET);
                default -> new ItemStack(AbyssRegistry.FLUX_BUCKET.get());
            };
            if (!level.isClientSide) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, filled));
                be.set(CauldronFluid.EMPTY, 0);
                sound(level, pos, fluid == CauldronFluid.LAVA ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL);
            }
            return true;
        }
        CauldronFluid poured = stack.is(Items.WATER_BUCKET) ? CauldronFluid.WATER
                : stack.is(Items.LAVA_BUCKET) ? CauldronFluid.LAVA
                : stack.is(Items.POWDER_SNOW_BUCKET) ? CauldronFluid.SNOW : null;
        if (poured != null) {
            if (fluid != CauldronFluid.EMPTY) return false;
            if (!level.isClientSide) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
                be.set(poured, EternalCauldronBlockEntity.MAX);
                sound(level, pos, poured == CauldronFluid.LAVA ? SoundEvents.BUCKET_EMPTY_LAVA : SoundEvents.BUCKET_EMPTY);
            }
            return true;
        }
        if (stack.is(Items.GLASS_BOTTLE)) {
            ItemStack filled;
            if (fluid == CauldronFluid.WATER && amount > 0) filled = PotionContents.createItemStack(Items.POTION, Potions.WATER);
            else if (fluid == CauldronFluid.ICHOR && amount > 0) filled = new ItemStack(AbyssRegistry.ICHOR.get());
            else return false;
            if (!level.isClientSide) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, filled));
                be.set(fluid, amount - 1);
                sound(level, pos, SoundEvents.BOTTLE_FILL);
            }
            return true;
        }
        if (stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)) {
            if (amount >= EternalCauldronBlockEntity.MAX || fluid != CauldronFluid.EMPTY && fluid != CauldronFluid.WATER) return false;
            if (!level.isClientSide) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
                be.set(CauldronFluid.WATER, amount + 1);
                sound(level, pos, SoundEvents.BOTTLE_EMPTY);
            }
            return true;
        }
        if (stack.is(AbyssRegistry.ICHOR.get())) {
            boolean toLava = fluid == CauldronFluid.LAVA && amount == EternalCauldronBlockEntity.MAX && be.ichorAdded() < 4;
            boolean toStore = (fluid == CauldronFluid.EMPTY || fluid == CauldronFluid.ICHOR) && amount < EternalCauldronBlockEntity.MAX;
            if (!toLava && !toStore) return false;
            if (!level.isClientSide) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
                if (toLava) be.addIchorBottle();
                else be.set(CauldronFluid.ICHOR, amount + 1);
                sound(level, pos, SoundEvents.BOTTLE_EMPTY);
            }
            return true;
        }
        return false;
    }

    private static void sound(Level level, BlockPos pos, SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
    }
}
