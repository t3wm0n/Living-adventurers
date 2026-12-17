package dev.livingadventurers.industry.teleport;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.ModEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

import javax.annotation.Nullable;

public class TeleportAnchorBlockEntity extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 5_000_000;
    public static final int MAX_RECEIVE = 100_000;

    private final ModEnergyStorage energy = new ModEnergyStorage(CAPACITY, MAX_RECEIVE, 0, this::setChanged);
    private final IEnergyStorage inputView = energy.view(true, false);
    private String anchorName = "";

    public TeleportAnchorBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.TELEPORT_ANCHOR_BE.get(), pos, state);
    }

    public ModEnergyStorage energy() { return energy; }

    public IEnergyStorage energyForSide(@Nullable Direction side) {
        return inputView;
    }

    public String anchorName() {
        return anchorName.isBlank() ? "Anchor (" + worldPosition.getX() + ", " + worldPosition.getZ() + ")" : anchorName;
    }

    public void setAnchorName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.length() > 28) trimmed = trimmed.substring(0, 28);
        anchorName = trimmed;
        setChanged();
        if (level instanceof ServerLevel sl) {
            registerInNetwork(sl);
        }
    }

    public void registerInNetwork(ServerLevel sl) {
        TeleportNetworkData.get(sl.getServer()).put(worldPosition, sl.dimension().location(), anchorName());
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.teleport_anchor");
    }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new TeleportAnchorMenu(id, worldPosition, anchorName(), energy.getEnergyStored());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putString("AnchorName", anchorName);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.setEnergy(tag.getInt("Energy"));
        anchorName = tag.getString("AnchorName");
    }
}
