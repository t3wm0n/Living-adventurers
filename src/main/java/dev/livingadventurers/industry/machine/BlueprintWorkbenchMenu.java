package dev.livingadventurers.industry.machine;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Dual-mode Blueprint Workbench:
 * - Slot 0: Blueprint (Blue Blank/Assembly OR Red Blank/Replication)
 * - Slot 1: Sample item for chemical/biological analysis when encoding a Red Replication Blueprint (CONSUMED on encode!).
 */
public class BlueprintWorkbenchMenu extends AbstractContainerMenu {
    public static final int BTN_ENCODE_REPLICATION = 1000;

    private final ContainerLevelAccess access;
    private final Level level;
    private final SimpleContainer input = new SimpleContainer(2);
    private final List<RecipeHolder<AtomicAssemblyRecipe>> assemblyRecipes;

    public BlueprintWorkbenchMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, ContainerLevelAccess.NULL);
    }

    public BlueprintWorkbenchMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(IndustryRegistry.BLUEPRINT_WORKBENCH_MENU.get(), id);
        this.access = access;
        this.level = inv.player.level();
        this.assemblyRecipes = level.getRecipeManager().getAllRecipesFor(IndustryRegistry.ATOMIC_ASSEMBLY.get()).stream()
                .sorted(Comparator.comparing(h -> h.id().toString()))
                .toList();

        // Slot 0: Blueprint
        addSlot(new Slot(input, 0, 14, 22) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(IndustryRegistry.BLANK_BLUEPRINT.get())
                        || stack.is(IndustryRegistry.RED_BLANK_BLUEPRINT.get())
                        || stack.is(IndustryRegistry.ASSEMBLY_BLUEPRINT.get())
                        || stack.is(IndustryRegistry.REPLICATION_BLUEPRINT.get());
            }
        });
        // Slot 1: Sample item for Red Replication scanning
        addSlot(new Slot(input, 1, 14, 46));

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 100 + r * 18));
        }
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 158));
    }

    public List<RecipeHolder<AtomicAssemblyRecipe>> assemblyRecipes() {
        return assemblyRecipes;
    }

    public boolean isRedMode() {
        ItemStack bp = input.getItem(0);
        return bp.is(IndustryRegistry.RED_BLANK_BLUEPRINT.get()) || bp.is(IndustryRegistry.REPLICATION_BLUEPRINT.get());
    }

    public boolean isBlueMode() {
        ItemStack bp = input.getItem(0);
        return bp.is(IndustryRegistry.BLANK_BLUEPRINT.get()) || bp.is(IndustryRegistry.ASSEMBLY_BLUEPRINT.get());
    }

    @Nullable
    public RecipeHolder<ReplicationRecipe> matchedReplication() {
        ItemStack sample = input.getItem(1);
        if (sample.isEmpty()) return null;
        Optional<RecipeHolder<ReplicationRecipe>> opt = level.getRecipeManager()
                .getRecipeFor(IndustryRegistry.REPLICATION.get(), new SingleRecipeInput(sample), level);
        return opt.orElse(null);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        ItemStack bp = input.getItem(0);
        if (bp.isEmpty()) return false;

        // Red Replication Blueprint scanning (consumes 1 sample item!)
        if (id == BTN_ENCODE_REPLICATION && isRedMode()) {
            RecipeHolder<ReplicationRecipe> match = matchedReplication();
            ItemStack sample = input.getItem(1);
            if (match == null || sample.isEmpty()) return false;
            String label = match.value().target().getHoverName().getString();
            ItemStack encoded = BlueprintItem.createReplication(match.id(), label);
            sample.shrink(1);
            if (bp.is(IndustryRegistry.RED_BLANK_BLUEPRINT.get())) {
                bp.shrink(1);
                if (!player.getInventory().add(encoded)) player.drop(encoded, false);
            } else {
                input.setItem(0, encoded);
            }
            input.setChanged();
            access.execute((lvl, pos) -> lvl.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.85F, 1.35F));
            return true;
        }

        // Blue Assembly Blueprint encoding
        if (id >= 0 && id < assemblyRecipes.size() && isBlueMode()) {
            RecipeHolder<AtomicAssemblyRecipe> chosen = assemblyRecipes.get(id);
            String label = chosen.value().result().getHoverName().getString();
            ItemStack encoded = BlueprintItem.createAssembly(chosen.id(), label);
            if (bp.is(IndustryRegistry.BLANK_BLUEPRINT.get())) {
                bp.shrink(1);
                if (!player.getInventory().add(encoded)) player.drop(encoded, false);
            } else {
                input.setItem(0, encoded);
            }
            input.setChanged();
            access.execute((lvl, pos) -> lvl.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 0.8F, 1.15F));
            return true;
        }
        return false;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        access.execute((lvl, pos) -> clearContainer(player, input));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();
            if (index < 2) {
                if (!moveItemStackTo(stack, 2, slots.size(), true)) return ItemStack.EMPTY;
            } else if (stack.is(IndustryRegistry.BLANK_BLUEPRINT.get()) || stack.is(IndustryRegistry.RED_BLANK_BLUEPRINT.get())
                    || stack.is(IndustryRegistry.ASSEMBLY_BLUEPRINT.get()) || stack.is(IndustryRegistry.REPLICATION_BLUEPRINT.get())) {
                if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(stack, 1, 2, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
            if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
            slot.onTake(player, stack);
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, IndustryRegistry.BLUEPRINT_WORKBENCH.get());
    }
}
