package dev.livingadventurers.industry.machine;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.RollingRecipe;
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
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Optional;

/** Automated RF Induction Rolling Mill: turns ingots into plates (30 RF/t, 40 ticks base) with rear-face Addons. */
public class InductionMillBlockEntity extends AbstractPoweredMachineBlockEntity {
    public static final int BASE_CAPACITY = 50_000;
    public static final int BASE_RECEIVE = 1_000;
    public static final int BASE_RF_TICK = 30;
    public static final int BASE_TICKS = 40;
    public static final int DATA_COUNT = 9;

    private final SimpleContainer inv = new SimpleContainer(2) {
        @Override public void setChanged() { super.setChanged(); InductionMillBlockEntity.this.setChanged(); }
        @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(InductionMillBlockEntity.this, player); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return slot == 0; }
    };

    private final IItemHandler itemHandler = new IItemHandler() {
        @Override public int getSlots() { return 2; }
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
            if (slot != 1 || amount <= 0) return ItemStack.EMPTY;
            ItemStack cur = inv.getItem(1);
            if (cur.isEmpty()) return ItemStack.EMPTY;
            int take = Math.min(amount, cur.getCount());
            ItemStack out = cur.copyWithCount(take);
            if (!simulate) { cur.shrink(take); inv.setChanged(); }
            return out;
        }
    };

    private final RecipeManager.CachedCheck<SingleRecipeInput, RollingRecipe> recipeCheck =
            RecipeManager.createCheck(IndustryRegistry.ROLLING.get());
    private float progress;
    private int currentTotal = BASE_TICKS;
    private int currentRfTick = BASE_RF_TICK;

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

    public InductionMillBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.INDUCTION_MILL_BE.get(), pos, state, BASE_CAPACITY, BASE_RECEIVE);
    }

    public IItemHandler itemHandler() { return itemHandler; }
    public ItemStack inputItem() { return inv.getItem(0); }
    public float progressFraction() { return Math.min(1.0F, progress / Math.max(1, currentTotal)); }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.induction_rolling_mill");
    }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new InductionMillMenu(id, playerInv, inv, data, this);
    }

    @Override
    public void dropInventory(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, inv);
    }

    private static boolean fits(ItemStack out, ItemStack made) {
        if (out.isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(out, made) && out.getCount() + made.getCount() <= out.getMaxStackSize();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, InductionMillBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;

        ItemStack in = be.inv.getItem(0);
        Optional<RecipeHolder<RollingRecipe>> opt = in.isEmpty() ? Optional.empty()
                : be.recipeCheck.getRecipeFor(new SingleRecipeInput(in), level);

        boolean prevWorking = be.working;
        be.currentRfTick = Math.max(5, (int) Math.round(BASE_RF_TICK * be.addons.energyMultiplier()));

        if (opt.isPresent()) {
            RollingRecipe recipe = opt.get().value();
            ItemStack outItem = recipe.result().copy();
            int ticks = Math.max(10, recipe.ticks() / 2);
            be.currentTotal = ticks;
            if (fits(be.inv.getItem(1), outItem) && be.energy.getEnergyStored() >= be.currentRfTick) {
                be.energy.consumeEnergyInternal(be.currentRfTick);
                be.progress += (float) be.addons.speedMultiplier();
                be.working = true;
                if (level.getGameTime() % 10 == 0) {
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.65, pos.getZ() + 0.5,
                            2, 0.18, 0.08, 0.18, 0.02);
                }
                if (level.getGameTime() % 16 == 0) {
                    dev.livingadventurers.industry.IndustrySounds.playInductionMillHum(sl, pos, be.volumeFraction());
                }
                if (be.progress >= ticks) {
                    be.progress = 0.0F;
                    if (be.addons.bonusChance() > 0.0F && sl.random.nextFloat() < be.addons.bonusChance()
                            && fits(be.inv.getItem(1), outItem.copyWithCount(outItem.getCount() + 1))) {
                        outItem.grow(1);
                    }
                    ItemStack curOut = be.inv.getItem(1);
                    if (curOut.isEmpty()) be.inv.setItem(1, outItem);
                    else curOut.grow(outItem.getCount());
                    in.shrink(1);
                    be.inv.setChanged();
                    sl.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.25F, 1.35F);
                }
                be.setChanged();
            } else {
                be.working = false;
            }
        } else {
            be.working = false;
            if (be.progress > 0.0F) {
                be.progress = 0.0F;
                be.setChanged();
            }
        }

        if (prevWorking != be.working || (be.working && level.getGameTime() % 4 == 0)) {
            be.syncToClient();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        NonNullList<ItemStack> list = NonNullList.withSize(2, ItemStack.EMPTY);
        for (int i = 0; i < 2; i++) list.set(i, inv.getItem(i));
        ContainerHelper.saveAllItems(tag, list, registries);
        tag.putFloat("Progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NonNullList<ItemStack> list = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, list, registries);
        for (int i = 0; i < 2; i++) inv.setItem(i, list.get(i));
        progress = tag.getFloat("Progress");
    }

    @Override
    protected void writeClientTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeClientTag(tag, registries);
        if (!inv.getItem(0).isEmpty()) tag.put("In", inv.getItem(0).save(registries));
        tag.putFloat("Prog", progressFraction());
    }

    @Override
    protected void readClientTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.readClientTag(tag, registries);
        inv.setItem(0, tag.contains("In") ? ItemStack.parseOptional(registries, tag.getCompound("In")) : ItemStack.EMPTY);
        progress = tag.getFloat("Prog") * currentTotal;
    }
}
