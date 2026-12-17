package dev.livingadventurers.industry.energy;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import javax.annotation.Nullable;
import java.util.Arrays;

public class EnergyCellBlockEntity extends EnergyMachineBlockEntity implements ISideConfigurable {
    private final EnergyCellBlock.Tier tier;
    private final EnergySideMode[] sides = new EnergySideMode[6];
    private final IEnergyStorage inputView;
    private final IEnergyStorage outputView;
    private int prevEnergy;

    private final SimpleContainer chargeInv = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            EnergyCellBlockEntity.this.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return Container.stillValidBlockEntity(EnergyCellBlockEntity.this, player);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.getCapability(Capabilities.EnergyStorage.ITEM) != null;
        }
    };
    private final IItemHandler itemHandler = new InvWrapper(chargeInv);

    public EnergyCellBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.ENERGY_CELL_BE.get(), pos, state,
                (state.getBlock() instanceof EnergyCellBlock b ? b.tier() : EnergyCellBlock.Tier.STEEL).capacity(),
                (state.getBlock() instanceof EnergyCellBlock b ? b.tier() : EnergyCellBlock.Tier.STEEL).transfer(),
                (state.getBlock() instanceof EnergyCellBlock b ? b.tier() : EnergyCellBlock.Tier.STEEL).transfer());
        this.tier = state.getBlock() instanceof EnergyCellBlock b ? b.tier() : EnergyCellBlock.Tier.STEEL;
        this.inputView = energy.view(true, false);
        this.outputView = energy.view(false, true);
        Direction front = state.hasProperty(EnergyCellBlock.FACING) ? state.getValue(EnergyCellBlock.FACING) : Direction.NORTH;
        initDefaultSides(front);
    }

    public int packSides() {
        int flags = 0;
        for (int i = 0; i < 6; i++) {
            flags |= (sides[i].ordinal() & 0x3) << (i * 2);
        }
        return flags;
    }

    public void unpackSides(int flags) {
        for (int i = 0; i < 6; i++) {
            sides[i] = EnergySideMode.byOrdinal((flags >>> (i * 2)) & 0x3);
        }
        setChanged();
    }

    public void initDefaultSides(Direction front) {
        Arrays.fill(sides, EnergySideMode.INPUT);
        sides[front.ordinal()] = EnergySideMode.OUTPUT;
    }

    @Override
    public EnergySideMode getSideMode(Direction dir) {
        return sides[dir.ordinal()];
    }

    @Override
    public EnergySideMode cycleSideMode(Direction dir) {
        sides[dir.ordinal()] = sides[dir.ordinal()].nextFull();
        setChanged();
        syncToClient();
        return sides[dir.ordinal()];
    }

    public void syncToClient() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public Container chargeContainer() {
        return chargeInv;
    }

    public IItemHandler itemHandler() {
        return itemHandler;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers." + tier.id());
    }

    @Nullable
    @Override
    public IEnergyStorage energyForSide(@Nullable Direction side) {
        if (side == null) return energy;
        return switch (sides[side.ordinal()]) {
            case INPUT -> inputView;
            case OUTPUT -> outputView;
            case DISABLED -> null;
        };
    }

    @Override
    public void dropExtraInventory(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, chargeInv);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new EnergyMachineMenu(id, inv, chargeInv, menuData, true, this);
    }

    public void syncChargeLevel() {
        if (level == null || level.isClientSide()) return;
        BlockState state = getBlockState();
        if (!state.hasProperty(EnergyCellBlock.CHARGE_LEVEL)) return;
        int stored = energy.getEnergyStored();
        int max = energy.getMaxEnergyStored();
        int shown = stored <= 0 ? 0 : Math.min(4, 1 + (int) (3L * stored / max));
        if (state.getValue(EnergyCellBlock.CHARGE_LEVEL) != shown) {
            level.setBlock(worldPosition, state.setValue(EnergyCellBlock.CHARGE_LEVEL, shown), 3);
        }
    }

    @Override
    protected void onEnergyChanged() {
        super.onEnergyChanged();
        syncChargeLevel();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, EnergyCellBlockEntity be) {
        if (level.isClientSide()) return;

        // 1. Charge RF item in the internal charge slot if present
        ItemStack toCharge = be.chargeInv.getItem(0);
        if (!toCharge.isEmpty() && be.energy.getEnergyStored() > 0) {
            IEnergyStorage itemCap = toCharge.getCapability(Capabilities.EnergyStorage.ITEM);
            if (itemCap != null && itemCap.canReceive()) {
                int offer = Math.min(be.energy.getEnergyStored(), be.tier.transfer());
                int accepted = itemCap.receiveEnergy(offer, false);
                if (accepted > 0) {
                    be.energy.consumeEnergyInternal(accepted);
                    be.chargeInv.setChanged();
                }
            }
        }

        // 2. Push RF out of all OUTPUT-configured faces
        if (be.energy.getEnergyStored() > 0) {
            EnergyUtil.pushEnergy(level, pos, be.energy, be.tier.transfer(), d -> be.sides[d.ordinal()] == EnergySideMode.OUTPUT);
        }

        be.currentRate = be.energy.getEnergyStored() - be.prevEnergy;
        be.prevEnergy = be.energy.getEnergyStored();
        be.statusCode = STATUS_CELL_READY;
        be.extraInfo = be.tier.transfer();
        int flags = 0;
        for (int i = 0; i < 6; i++) {
            flags |= (be.sides[i].ordinal() & 0x3) << (i * 2);
        }
        be.sideFlags = flags;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        int[] packed = new int[6];
        for (int i = 0; i < 6; i++) packed[i] = sides[i].ordinal();
        tag.putIntArray("Sides", packed);
        NonNullList<ItemStack> list = NonNullList.withSize(1, ItemStack.EMPTY);
        list.set(0, chargeInv.getItem(0));
        ContainerHelper.saveAllItems(tag, list, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int[] packed = tag.getIntArray("Sides");
        if (packed.length == 6) {
            for (int i = 0; i < 6; i++) sides[i] = EnergySideMode.byOrdinal(packed[i]);
        }
        NonNullList<ItemStack> list = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, list, registries);
        chargeInv.setItem(0, list.get(0));
        prevEnergy = energy.getEnergyStored();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        int[] packed = new int[6];
        for (int i = 0; i < 6; i++) packed[i] = sides[i].ordinal();
        tag.putIntArray("Sides", packed);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        int[] packed = tag.getIntArray("Sides");
        if (packed.length == 6) {
            for (int i = 0; i < 6; i++) sides[i] = EnergySideMode.byOrdinal(packed[i]);
        }
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider lookupProvider) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) handleUpdateTag(tag, lookupProvider);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
