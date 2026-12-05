package dev.livingadventurers.item;

import dev.livingadventurers.ModRegistry;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The guild currency. Common, pure and true stones convert upward; black stones are a separate branch. */
public enum Magestone {
    COMMON("common"), PURE("pure"), TRUE("true"), BLACK("black");

    private final String id;

    Magestone(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public Item item() {
        return switch (this) {
            case COMMON -> ModRegistry.MAGESTONE.get();
            case PURE -> ModRegistry.PURE_MAGESTONE.get();
            case TRUE -> ModRegistry.TRUE_MAGESTONE.get();
            case BLACK -> ModRegistry.BLACK_MAGESTONE.get();
        };
    }

    public ItemStack stack(int count) {
        return new ItemStack(item(), Math.max(1, count));
    }

    public int count(Player player) {
        int total = 0;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item())) total += stack.getCount();
        }
        return total;
    }

    public void take(Player player, int amount) {
        int remaining = amount;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize() && remaining > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.is(item())) continue;
            int taken = Math.min(remaining, stack.getCount());
            stack.shrink(taken);
            remaining -= taken;
        }
    }

    public static Magestone parse(String name, Magestone fallback) {
        for (Magestone stone : values()) {
            if (stone.id.equalsIgnoreCase(name) || stone.name().equalsIgnoreCase(name)) return stone;
        }
        return fallback;
    }
}
