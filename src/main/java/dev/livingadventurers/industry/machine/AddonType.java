package dev.livingadventurers.industry.machine;

import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

public enum AddonType {
    SPEED("addon_speed"),
    EFFICIENCY("addon_efficiency"),
    CAPACITY("addon_capacity"),
    RESONANCE("addon_resonance");

    private final String id;

    AddonType(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public Item item() {
        return switch (this) {
            case SPEED -> IndustryRegistry.ADDON_SPEED_ITEM.get();
            case EFFICIENCY -> IndustryRegistry.ADDON_EFFICIENCY_ITEM.get();
            case CAPACITY -> IndustryRegistry.ADDON_CAPACITY_ITEM.get();
            case RESONANCE -> IndustryRegistry.ADDON_RESONANCE_ITEM.get();
        };
    }

    @Nullable
    public static AddonType fromStack(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (AddonType t : values()) {
            if (stack.is(t.item())) return t;
        }
        return null;
    }

    @Nullable
    public static AddonType byOrdinal(int idx) {
        AddonType[] vals = values();
        return (idx >= 0 && idx < vals.length) ? vals[idx] : null;
    }
}
