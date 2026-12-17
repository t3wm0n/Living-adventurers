package dev.livingadventurers.industry.machine;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ItemParticleOption;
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
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Optional;

/** 1 -> 4 RF Ore Fragmentator: doubles raw ores into dusts + secondary byproducts & boss trophy fragmentation. */
public class FragmentatorBlockEntity extends AbstractPoweredMachineBlockEntity {
    public static final int BASE_CAPACITY = 80_000;
    public static final int BASE_RECEIVE = 1_500;
    public static final int SIZE = 5; // slot 0 = input, slots 1..4 = 2x2 output grid
    public static final int DATA_COUNT = 9;

    private final SimpleContainer inv = new SimpleContainer(SIZE) {
        @Override public void setChanged() { super.setChanged(); FragmentatorBlockEntity.this.setChanged(); }
        @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(FragmentatorBlockEntity.this, player); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return slot == 0; }
    };

    private final IItemHandler itemHandler = new IItemHandler() {
        @Override public int getSlots() { return SIZE; }
        @Nonnull @Override public ItemStack getStackInSlot(int slot) { return inv.getItem(slot); }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public boolean isItemValid(int slot, @Nonnull ItemStack stack) { return slot == 0; }

        @Nonnull @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            if (slot != 0 || stack.isEmpty()) return stack;
            ItemStack cur = inv.getItem(0);
            if (cur.isEmpty()) {
                int move = Math.min(stack.getCount(), stack.getMaxStackSize());
                if (!simulate) { inv.setItem(0, stack.copyWithCount(move)); inv.setChanged(); }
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
            if (slot < 1 || slot >= SIZE || amount <= 0) return ItemStack.EMPTY;
            ItemStack cur = inv.getItem(slot);
            if (cur.isEmpty()) return ItemStack.EMPTY;
            int take = Math.min(amount, cur.getCount());
            ItemStack out = cur.copyWithCount(take);
            if (!simulate) { cur.shrink(take); inv.setChanged(); }
            return out;
        }
    };

    private final RecipeManager.CachedCheck<SingleRecipeInput, FragmentingRecipe> recipeCheck =
            RecipeManager.createCheck(IndustryRegistry.FRAGMENTING.get());
    private float progress;
    private int currentTotal = 60;
    private int currentRfTick = 40;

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

    public FragmentatorBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.FRAGMENTATOR_BE.get(), pos, state, BASE_CAPACITY, BASE_RECEIVE);
    }

    public IItemHandler itemHandler() { return itemHandler; }
    public ItemStack inputItem() { return inv.getItem(0); }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.fragmentator");
    }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new FragmentatorMenu(id, playerInv, inv, data, this);
    }

    @Override
    public void dropInventory(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, inv);
    }

    private boolean canFitPrimary(ItemStack primary) {
        for (int i = 1; i < SIZE; i++) {
            ItemStack cur = inv.getItem(i);
            if (cur.isEmpty()) return true;
            if (ItemStack.isSameItemSameComponents(cur, primary) && cur.getCount() + primary.getCount() <= cur.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }

    private void insertOutput(ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack rem = stack.copy();
        for (int i = 1; i < SIZE && !rem.isEmpty(); i++) {
            ItemStack cur = inv.getItem(i);
            if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, rem)) {
                int move = Math.min(rem.getCount(), cur.getMaxStackSize() - cur.getCount());
                if (move > 0) {
                    cur.grow(move);
                    rem.shrink(move);
                }
            }
        }
        for (int i = 1; i < SIZE && !rem.isEmpty(); i++) {
            if (inv.getItem(i).isEmpty()) {
                inv.setItem(i, rem.copy());
                rem = ItemStack.EMPTY;
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FragmentatorBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;

        ItemStack in = be.inv.getItem(0);
        Optional<RecipeHolder<FragmentingRecipe>> opt = in.isEmpty() ? Optional.empty()
                : be.recipeCheck.getRecipeFor(new SingleRecipeInput(in), level);

        boolean prevWorking = be.working;
        if (opt.isPresent()) {
            FragmentingRecipe recipe = opt.get().value();
            be.currentTotal = Math.max(10, recipe.ticks());
            be.currentRfTick = Math.max(5, (int) Math.round(recipe.rfPerTick() * be.addons.energyMultiplier()));

            if (be.canFitPrimary(recipe.primary()) && be.energy.getEnergyStored() >= be.currentRfTick) {
                be.energy.consumeEnergyInternal(be.currentRfTick);
                be.progress += (float) be.addons.speedMultiplier();
                be.working = true;
                if (level.getGameTime() % 6 == 0) {
                    sl.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, in),
                            pos.getX() + 0.5, pos.getY() + 0.88, pos.getZ() + 0.5, 3, 0.14, 0.06, 0.14, 0.05);
                }
                if (level.getGameTime() % 14 == 0) {
                    dev.livingadventurers.industry.IndustrySounds.playFragmentatorWork(sl, pos, be.volumeFraction());
                }
                if (be.progress >= be.currentTotal) {
                    be.progress = 0.0F;
                    be.insertOutput(recipe.primary());
                    float resBoost = be.addons.bonusChance();
                    for (FragmentingRecipe.BonusOutput sec : recipe.secondaries()) {
                        float chance = Math.min(1.0F, sec.chance() + resBoost);
                        if (sl.random.nextFloat() < chance) {
                            be.insertOutput(sec.stack());
                        }
                    }
                    in.shrink(1);
                    be.inv.setChanged();
                }
                be.setChanged();
            } else {
                be.working = false;
            }
        } else {
            be.working = false;
            be.currentRfTick = Math.max(5, (int) Math.round(40 * be.addons.energyMultiplier()));
            if (be.progress > 0.0F) {
                be.progress = 0.0F;
                be.setChanged();
            }
        }

        if (prevWorking != be.working) {
            be.syncToClient();
        }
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

    @Override
    protected void writeClientTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeClientTag(tag, registries);
        if (!inv.getItem(0).isEmpty()) tag.put("In", inv.getItem(0).save(registries));
    }

    @Override
    protected void readClientTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.readClientTag(tag, registries);
        inv.setItem(0, tag.contains("In") ? ItemStack.parseOptional(registries, tag.getCompound("In")) : ItemStack.EMPTY);
    }
}
