package dev.livingadventurers.industry.energy;

import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import javax.annotation.Nullable;

/** Burns magestones and Abyssal reagents to produce 128-256 RF/t cleanly. */
public class AbyssalGeneratorBlockEntity extends EnergyMachineBlockEntity {
    public static final int CAPACITY = 150_000;
    public static final int MAX_OUT = 1_000;
    public static final int MENU_DATA_COUNT = 9;

    public record FuelSpec(int rfPerTick, int durationTicks) {}

    private final SimpleContainer inv = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            AbyssalGeneratorBlockEntity.this.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return Container.stillValidBlockEntity(AbyssalGeneratorBlockEntity.this, player);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return fuelFor(stack) != null;
        }
    };
    private final IItemHandler itemHandler = new InvWrapper(inv);
    private final IEnergyStorage extractOnly;

    private int burnLeft;
    private int burnTotal;
    private int burnRate;

    private final ContainerData genData = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> EnergyUtil.lo16(energy.getEnergyStored());
                case 1 -> EnergyUtil.hi16(energy.getEnergyStored());
                case 2 -> EnergyUtil.lo16(energy.getMaxEnergyStored());
                case 3 -> EnergyUtil.hi16(energy.getMaxEnergyStored());
                case 4 -> burnLeft > 0 ? burnRate : 0;
                case 5 -> burnTotal <= 0 ? 0 : (int) (1000L * burnLeft / burnTotal);
                case 6 -> burnLeft;
                case 7 -> burnTotal;
                case 8 -> soundVolume;
                default -> 0;
            };
        }

        @Override
        public void set(int i, int value) {}

        @Override
        public int getCount() {
            return MENU_DATA_COUNT;
        }
    };

    public AbyssalGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.ABYSSAL_GENERATOR_BE.get(), pos, state, CAPACITY, 0, MAX_OUT);
        this.extractOnly = energy.view(false, true);
    }

    @Nullable
    public static FuelSpec fuelFor(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (stack.is(ModRegistry.MAGESTONE.get())) return new FuelSpec(128, 200);
        if (stack.is(ModRegistry.PURE_MAGESTONE.get()) || stack.is(ModRegistry.ABYSSAL_SHARD.get())) return new FuelSpec(192, 400);
        if (stack.is(ModRegistry.TRUE_MAGESTONE.get()) || stack.is(AbyssRegistry.ICHOR.get())) return new FuelSpec(256, 800);
        if (stack.is(ModRegistry.BLACK_MAGESTONE.get())) return new FuelSpec(256, 1200);
        if (stack.is(AbyssRegistry.POWER_CELL.get())) return new FuelSpec(256, 2400);
        return null;
    }

    public Container fuelContainer() {
        return inv;
    }

    public IItemHandler itemHandler() {
        return itemHandler;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.abyssal_generator");
    }

    @Nullable
    @Override
    public IEnergyStorage energyForSide(@Nullable Direction side) {
        return extractOnly;
    }

    @Override
    public void dropExtraInventory(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, inv);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new AbyssalGeneratorMenu(id, playerInv, inv, genData, this);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AbyssalGeneratorBlockEntity be) {
        if (level.isClientSide()) return;
        boolean dirty = false;

        if (be.burnLeft <= 0 && be.energy.getEnergyStored() < be.energy.getMaxEnergyStored()) {
            ItemStack fuel = be.inv.getItem(0);
            FuelSpec spec = fuelFor(fuel);
            if (spec != null) {
                fuel.shrink(1);
                be.inv.setChanged();
                be.burnTotal = spec.durationTicks();
                be.burnLeft = spec.durationTicks();
                be.burnRate = spec.rfPerTick();
                dirty = true;
            }
        }

        boolean lit = be.burnLeft > 0;
        if (lit) {
            be.burnLeft--;
            be.energy.addEnergyInternal(be.burnRate);
            if (level.getGameTime() % 30 == 0 && level instanceof net.minecraft.server.level.ServerLevel sl) {
                dev.livingadventurers.industry.IndustrySounds.playGeneratorHum(sl, pos, 0.85F, be.volumeFraction());
            }
            dirty = true;
            if (level instanceof ServerLevel sl && level.getGameTime() % 8 == 0) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                        2, 0.22, 0.08, 0.22, 0.015);
            }
        } else if (be.burnRate != 0) {
            be.burnRate = 0;
            be.burnTotal = 0;
            dirty = true;
        }

        if (be.energy.getEnergyStored() > 0) {
            EnergyUtil.pushEnergy(level, pos, be.energy, MAX_OUT, d -> true);
        }

        if (state.hasProperty(AbyssalGeneratorBlock.LIT) && state.getValue(AbyssalGeneratorBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(AbyssalGeneratorBlock.LIT, lit), 3);
            dirty = true;
        }
        if (dirty) be.setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        NonNullList<ItemStack> list = NonNullList.withSize(1, ItemStack.EMPTY);
        list.set(0, inv.getItem(0));
        ContainerHelper.saveAllItems(tag, list, registries);
        tag.putInt("BurnLeft", burnLeft);
        tag.putInt("BurnTotal", burnTotal);
        tag.putInt("BurnRate", burnRate);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NonNullList<ItemStack> list = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, list, registries);
        inv.setItem(0, list.get(0));
        burnLeft = tag.getInt("BurnLeft");
        burnTotal = tag.getInt("BurnTotal");
        burnRate = tag.getInt("BurnRate");
    }
}
