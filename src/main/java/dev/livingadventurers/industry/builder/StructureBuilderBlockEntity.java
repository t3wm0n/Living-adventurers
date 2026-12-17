package dev.livingadventurers.industry.builder;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** Stores selected multiblock blueprint, hologram toggle, and layer slice filter, synced to client for ghost rendering. */
public class StructureBuilderBlockEntity extends BlockEntity implements MenuProvider {
    public static final int DATA_COUNT = 6;

    private int selectedIndex = -1; // -1 = none selected
    private boolean hologramEnabled = true;
    private int layerFilter = -1;   // -1 = all layers, 0..sizeY-1 = single layer
    private int placedCount = 0;
    private int totalCount = 0;
    private int wrongCount = 0;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> selectedIndex;
                case 1 -> hologramEnabled ? 1 : 0;
                case 2 -> layerFilter;
                case 3 -> placedCount;
                case 4 -> totalCount;
                case 5 -> wrongCount;
                default -> 0;
            };
        }

        @Override public void set(int i, int v) {}
        @Override public int getCount() { return DATA_COUNT; }
    };

    public StructureBuilderBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.STRUCTURE_BUILDER_BE.get(), pos, state);
    }

    public Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(StructureBuilderBlock.FACING) ? s.getValue(StructureBuilderBlock.FACING) : Direction.NORTH;
    }

    public int selectedIndex() { return selectedIndex; }
    public boolean hologramEnabled() { return hologramEnabled; }
    public int layerFilter() { return layerFilter; }

    @Nullable
    public MultiblockBlueprints.Blueprint selectedBlueprint() {
        if (selectedIndex < 0 || selectedIndex >= MultiblockBlueprints.count()) return null;
        return MultiblockBlueprints.byIndex(selectedIndex);
    }

    public void selectBlueprint(int idx) {
        if (idx < -1 || idx >= MultiblockBlueprints.count()) return;
        selectedIndex = idx;
        layerFilter = -1;
        if (idx >= 0) hologramEnabled = true;
        refreshProgress();
        updateActiveBlockState();
        sync();
    }

    public void toggleHologram() {
        hologramEnabled = !hologramEnabled;
        updateActiveBlockState();
        sync();
    }

    public void stepLayer(int delta) {
        MultiblockBlueprints.Blueprint bp = selectedBlueprint();
        if (bp == null) return;
        int next = layerFilter + delta;
        if (next < -1) next = bp.sizeY() - 1;
        else if (next >= bp.sizeY()) next = -1;
        layerFilter = next;
        sync();
    }

    public void setAllLayers() {
        layerFilter = -1;
        sync();
    }

    /** Counts how many blueprint blocks are already placed correctly vs misplaced in the world. */
    public void refreshProgress() {
        if (level == null) return;
        MultiblockBlueprints.Blueprint bp = selectedBlueprint();
        if (bp == null) {
            placedCount = 0;
            totalCount = 0;
            wrongCount = 0;
            return;
        }
        Direction front = facing();
        int placed = 0, wrong = 0;
        for (MultiblockBlueprints.Voxel v : bp.voxels()) {
            BlockPos wp = bp.toWorldPos(worldPosition, front, v.x(), v.y(), v.z());
            if (!level.isLoaded(wp)) continue;
            BlockState real = level.getBlockState(wp);
            if (real.is(v.state().getBlock())) {
                placed++;
            } else if (!real.isAir() && !real.canBeReplaced()) {
                wrong++;
            }
        }
        placedCount = placed;
        totalCount = bp.voxels().size();
        wrongCount = wrong;
    }

    private void updateActiveBlockState() {
        if (level != null && !level.isClientSide()) {
            boolean active = hologramEnabled && selectedBlueprint() != null;
            BlockState s = getBlockState();
            if (s.hasProperty(StructureBuilderBlock.ACTIVE) && s.getValue(StructureBuilderBlock.ACTIVE) != active) {
                level.setBlock(worldPosition, s.setValue(StructureBuilderBlock.ACTIVE, active), 3);
            }
        }
    }

    public void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.structure_builder");
    }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        refreshProgress();
        return new StructureBuilderMenu(id, data, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Selected", selectedIndex);
        tag.putBoolean("Enabled", hologramEnabled);
        tag.putInt("Layer", layerFilter);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        selectedIndex = tag.contains("Selected") ? tag.getInt("Selected") : -1;
        hologramEnabled = !tag.contains("Enabled") || tag.getBoolean("Enabled");
        layerFilter = tag.contains("Layer") ? tag.getInt("Layer") : -1;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Selected", selectedIndex);
        tag.putBoolean("Enabled", hologramEnabled);
        tag.putInt("Layer", layerFilter);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        selectedIndex = tag.contains("Selected") ? tag.getInt("Selected") : -1;
        hologramEnabled = !tag.contains("Enabled") || tag.getBoolean("Enabled");
        layerFilter = tag.contains("Layer") ? tag.getInt("Layer") : -1;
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
