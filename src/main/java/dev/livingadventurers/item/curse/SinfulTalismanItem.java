package dev.livingadventurers.item.curse;

import dev.livingadventurers.ModRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

/** Lifesteal and a chance to wither the target. Cursed: wipes all beneficial effects from the owner. */
public class SinfulTalismanItem extends Item {
    private final boolean cleansed;

    public SinfulTalismanItem(Properties properties, boolean cleansed) {
        super(properties);
        this.cleansed = cleansed;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (cleansed || level.isClientSide() || !(entity instanceof Player player) || !isEquipped(player, this)) return;
        for (MobEffectInstance e : List.copyOf(player.getActiveEffects())) {
            if (e.getEffect().value().isBeneficial()) player.removeEffect(e.getEffect());
        }
    }

    /** In either hand, or in a Curios slot when Curios is installed. */
    public static boolean isEquipped(Player player, Item item) {
        if (player.getMainHandItem().is(item) || player.getOffhandItem().is(item)) return true;
        return inCurios(player, item);
    }

    public static boolean any(Player player) {
        return isEquipped(player, ModRegistry.SINFUL_TALISMAN.get()) || isEquipped(player, ModRegistry.CLEANSED_TALISMAN.get());
    }

    private static Method inventoryM, findM;

    private static boolean inCurios(Player player, Item item) {
        if (!ModList.get().isLoaded("curios")) return false;
        try {
            if (inventoryM == null) {
                inventoryM = Class.forName("top.theillusivec4.curios.api.CuriosApi").getMethod("getCuriosInventory", LivingEntity.class);
                findM = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler").getMethod("findFirstCurio", Item.class);
            }
            Optional<?> inv = (Optional<?>) inventoryM.invoke(null, player);
            return inv.isPresent() && ((Optional<?>) findM.invoke(inv.get(), item)).isPresent();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CurseTooltips.add(tooltip, cleansed ? "cleansed_sinful_talisman" : "sinful_talisman", 2, !cleansed);
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
