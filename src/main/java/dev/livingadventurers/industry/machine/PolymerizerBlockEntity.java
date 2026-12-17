package dev.livingadventurers.industry.machine;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Optional;

public class PolymerizerBlockEntity extends AbstractPoweredMachineBlockEntity {
    public static final int BASE_CAPACITY = 250_000;
    public static final int BASE_RECEIVE = 5_000;
    public static final int SIZE = 3; // 0, 1 = inputs, 2 = output cartridge
    public static final int DATA_COUNT = 9;

    private final SimpleContainer inv = new SimpleContainer(SIZE) {
        @Override public void setChanged() { super.setChanged(); PolymerizerBlockEntity.this.setChanged(); }
        @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(PolymerizerBlockEntity.this, player); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return slot == 0 || slot == 1; }
    };

    private final IItemHandler itemHandler = new IItemHandler() {
        @Override public int getSlots() { return SIZE; }
        @Nonnull @Override public ItemStack getStackInSlot(int slot) { return inv.getItem(slot); }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public boolean isItemValid(int slot, @Nonnull ItemStack stack) { return slot == 0 || slot == 1; }

        @Nonnull @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            if ((slot != 0 && slot != 1) || stack.isEmpty()) return stack;
            ItemStack cur = inv.getItem(slot);
            if (cur.isEmpty()) {
                int move = Math.min(stack.getCount(), stack.getMaxStackSize());
                if (!simulate) { inv.setItem(slot, stack.copyWithCount(move)); inv.setChanged(); }
                return move == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - move);
            }
            if (!ItemStack.isSameItemSameComponents(cur, stack)) return stack;
            int room = cur.getMaxStackSize() - cur.getCount();
            if (room <= 0) return stack;
            int move = Math.min(room, stack.getCount());
            if (!simulate) { cur.grow(move); inv.setChanged(); }
            return move == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - move);
        }

        @Nonnull @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot != 2 || amount <= 0) return ItemStack.EMPTY;
            ItemStack cur = inv.getItem(2);
            if (cur.isEmpty()) return ItemStack.EMPTY;
            int take = Math.min(amount, cur.getCount());
            ItemStack out = cur.copyWithCount(take);
            if (!simulate) { cur.shrink(take); inv.setChanged(); }
            return out;
        }
    };

    private final RecipeManager.CachedCheck<PolymerizingInput, PolymerizingRecipe> recipeCheck =
            RecipeManager.createCheck(IndustryRegistry.POLYMERIZING.get());
    private float progress;
    private int currentTotal = 100;
    private int currentRfTick = 400;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> EnergyUtil.lo16(energy.getEnergyStored());
                case 1 -> EnergyUtil.hi16(energy.getEnergyStored());
                case 2 -> EnergyUtil.lo16(energy.getMaxEnergyStored());
                case 3 -> EnergyUtil.hi16(energy.getMaxEnergyStored());
                case 4 -> Math.min(1000, (int) (1000.0F * progress / Math.max(1, currentTotal)));
                case 5 -> currentRfTick;
                case 6 -> addons.pack();
                case 7 -> working ? 1 : 0;
                case 8 -> soundVolumeStep();
                default -> 0;
            };
        }

        @Override public void set(int i, int value) {}
        @Override public int getCount() { return DATA_COUNT; }
    };

    public PolymerizerBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.POLYMERIZER_BE.get(), pos, state, BASE_CAPACITY, BASE_RECEIVE);
    }

    public IItemHandler itemHandler() { return itemHandler; }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.polymerizer");
    }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new PolymerizerMenu(id, playerInv, inv, data, this);
    }

    @Override
    public void dropInventory(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, inv);
    }

    private static boolean fits(ItemStack out, ItemStack made) {
        if (out.isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(out, made) && out.getCount() + made.getCount() <= out.getMaxStackSize();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PolymerizerBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        PolymerizingInput in = new PolymerizingInput(be.inv);
        Optional<RecipeHolder<PolymerizingRecipe>> opt = in.isEmpty() ? Optional.empty() : be.recipeCheck.getRecipeFor(in, level);

        boolean prevWorking = be.working;
        if (opt.isPresent()) {
            PolymerizingRecipe recipe = opt.get().value();
            be.currentTotal = Math.max(20, recipe.ticks());
            be.currentRfTick = Math.max(20, (int) Math.round(recipe.rfPerTick() * be.addons.energyMultiplier()));

            if (fits(be.inv.getItem(2), recipe.result()) && be.energy.getEnergyStored() >= be.currentRfTick) {
                be.energy.consumeEnergyInternal(be.currentRfTick);
                be.progress += (float) be.addons.speedMultiplier();
                be.working = true;
                if (level.getGameTime() % 8 == 0) {
                    sl.sendParticles(ParticleTypes.WITCH, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                            2, 0.16, 0.08, 0.16, 0.01);
                }
                if (level.getGameTime() % 18 == 0) {
                    dev.livingadventurers.industry.IndustrySounds.playPolymerizerWork(sl, pos, be.volumeFraction());
                }
                if (be.progress >= be.currentTotal) {
                    be.progress = 0.0F;
                    ItemStack made = recipe.result().copy();
                    if (be.addons.bonusChance() > 0.0F && sl.random.nextFloat() < be.addons.bonusChance()
                            && fits(be.inv.getItem(2), made.copyWithCount(made.getCount() + 1))) {
                        made.grow(1);
                    }
                    ItemStack curOut = be.inv.getItem(2);
                    if (curOut.isEmpty()) be.inv.setItem(2, made);
                    else curOut.grow(made.getCount());
                    recipe.consumeFrom(be.inv);
                    be.inv.setChanged();
                    sl.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.5F, 1.35F);
                }
                be.setChanged();
            } else {
                be.working = false;
            }
        } else {
            be.working = false;
            if (be.progress > 0.0F) { be.progress = 0.0F; be.setChanged(); }
        }

        if (prevWorking != be.working) be.syncToClient();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        NonNullList<ItemStack> list = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        for (int i = 0; i < SIZE; i++) list.set(i, inv.getItem(i));
        ContainerHelper.saveAllItems(tag, list, registries);
        tag.putFloat("Progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NonNullList<ItemStack> list = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, list, registries);
        for (int i = 0; i < SIZE; i++) inv.setItem(i, list.get(i));
        progress = tag.getFloat("Progress");
    }
}
