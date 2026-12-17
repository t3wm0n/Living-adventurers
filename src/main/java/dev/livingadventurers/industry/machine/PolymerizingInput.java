package dev.livingadventurers.industry.machine;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

public final class PolymerizingInput implements RecipeInput {
    private final Container inv;

    public PolymerizingInput(Container inv) {
        this.inv = inv;
    }

    @Override public ItemStack getItem(int index) { return index >= 0 && index < 2 ? inv.getItem(index) : ItemStack.EMPTY; }
    @Override public int size() { return 2; }
    @Override public boolean isEmpty() { return inv.getItem(0).isEmpty() && inv.getItem(1).isEmpty(); }
}
