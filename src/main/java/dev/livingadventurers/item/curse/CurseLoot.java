package dev.livingadventurers.item.curse;

import dev.livingadventurers.ModRegistry;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Supplier;

public final class CurseLoot {
    private static final List<Supplier<? extends Item>> CURSED = List.of(ModRegistry.BEASTBLADE, ModRegistry.SHIELD_OF_ATONEMENT,
            ModRegistry.REAPER_HELM, ModRegistry.VOID_PICKAXE, ModRegistry.SINFUL_TALISMAN);

    public static ItemStack random(RandomSource random) {
        return new ItemStack(CURSED.get(random.nextInt(CURSED.size())).get());
    }

    private CurseLoot() {}
}
