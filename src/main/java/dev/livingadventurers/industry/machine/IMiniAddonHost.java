package dev.livingadventurers.industry.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Implemented by BlockEntities hosting 4 snap-in 1/4-block Mini-Addons on a 2x2 rear mounting grid. */
public interface IMiniAddonHost {
    @Nullable
    AddonType getAddon(int slot);

    boolean tryInstallAddon(int slot, AddonType type, Player player, ItemStack handStack);

    ItemStack removeAddon(int slot);

    Direction addonMountFace();

    /**
     * Converts a hit point on a horizontal face into quadrant index 0..3:
     * 0 = top-left, 1 = top-right, 2 = bottom-left, 3 = bottom-right (looking directly at that face).
     */
    static int quadrantFromHit(BlockPos blockPos, Direction face, Vec3 hitLocation) {
        double lx = hitLocation.x - blockPos.getX();
        double ly = hitLocation.y - blockPos.getY();
        double lz = hitLocation.z - blockPos.getZ();
        double u = switch (face) {
            case NORTH -> 1.0 - lx;
            case SOUTH -> lx;
            case EAST -> 1.0 - lz;
            case WEST -> lz;
            default -> lx;
        };
        boolean right = u >= 0.5;
        boolean bottom = ly < 0.5;
        return (bottom ? 2 : 0) + (right ? 1 : 0);
    }
}
