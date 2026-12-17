package dev.livingadventurers.industry.machine;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/** View over the 2 catalyst slots (2..3) of the Atomic Assembler. */
public final class AtomicAssemblyInput implements RecipeInput {
    private final Container inv;
    private final int offset;

    public AtomicAssemblyInput(Container inv, int offset) {
        this.inv = inv;
        this.offset = offset;
    }

    @Override public ItemStack getItem(int index) { return index >= 0 && index < 2 ? inv.getItem(offset + index) : ItemStack.EMPTY; }
    @Override public int size() { return 2; }
    @Override public boolean isEmpty() { return inv.getItem(offset).isEmpty() && inv.getItem(offset + 1).isEmpty(); }
}
