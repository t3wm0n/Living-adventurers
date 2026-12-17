package dev.livingadventurers.industry.builder;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** Slotless hologram control menu for the Structure Builder. */
public class StructureBuilderMenu extends AbstractContainerMenu {
    public static final int BTN_SELECT_BASE = 0;   // 0..99 -> select blueprint index
    public static final int BTN_TOGGLE_SHOW = 100;
    public static final int BTN_LAYER_PREV  = 101;
    public static final int BTN_LAYER_NEXT  = 102;
    public static final int BTN_LAYER_ALL   = 103;
    public static final int BTN_CLEAR       = 104;

    private final ContainerData data;
    @Nullable
    private final StructureBuilderBlockEntity owner;

    public StructureBuilderMenu(int id, Inventory inv, @Nullable FriendlyByteBuf buf) {
        this(id, new SimpleContainerData(StructureBuilderBlockEntity.DATA_COUNT), null);
    }

    public StructureBuilderMenu(int id, ContainerData data, @Nullable StructureBuilderBlockEntity owner) {
        super(IndustryRegistry.STRUCTURE_BUILDER_MENU.get(), id);
        checkContainerDataCount(data, StructureBuilderBlockEntity.DATA_COUNT);
        this.data = data;
        this.owner = owner;
        addDataSlots(data);
    }

    public int selectedIndex() { return data.get(0); }
    public boolean hologramEnabled() { return data.get(1) != 0; }
    public int layerFilter() { return data.get(2); }
    public int placedCount() { return data.get(3); }
    public int totalCount() { return data.get(4); }
    public int wrongCount() { return data.get(5); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (owner == null) return false;
        if (id >= BTN_SELECT_BASE && id < MultiblockBlueprints.count()) {
            owner.selectBlueprint(id);
            return true;
        }
        switch (id) {
            case BTN_TOGGLE_SHOW -> owner.toggleHologram();
            case BTN_LAYER_PREV -> owner.stepLayer(-1);
            case BTN_LAYER_NEXT -> owner.stepLayer(1);
            case BTN_LAYER_ALL -> owner.setAllLayers();
            case BTN_CLEAR -> owner.selectBlueprint(-1);
            default -> { return false; }
        }
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) {
        return owner == null || (!owner.isRemoved() && player.distanceToSqr(owner.getBlockPos().getCenter()) <= 64.0);
    }
}
