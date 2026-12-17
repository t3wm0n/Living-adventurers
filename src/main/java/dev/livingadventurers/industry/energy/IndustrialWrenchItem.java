package dev.livingadventurers.industry.energy;

import dev.livingadventurers.industry.HandRollingMillBlockEntity;
import dev.livingadventurers.industry.machine.AbstractPoweredMachineBlockEntity;
import dev.livingadventurers.industry.machine.AtomicAssemblerBlockEntity;
import dev.livingadventurers.industry.excavator.ExcavatorCasingBlock;
import dev.livingadventurers.industry.excavator.RotaryExcavatorBlockEntity;
import dev.livingadventurers.industry.machine.HeavyMachineFrameBlock;
import dev.livingadventurers.industry.machine.IMiniAddonHost;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

/**
 * Industrial Wrench:
 * - RMB on machine 2x2 rear panel: extracts clicked Mini-Addon module cleanly.
 * - RMB on machine side / Energy Cell: cycles INPUT / OUTPUT / DISABLED (or rotates on front face).
 * - Shift+RMB: dismantles industrial block/cable preserving RF energy.
 */
public class IndustrialWrenchItem extends Item {
    public IndustrialWrenchItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof IndustrialWrenchItem)) return;
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        Player player = event.getEntity();
        Direction face = event.getFace() == null ? Direction.NORTH : event.getFace();
        Vec3 hitLoc = event.getHitVec() != null ? event.getHitVec().getLocation() : Vec3.atCenterOf(pos);

        // 1. Check Mini-Addon removal on 4x4x4 Atomic Assembler rear panel (HeavyMachineFrameBlock)
        if (!player.isShiftKeyDown() && state.getBlock() instanceof HeavyMachineFrameBlock) {
            AtomicAssemblerBlockEntity owner = HeavyMachineFrameBlock.findOwner(level, pos);
            if (owner != null && owner.formed() && pos.equals(owner.addonPanelBlockPos()) && face == owner.addonMountFace()) {
                int quad = IMiniAddonHost.quadrantFromHit(pos, face, hitLoc);
                if (owner.getAddon(quad) != null) {
                    if (!level.isClientSide()) {
                        ItemStack removed = owner.removeAddon(quad);
                        if (!removed.isEmpty() && !player.getInventory().add(removed)) player.drop(removed, false);
                        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.75F, 1.3F);
                    }
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
                    return;
                }
            }
        }

        // 1b. Check Mini-Addon removal on Rotary Excavator rear-center panel (ExcavatorCasingBlock)
        if (!player.isShiftKeyDown() && state.getBlock() instanceof ExcavatorCasingBlock) {
            RotaryExcavatorBlockEntity owner = ExcavatorCasingBlock.findOwner(level, pos);
            if (owner != null && owner.formed() && pos.equals(owner.addonPanelBlockPos()) && face == owner.addonMountFace()) {
                int quad = IMiniAddonHost.quadrantFromHit(pos, face, hitLoc) & 1;
                if (owner.getAddon(quad) != null) {
                    if (!level.isClientSide()) {
                        ItemStack removed = owner.removeAddon(quad);
                        if (!removed.isEmpty() && !player.getInventory().add(removed)) player.drop(removed, false);
                        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.75F, 1.3F);
                    }
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
                    return;
                }
            }
        }

        // 2. Check Mini-Addon removal on single-block machines (Induction Mill, Fragmentator, Polymerizer)
        if (!player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof IMiniAddonHost host
                && !(host instanceof AtomicAssemblerBlockEntity) && face == host.addonMountFace()) {
            int quad = IMiniAddonHost.quadrantFromHit(pos, face, hitLoc);
            if (host.getAddon(quad) != null) {
                if (!level.isClientSide()) {
                    ItemStack removed = host.removeAddon(quad);
                    if (!removed.isEmpty() && !player.getInventory().add(removed)) player.drop(removed, false);
                    level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.75F, 1.3F);
                }
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
                return;
            }
        }

        // 3. Check Energy Cable connection cut / reconnect on plain RMB
        if (!player.isShiftKeyDown() && state.getBlock() instanceof EnergyCableBlock cable) {
            InteractionResult cutRes = cable.onWrenchCut(state, level, pos, player, face, hitLoc);
            if (cutRes.consumesAction()) {
                event.setCanceled(true);
                event.setCancellationResult(cutRes);
                return;
            }
        }

        if (!(state.getBlock() instanceof IWrenchable wrenchable)) return;
        InteractionResult res = applyWrench(wrenchable, state, level, pos, player, face);
        if (res.consumesAction()) {
            event.setCanceled(true);
            event.setCancellationResult(res);
        }
    }

    private static InteractionResult applyWrench(IWrenchable wrenchable, BlockState state, Level level,
                                                 BlockPos pos, Player player, Direction face) {
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                ItemStack drop = wrenchable.createWrenchDrop(state, level, pos);
                if (level.getBlockEntity(pos) instanceof EnergyMachineBlockEntity be) {
                    be.dropExtraInventory(level, pos);
                } else if (level.getBlockEntity(pos) instanceof AbstractPoweredMachineBlockEntity mbe) {
                    mbe.dropInventory(level, pos);
                    mbe.dropAddons(level, pos);
                    if (mbe instanceof AtomicAssemblerBlockEntity asm) asm.setPartsFormed(level, false);
                } else if (level.getBlockEntity(pos) instanceof HandRollingMillBlockEntity mill && !mill.workpiece().isEmpty()) {
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, mill.workpiece());
                } else if (level.getBlockEntity(pos) instanceof dev.livingadventurers.industry.reactor.ReactorControllerBlockEntity rctrl) {
                    rctrl.unbindPorts(level);
                    Containers.dropContents(level, pos, rctrl.reserveContainer());
                } else if (level.getBlockEntity(pos) instanceof dev.livingadventurers.industry.reactor.SingularityStabilizerBlockEntity stab && stab.hasCore()) {
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            new ItemStack(dev.livingadventurers.ModRegistry.SINGULARITY_CORE.get()));
                } else if (level.getBlockEntity(pos) instanceof dev.livingadventurers.industry.excavator.RotaryExcavatorBlockEntity exc) {
                    exc.unbindPorts(level);
                    exc.setPartsFormed(level, false);
                    exc.dropAddons(level, pos);
                    Containers.dropContents(level, pos, exc.bufferContainer());
                    Containers.dropContents(level, pos, exc.fluidSlotContainer());
                }
                level.removeBlockEntity(pos);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                if (!drop.isEmpty() && !player.getInventory().add(drop)) {
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, drop);
                }
                if (level instanceof ServerLevel sl) {
                    sl.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.75F, 1.35F);
                    sl.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            8, 0.25, 0.25, 0.25, 0.04);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        InteractionResult res = wrenchable.onWrenchRotate(state, level, pos, player, face);
        if (res.consumesAction() && !level.isClientSide()) {
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.7F, 1.2F);
        }
        return res;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        BlockState state = level.getBlockState(pos);
        if (!player.isShiftKeyDown() && state.getBlock() instanceof EnergyCableBlock cable) {
            return cable.onWrenchCut(state, level, pos, player, context.getClickedFace(), context.getClickLocation());
        }
        if (!(state.getBlock() instanceof IWrenchable wrenchable)) return InteractionResult.PASS;
        return applyWrench(wrenchable, state, level, pos, player, context.getClickedFace());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.livingadventurers.industrial_wrench.1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.livingadventurers.industrial_wrench.2").withStyle(ChatFormatting.AQUA));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
