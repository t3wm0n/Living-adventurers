package dev.livingadventurers.industry.energy;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Swappable Thermal Turbine Rotor with distinct RF multiplier, lifespan, heat resistance, and 3D blade tint. */
public class TurbineRotorItem extends Item {
    public enum Tier {
        STEEL("steel_turbine_rotor", 18_000, 1.00F, 1.00F, 188, 198, 212),
        CHROMENICKEL("chromenickel_turbine_rotor", 54_000, 1.35F, 0.75F, 142, 206, 218),
        TUNGSTEN_COBALT("tungsten_cobalt_turbine_rotor", 160_000, 1.75F, 0.45F, 114, 152, 232);

        private final String id;
        private final int durability;
        private final float outputMultiplier;
        private final float heatWearFactor;
        private final int r, g, b;

        Tier(String id, int durability, float outputMultiplier, float heatWearFactor, int r, int g, int b) {
            this.id = id;
            this.durability = durability;
            this.outputMultiplier = outputMultiplier;
            this.heatWearFactor = heatWearFactor;
            this.r = r;
            this.g = g;
            this.b = b;
        }

        public String id() { return id; }
        public int durability() { return durability; }
        public float outputMultiplier() { return outputMultiplier; }
        public float heatWearFactor() { return heatWearFactor; }
        public int r() { return r; }
        public int g() { return g; }
        public int b() { return b; }

        public static Tier byOrdinal(int idx) {
            Tier[] vals = values();
            return (idx >= 0 && idx < vals.length) ? vals[idx] : STEEL;
        }
    }

    private final Tier tier;

    public TurbineRotorItem(Tier tier, Properties properties) {
        super(properties.stacksTo(1).durability(tier.durability()));
        this.tier = tier;
    }

    public Tier tier() {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int left = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
        int pct = (int) Math.round(100.0 * left / Math.max(1, stack.getMaxDamage()));
        tooltip.add(Component.translatable("tooltip.livingadventurers.rotor.mult",
                String.format("%.2f", tier.outputMultiplier())).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.livingadventurers.rotor.durability", left, stack.getMaxDamage(), pct)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.livingadventurers.rotor.use").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
