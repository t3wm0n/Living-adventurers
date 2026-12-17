package dev.livingadventurers.industry.energy;

import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.abyss.AbyssalFluxBlock;
import dev.livingadventurers.furnace.CoreFurnaceBlock;
import dev.livingadventurers.furnace.CoreFurnaceBlockEntity;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.IndustrySounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import javax.annotation.Nullable;

/**
 * Multi-source Thermal Steam Turbine:
 * - Works atop Core Furnace Heat Vent (64..512 RF/t), Flame Core (160), Abyssal Flux (128),
 *   Lava (80), Lava Cauldron (64), Magma Block (48), Soul Campfire (36), Campfire/Fire (24).
 * - +15% Steam Bonus when water touches the heat block or turbine!
 * - Requires a Turbine Rotor (Steel x1.0 / Chromenickel x1.35 / Tungsten-Cobalt x1.75), which wears over time based on heat.
 */
public class ThermalTurbineBlockEntity extends EnergyMachineBlockEntity {
    public static final int CAPACITY = 250_000;
    public static final int MAX_OUT = 4_096;
    public static final int TURBINE_DATA_COUNT = 12;

    // Heat source IDs for GUI display
    public static final int SRC_NONE = 0;
    public static final int SRC_FURNACE_COLD = 1;
    public static final int SRC_FURNACE_HOT = 2;
    public static final int SRC_FLAME_CORE = 3;
    public static final int SRC_FLUX = 4;
    public static final int SRC_LAVA = 5;
    public static final int SRC_LAVA_CAULDRON = 6;
    public static final int SRC_MAGMA = 7;
    public static final int SRC_CAMPFIRE = 8;

    private record HeatSource(int id, int baseRf, int tempC, float heatWear) {}

    private final SimpleContainer rotorInv = new SimpleContainer(1) {
        @Override public void setChanged() { super.setChanged(); ThermalTurbineBlockEntity.this.setChanged(); }
        @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(ThermalTurbineBlockEntity.this, player); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return stack.getItem() instanceof TurbineRotorItem; }
        @Override public int getMaxStackSize() { return 1; }
    };
    private final IItemHandler itemHandler = new InvWrapper(rotorInv);
    private final IEnergyStorage extractOnly;

    private int heatSourceId;
    private int heatTempC;
    private boolean steamBoost;
    private float wearAccumulator;
    private int rotorTierOrd = -1; // -1 = no rotor, 0..2 = Steel / Chromenickel / Tungsten-Cobalt
    private int syncedHash = -1;

    private final ContainerData turbineData = new ContainerData() {
        @Override
        public int get(int i) {
            ItemStack rotor = rotorInv.getItem(0);
            int rotorPct = (rotor.getItem() instanceof TurbineRotorItem && rotor.getMaxDamage() > 0)
                    ? Math.max(0, (int) Math.round(100.0 * (rotor.getMaxDamage() - rotor.getDamageValue()) / rotor.getMaxDamage()))
                    : 0;
            return switch (i) {
                case 0 -> EnergyUtil.lo16(energy.getEnergyStored());
                case 1 -> EnergyUtil.hi16(energy.getEnergyStored());
                case 2 -> EnergyUtil.lo16(energy.getMaxEnergyStored());
                case 3 -> EnergyUtil.hi16(energy.getMaxEnergyStored());
                case 4 -> EnergyUtil.lo16(currentRate);
                case 5 -> EnergyUtil.hi16(currentRate);
                case 6 -> heatSourceId;
                case 7 -> heatTempC;
                case 8 -> rotorTierOrd + 1; // 0 = empty, 1..3 = tier
                case 9 -> rotorPct;
                case 10 -> steamBoost ? 1 : 0;
                case 11 -> soundVolume;
                default -> 0;
            };
        }

        @Override public void set(int i, int value) {}
        @Override public int getCount() { return TURBINE_DATA_COUNT; }
    };

    public ThermalTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.THERMAL_TURBINE_BE.get(), pos, state, CAPACITY, 0, MAX_OUT);
        this.extractOnly = energy.view(false, true);
    }

    public Container rotorContainer() { return rotorInv; }
    public IItemHandler itemHandler() { return itemHandler; }
    public int currentRate() { return currentRate; }
    public int rotorTierOrdinal() { return rotorTierOrd; }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.thermal_turbine");
    }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new ThermalTurbineMenu(id, inv, rotorInv, turbineData, this);
    }

    @Override
    public void dropExtraInventory(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, rotorInv);
    }

    @Nullable @Override
    public IEnergyStorage energyForSide(@Nullable Direction side) {
        return side == Direction.DOWN ? null : extractOnly;
    }

    @Nullable
    private static CoreFurnaceBlockEntity findFurnaceBelow(Level level, BlockPos turbinePos) {
        if (!level.getBlockState(turbinePos.below()).is(ModRegistry.FURNACE_HEAT_VENT.get())) {
            return null;
        }
        BlockPos layer1Center = turbinePos.below(3);
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos cand = layer1Center.relative(dir);
            if (level.getBlockEntity(cand) instanceof CoreFurnaceBlockEntity furnace
                    && furnace.formed()
                    && furnace.basePos().above(4).equals(turbinePos)) {
                return furnace;
            }
        }
        return null;
    }

    private static HeatSource detectHeatSource(Level level, BlockPos turbinePos) {
        BlockPos belowPos = turbinePos.below();
        BlockState below = level.getBlockState(belowPos);

        CoreFurnaceBlockEntity furnace = findFurnaceBelow(level, turbinePos);
        if (furnace != null) {
            float tempC = furnace.temperature();
            boolean lit = furnace.getBlockState().hasProperty(CoreFurnaceBlock.LIT)
                    && furnace.getBlockState().getValue(CoreFurnaceBlock.LIT);
            if (lit && tempC >= 200.0F) {
                double frac = Math.min(1.0, Math.max(0.0, (tempC - 600.0) / 2800.0));
                int baseRf = (int) Math.round(64.0 + frac * 448.0);
                float wear = 1.2F + (float) (frac * 3.0);
                return new HeatSource(SRC_FURNACE_HOT, baseRf, Math.round(tempC), wear);
            }
            return new HeatSource(SRC_FURNACE_COLD, 0, Math.round(tempC), 0.0F);
        }

        if (below.is(ModRegistry.FLAME_CORE_BLOCK.get())) {
            return new HeatSource(SRC_FLAME_CORE, 160, 1450, 1.8F);
        }
        if (below.is(AbyssRegistry.ABYSSAL_FLUX.get()) && below.getValue(AbyssalFluxBlock.CHARGES) > 0) {
            return new HeatSource(SRC_FLUX, 128, 1200, 1.5F);
        }
        if (below.getFluidState().is(FluidTags.LAVA)) {
            int rf = below.getFluidState().isSource() ? 80 : 48;
            return new HeatSource(SRC_LAVA, rf, 1050, 1.1F);
        }
        if (below.is(Blocks.LAVA_CAULDRON)) {
            return new HeatSource(SRC_LAVA_CAULDRON, 64, 950, 0.9F);
        }
        if (below.is(Blocks.MAGMA_BLOCK)) {
            return new HeatSource(SRC_MAGMA, 48, 700, 0.7F);
        }
        if (below.is(Blocks.SOUL_CAMPFIRE) && below.getValue(CampfireBlock.LIT)) {
            return new HeatSource(SRC_CAMPFIRE, 36, 550, 0.5F);
        }
        if (below.is(Blocks.CAMPFIRE) && below.getValue(CampfireBlock.LIT)) {
            return new HeatSource(SRC_CAMPFIRE, 24, 420, 0.4F);
        }
        if (below.is(Blocks.FIRE) || below.is(Blocks.SOUL_FIRE)) {
            return new HeatSource(SRC_CAMPFIRE, below.is(Blocks.SOUL_FIRE) ? 32 : 24, 500, 0.5F);
        }
        return new HeatSource(SRC_NONE, 0, 20, 0.0F);
    }

    private static boolean hasWaterNearby(Level level, BlockPos turbinePos) {
        BlockPos below = turbinePos.below();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getFluidState(below.relative(d)).is(FluidTags.WATER)
                    || level.getFluidState(turbinePos.relative(d)).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ThermalTurbineBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        HeatSource src = detectHeatSource(level, pos);
        be.heatSourceId = src.id();
        be.heatTempC = src.tempC();
        be.steamBoost = hasWaterNearby(level, pos);

        ItemStack rotorStack = be.rotorInv.getItem(0);
        TurbineRotorItem rotorItem = rotorStack.getItem() instanceof TurbineRotorItem r ? r : null;
        be.rotorTierOrd = rotorItem != null ? rotorItem.tier().ordinal() : -1;

        int gen = 0;
        if (rotorItem != null && src.baseRf() > 0) {
            TurbineRotorItem.Tier tier = rotorItem.tier();
            double mult = tier.outputMultiplier() * (be.steamBoost ? 1.15 : 1.0);
            gen = (int) Math.round(src.baseRf() * mult);

            // Apply fractional wear to the installed rotor
            be.wearAccumulator += src.heatWear() * tier.heatWearFactor();
            if (be.wearAccumulator >= 1.0F) {
                int dmg = (int) be.wearAccumulator;
                be.wearAccumulator -= dmg;
                int nextDmg = rotorStack.getDamageValue() + dmg;
                if (nextDmg >= rotorStack.getMaxDamage()) {
                    be.rotorInv.setItem(0, ItemStack.EMPTY);
                    be.rotorInv.setChanged();
                    be.rotorTierOrd = -1;
                    sl.playSound(null, pos, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 0.85F, 0.75F);
                    sl.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5,
                            14, 0.25, 0.2, 0.25, 0.04);
                } else {
                    rotorStack.setDamageValue(nextDmg);
                    be.rotorInv.setChanged();
                }
            }
        }
        be.currentRate = gen;

        if (gen > 0) {
            be.energy.addEnergyInternal(gen);
            if (level.getGameTime() % (be.steamBoost ? 3 : 5) == 0) {
                sl.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                        be.steamBoost ? 2 : 1, 0.16, 0.05, 0.16, 0.035);
            }
            float speedFrac = Math.min(1.0F, gen / 600.0F);
            int bladeInterval = Math.max(7, Math.round(16.0F - speedFrac * 8.0F));
            if (level.getGameTime() % bladeInterval == 0) {
                IndustrySounds.playTurbineRotor(sl, pos, speedFrac, be.volumeFraction());
            }
        }
        if (be.energy.getEnergyStored() > 0) {
            EnergyUtil.pushEnergy(level, pos, be.energy, MAX_OUT, d -> d != Direction.DOWN);
        }

        int syncHash = (gen / 12) * 8 + (be.rotorTierOrd + 1);
        if (syncHash != be.syncedHash) {
            be.syncedHash = syncHash;
            level.sendBlockUpdated(pos, state, state, 2);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        NonNullList<ItemStack> list = NonNullList.withSize(1, ItemStack.EMPTY);
        list.set(0, rotorInv.getItem(0));
        ContainerHelper.saveAllItems(tag, list, registries);
        tag.putFloat("WearAcc", wearAccumulator);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NonNullList<ItemStack> list = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, list, registries);
        rotorInv.setItem(0, list.get(0));
        wearAccumulator = tag.getFloat("WearAcc");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Rate", currentRate);
        tag.putInt("RotorTier", rotorTierOrd);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        currentRate = tag.getInt("Rate");
        rotorTierOrd = tag.contains("RotorTier") ? tag.getInt("RotorTier") : -1;
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider lookupProvider) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) handleUpdateTag(tag, lookupProvider);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
