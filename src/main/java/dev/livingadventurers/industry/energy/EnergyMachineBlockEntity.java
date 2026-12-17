package dev.livingadventurers.industry.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

import javax.annotation.Nullable;

/** Base BlockEntity for Stage 2 RF generators and energy storage cells. */
public abstract class EnergyMachineBlockEntity extends BlockEntity implements MenuProvider {
    public static final int DATA_COUNT = 10;

    // Status codes synced to EnergyMachineScreen
    public static final int STATUS_IDLE = 0;
    public static final int STATUS_SOLAR_CLEAR = 1;
    public static final int STATUS_SOLAR_RAIN = 2;
    public static final int STATUS_SOLAR_NIGHT = 3;
    public static final int STATUS_SOLAR_BLOCKED = 4;
    public static final int STATUS_STORM_THUNDER = 5;
    public static final int STATUS_STORM_RAIN = 6;
    public static final int STATUS_STORM_ALTITUDE = 7;
    public static final int STATUS_STORM_LOW = 8;
    public static final int STATUS_TURBINE_ACTIVE = 9;
    public static final int STATUS_TURBINE_NO_VENT = 10;
    public static final int STATUS_TURBINE_COLD = 11;
    public static final int STATUS_CELL_READY = 12;

    protected final ModEnergyStorage energy;
    protected int currentRate;
    protected int statusCode;
    protected int extraInfo;
    protected int sideFlags;
    protected int soundVolume = 4;

    protected final ContainerData menuData = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> EnergyUtil.lo16(energy.getEnergyStored());
                case 1 -> EnergyUtil.hi16(energy.getEnergyStored());
                case 2 -> EnergyUtil.lo16(energy.getMaxEnergyStored());
                case 3 -> EnergyUtil.hi16(energy.getMaxEnergyStored());
                case 4 -> EnergyUtil.lo16(currentRate);
                case 5 -> EnergyUtil.hi16(currentRate);
                case 6 -> statusCode;
                case 7 -> extraInfo;
                case 8 -> sideFlags;
                case 9 -> soundVolume;
                default -> 0;
            };
        }

        @Override
        public void set(int i, int value) {}

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    protected EnergyMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
                                       int capacity, int maxReceive, int maxExtract) {
        super(type, pos, state);
        this.energy = new ModEnergyStorage(capacity, maxReceive, maxExtract, this::onEnergyChanged);
    }

    protected void onEnergyChanged() {
        setChanged();
    }

    public int soundVolumeStep() { return Math.max(0, Math.min(4, soundVolume)); }
    public float volumeFraction() { return soundVolumeStep() * 0.25F; }
    public void cycleSoundVolume() { soundVolume = (soundVolume + 4) % 5; setChanged(); }

    public ModEnergyStorage energy() {
        return energy;
    }

    @Nullable
    public abstract IEnergyStorage energyForSide(@Nullable Direction side);

    /** Override in blocks with item inventories (e.g. Abyssal Generator or Energy Cell charge slot). */
    public void dropExtraInventory(Level level, BlockPos pos) {}

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new EnergyMachineMenu(id, inv, null, menuData, false, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putInt("SoundVol", soundVolume);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.setEnergy(tag.getInt("Energy"));
        soundVolume = tag.contains("SoundVol") ? Math.max(0, Math.min(4, tag.getInt("SoundVol"))) : 4;
    }
}
