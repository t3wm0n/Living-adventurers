package dev.livingadventurers.industry;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/** View over the 4 crucible input slots (0..3) of the Core Furnace. */
public final class CoreAlloyInput implements RecipeInput {
    private final Container inv;

    public CoreAlloyInput(Container inv) {
        this.inv = inv;
    }

    @Override
    public ItemStack getItem(int index) {
        return index >= 0 && index < 4 ? inv.getItem(index) : ItemStack.EMPTY;
    }

    @Override
    public int size() {
        return 4;
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < 4; i++) {
            if (!inv.getItem(i).isEmpty()) return false;
        }
        return true;
    }
}
