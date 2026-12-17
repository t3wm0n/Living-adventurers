package dev.livingadventurers.industry;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

public class HandRollingMillBlockEntity extends BlockEntity {
    private ItemStack workpiece = ItemStack.EMPTY;
    private int progress;
    private int totalTicks = 80;
    private int activeTicks;
    private int idleTicks;
    private boolean cranking;
    private float rollerAngle;
    private float prevRollerAngle;
    @Nullable
    private UUID operator;

    public HandRollingMillBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.HAND_ROLLING_MILL_BE.get(), pos, state);
    }

    public ItemStack workpiece() {
        return workpiece;
    }

    public float progressFraction() {
        return totalTicks <= 0 ? 0.0F : Math.min(1.0F, (float) progress / totalTicks);
    }

    public float interpolatedRollerAngle(float partialTick) {
        return Mth.lerp(partialTick, prevRollerAngle, rollerAngle);
    }

    public boolean canInsert(Level level, ItemStack stack) {
        return findRecipe(level, stack).isPresent();
    }

    private static Optional<RollingRecipe> findRecipe(Level level, ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        return level.getRecipeManager()
                .getRecipeFor(IndustryRegistry.ROLLING.get(), new SingleRecipeInput(stack), level)
                .map(RecipeHolder::value);
    }

    public void insert(ItemStack fromHand, Player player) {
        if (level == null || !workpiece.isEmpty()) return;
        Optional<RollingRecipe> opt = findRecipe(level, fromHand);
        if (opt.isEmpty()) return;
        workpiece = fromHand.copyWithCount(1);
        if (!player.isCreative()) fromHand.shrink(1);
        progress = 0;
        totalTicks = Math.max(20, opt.get().ticks());
        activeTicks = 0;
        idleTicks = 0;
        cranking = false;
        operator = player.getUUID();
        level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 0.9F);
        sync();
    }

    public void takeOut(Player player) {
        if (level == null || workpiece.isEmpty()) return;
        ItemStack out = workpiece;
        workpiece = ItemStack.EMPTY;
        progress = 0;
        activeTicks = 0;
        idleTicks = 0;
        cranking = false;
        if (!player.getInventory().add(out)) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.9, worldPosition.getZ() + 0.5, out);
        }
        level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 1.0F);
        sync();
    }

    /** Called every ~4 ticks while the player holds RMB on the mill (or clicks repeatedly). */
    public void crank(Player player) {
        if (workpiece.isEmpty()) return;
        boolean wasCranking = cranking;
        activeTicks = 9;
        idleTicks = 0;
        cranking = true;
        operator = player.getUUID();
        if (!wasCranking) sync();
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, HandRollingMillBlockEntity be) {
        be.prevRollerAngle = be.rollerAngle;
        if (be.cranking && !be.workpiece.isEmpty()) {
            be.rollerAngle += 18.0F;
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HandRollingMillBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || be.workpiece.isEmpty()) {
            if (be.cranking) {
                be.cranking = false;
                be.sync();
            }
            return;
        }

        if (be.activeTicks > 0) {
            be.activeTicks--;
            be.progress++;
            be.rollerAngle = (be.rollerAngle + 18.0F) % 360.0F;
            be.cranking = true;

            if (be.progress % 10 == 0) {
                sl.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.35F,
                        0.85F + 0.35F * be.progressFraction());
                sl.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.62, pos.getZ() + 0.5,
                        3, 0.16, 0.05, 0.16, 0.03);
            }

            if (be.progress % 4 == 0) {
                be.sync();
                ServerPlayer player = be.operator == null ? null : sl.getServer().getPlayerList().getPlayer(be.operator);
                if (player != null && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 36.0) {
                    int pct = Math.min(100, be.progress * 100 / Math.max(1, be.totalTicks));
                    int filled = pct / 10;
                    String bar = "|".repeat(filled) + ".".repeat(10 - filled);
                    player.displayClientMessage(Component.translatable("msg.livingadventurers.rolling_mill.progress", bar, pct)
                            .withStyle(ChatFormatting.GOLD), true);
                }
            }

            if (be.progress >= be.totalTicks) {
                Optional<RollingRecipe> opt = findRecipe(level, be.workpiece);
                if (opt.isPresent()) {
                    ItemStack result = opt.get().result().copy();
                    be.workpiece = ItemStack.EMPTY;
                    be.progress = 0;
                    be.activeTicks = 0;
                    be.idleTicks = 0;
                    be.cranking = false;
                    ServerPlayer player = be.operator == null ? null : sl.getServer().getPlayerList().getPlayer(be.operator);
                    if (player != null && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 36.0) {
                        if (!player.getInventory().add(result)) {
                            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5, result);
                        }
                        player.displayClientMessage(Component.translatable("msg.livingadventurers.rolling_mill.done", result.getHoverName())
                                .withStyle(ChatFormatting.GREEN), true);
                    } else {
                        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5, result);
                    }
                    sl.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.55F, 1.25F);
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5,
                            6, 0.2, 0.15, 0.2, 0.02);
                    be.sync();
                } else {
                    be.progress = 0;
                    be.cranking = false;
                    be.sync();
                }
            }
        } else {
            if (be.cranking) {
                be.cranking = false;
                be.sync();
            }
            if (be.progress > 0 && ++be.idleTicks > 100 && be.idleTicks % 4 == 0) {
                be.progress = Math.max(0, be.progress - 2);
                be.sync();
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!workpiece.isEmpty()) tag.put("Workpiece", workpiece.save(registries));
        tag.putInt("Progress", progress);
        tag.putInt("TotalTicks", totalTicks);
        tag.putBoolean("Cranking", cranking);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        workpiece = tag.contains("Workpiece") ? ItemStack.parseOptional(registries, tag.getCompound("Workpiece")) : ItemStack.EMPTY;
        progress = tag.getInt("Progress");
        totalTicks = Math.max(20, tag.getInt("TotalTicks"));
        cranking = tag.getBoolean("Cranking");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        loadAdditional(tag, registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
