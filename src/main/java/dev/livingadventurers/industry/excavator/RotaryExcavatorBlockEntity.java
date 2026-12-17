package dev.livingadventurers.industry.excavator;

import dev.livingadventurers.dungeon.DungeonProtection;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.IndustrySounds;
import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.energy.ModEnergyStorage;
import dev.livingadventurers.industry.machine.AddonType;
import dev.livingadventurers.industry.machine.HeavyMachineFrameBlock;
import dev.livingadventurers.industry.machine.IMiniAddonHost;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Bucket-Wheel Rotary Excavator with grounded 5x3x3 Docking Station on the rim of a Circular Quarry (R = 11, Ø = 23):
 * - Docking Station stays safely on solid ground outside the pit (Power Port, Output Port, 2 Addons, Fluid/Ore Modules)
 * - Giant 9x12x20 GeckoLib Bucket-Wheel Excavator sits in the center of the circular pit (13 blocks in front of Controller)
 *   and descends smoothly layer-by-layer down to bedrock, linked by a suspended conduit pipe!
 * - Excavates in synchronized clockwise polar sectors: turret_rotator physically aims right at the disappearing blocks!
 */
public class RotaryExcavatorBlockEntity extends BlockEntity implements MenuProvider, GeoBlockEntity, IMiniAddonHost {
    public static final int CAPACITY = 5_000_000;
    public static final int MAX_RECEIVE = 100_000;
    public static final int FLUID_CAPACITY = 64_000;
    public static final int PIT_RADIUS = 11;           // Circular pit radius (diameter = 23 blocks)
    public static final int PIT_CENTER_FORWARD = 13;   // 13 blocks in front of Docking Station -> 1-block solid rim!
    public static final int BUFFER_SLOTS = 27;
    public static final int DATA_COUNT = 16;

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.bucket_wheel_excavator.idle");
    private static final RawAnimation ANIM_DIG  = RawAnimation.begin().thenLoop("animation.bucket_wheel_excavator.excavate_loop");

    /** Precomputed polar-sorted (dx, dz, worldYawDeg) cells for a circular pit of radius PIT_RADIUS. */
    private record PolarCell(int dx, int dz, float worldYawDeg) {}
    private static final List<PolarCell> CIRCLE_ORDER = buildCircleOrder();

    private static List<PolarCell> buildCircleOrder() {
        record SortEntry(int sector, int distSq, double cwAngle, int dx, int dz, float worldYawDeg) {}
        List<SortEntry> tmp = new ArrayList<>();
        double rMaxSq = (PIT_RADIUS + 0.35) * (PIT_RADIUS + 0.35);
        for (int dx = -PIT_RADIUS; dx <= PIT_RADIUS; dx++) {
            for (int dz = -PIT_RADIUS; dz <= PIT_RADIUS; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 <= rMaxSq) {
                    // World Y-rotation where GeckoLib boom (-Z) points directly at (dx, dz): worldRotY = atan2(-dx, -dz)
                    double worldRot = (dx == 0 && dz == 0) ? 0.0 : Math.atan2(-dx, -dz);
                    double cwAngle = (-worldRot) % (Math.PI * 2.0);
                    if (cwAngle < 0.0) cwAngle += Math.PI * 2.0;
                    int sector = (int) Math.floor(cwAngle / (Math.PI * 2.0) * 36.0) % 36;
                    tmp.add(new SortEntry(sector, d2, cwAngle, dx, dz, (float) Math.toDegrees(worldRot)));
                }
            }
        }
        // Strictly monotonic clockwise angular sweep (0° -> 360°): turret NEVER jerks backwards!
        tmp.sort(Comparator.comparingDouble(SortEntry::cwAngle)
                .thenComparingInt((SortEntry e) -> -e.distSq()));
        List<PolarCell> out = new ArrayList<>(tmp.size());
        for (SortEntry e : tmp) out.add(new PolarCell(e.dx(), e.dz(), e.worldYawDeg()));
        return List.copyOf(out);
    }

    private static final Set<Block> JUNK_BLOCKS = Set.of(
            Blocks.STONE, Blocks.DEEPSLATE, Blocks.COBBLESTONE, Blocks.COBBLED_DEEPSLATE,
            Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.PODZOL,
            Blocks.GRAVEL, Blocks.SAND, Blocks.RED_SAND, Blocks.SANDSTONE, Blocks.RED_SANDSTONE,
            Blocks.TUFF, Blocks.ANDESITE, Blocks.DIORITE, Blocks.GRANITE, Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK,
            Blocks.NETHERRACK, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.SOUL_SAND, Blocks.SOUL_SOIL, Blocks.END_STONE
    );

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final ModEnergyStorage energy = new ModEnergyStorage(CAPACITY, MAX_RECEIVE, 0, this::setChanged);
    private final IEnergyStorage inputView = energy.view(true, false);
    private final FluidTank fluidTank = new FluidTank(FLUID_CAPACITY) {
        @Override protected void onContentsChanged() { setChanged(); }
    };

    private final SimpleContainer bufferInv = new SimpleContainer(BUFFER_SLOTS) {
        @Override public void setChanged() { super.setChanged(); RotaryExcavatorBlockEntity.this.setChanged(); }
        @Override public boolean stillValid(Player player) { return formed && Container.stillValidBlockEntity(RotaryExcavatorBlockEntity.this, player); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return false; }
    };

    private final SimpleContainer fluidSlotInv = new SimpleContainer(2) {
        @Override public void setChanged() { super.setChanged(); RotaryExcavatorBlockEntity.this.setChanged(); }
        @Override public boolean stillValid(Player player) { return formed && Container.stillValidBlockEntity(RotaryExcavatorBlockEntity.this, player); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot == 0 && stack.getCapability(Capabilities.FluidHandler.ITEM) != null;
        }
    };

    private final IItemHandler outputHandler = new IItemHandler() {
        @Override public int getSlots() { return BUFFER_SLOTS; }
        @Nonnull @Override public ItemStack getStackInSlot(int slot) { return bufferInv.getItem(slot); }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public boolean isItemValid(int slot, @Nonnull ItemStack stack) { return false; }
        @Nonnull @Override public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) { return stack; }

        @Nonnull @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot < 0 || slot >= BUFFER_SLOTS || amount <= 0) return ItemStack.EMPTY;
            ItemStack cur = bufferInv.getItem(slot);
            if (cur.isEmpty()) return ItemStack.EMPTY;
            int take = Math.min(amount, cur.getCount());
            ItemStack out = cur.copyWithCount(take);
            if (!simulate) { cur.shrink(take); bufferInv.setChanged(); }
            return out;
        }
    };

    /** Strictly 2 Mini-Addon slots (Speed or Efficiency ONLY!) mounted on rear-center of Docking Station (2, 1, 2). */
    private final AddonType[] installedAddons = new AddonType[2];

    private boolean checked;
    private boolean formed;
    private boolean running;
    private boolean hasFluidModule;
    private boolean hasOreModule;
    private boolean oresOnlyFilter = false;
    private boolean silkTouch = false;
    private boolean showMarkers = true;
    private int soundVolume = 4;
    private boolean disassembling = false;

    // Circular pit polar scan cursor
    private int scanIdx = 0;
    private int scanY = Integer.MIN_VALUE;
    private boolean finished = false;
    private int blocksMined = 0;
    private int digCooldown = 0;
    private float targetTurretYawDeg = 0.0F;
    private float lastSyncedYawDeg = 0.0F;

    // Client synced fields for GeckoLib animation, smooth turret aiming, smooth descent & circular markers
    private boolean clientWorking = false;
    private boolean clientShowMarkers = true;
    private int clientScanY = Integer.MIN_VALUE;
    private float clientTargetYawDeg = 0.0F;
    private float clientTurretYawDeg = 0.0F;
    private float prevClientTurretYawDeg = 0.0F;
    private float clientDescent = 0.0F;
    private float prevClientDescent = 0.0F;
    private boolean clientPoseInitialized = false;
    private int clientFillPct = 0;
    private int lastSyncedFillPct = -1;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> EnergyUtil.lo16(energy.getEnergyStored());
                case 1 -> EnergyUtil.hi16(energy.getEnergyStored());
                case 2 -> EnergyUtil.lo16(energy.getMaxEnergyStored());
                case 3 -> EnergyUtil.hi16(energy.getMaxEnergyStored());
                case 4 -> EnergyUtil.lo16(activeRfPerTick());
                case 5 -> EnergyUtil.hi16(activeRfPerTick());
                case 6 -> EnergyUtil.lo16(blocksMined);
                case 7 -> EnergyUtil.hi16(blocksMined);
                case 8 -> currentScanY();
                case 9 -> (running ? 1 : 0)
                        | (oresOnlyFilter && hasOreModule ? 2 : 0)
                        | (silkTouch ? 4 : 0)
                        | (finished ? 8 : 0)
                        | (hasFluidModule ? 16 : 0)
                        | (hasOreModule ? 32 : 0)
                        | (showMarkers ? 64 : 0)
                        | (canDisassemble() ? 128 : 0);
                case 10 -> (speedAddonCount() & 3) | ((effAddonCount() & 3) << 2);
                case 11 -> soundVolume;
                case 12 -> EnergyUtil.lo16(fluidTank.getFluidAmount());
                case 13 -> EnergyUtil.hi16(fluidTank.getFluidAmount());
                case 14 -> fluidTank.isEmpty() ? -1 : BuiltInRegistries.FLUID.getId(fluidTank.getFluid().getFluid());
                case 15 -> (isInventoryEmpty() ? 1 : 0) | (fluidTank.isEmpty() ? 2 : 0);
                default -> 0;
            };
        }

        @Override public void set(int i, int v) {}
        @Override public int getCount() { return DATA_COUNT; }
    };

    public RotaryExcavatorBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.ROTARY_EXCAVATOR_BE.get(), pos, state);
    }

    // ---- GeckoLib 4 ----
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 8, state -> {
            state.setAnimation(clientWorking ? ANIM_DIG : ANIM_IDLE);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---- IMiniAddonHost (2 slots max: Speed & Efficiency ONLY!) ----
    @Override public Direction addonMountFace() { return facing().getOpposite(); }

    public BlockPos addonPanelBlockPos() {
        return localToWorld(2, 1, 2);
    }

    @Nullable
    @Override
    public AddonType getAddon(int slot) {
        return (slot >= 0 && slot < 2) ? installedAddons[slot] : null;
    }

    @Override
    public boolean tryInstallAddon(int slot, AddonType type, Player player, ItemStack handStack) {
        if (level == null || level.isClientSide() || type == null) return false;
        if (type != AddonType.SPEED && type != AddonType.EFFICIENCY) {
            player.displayClientMessage(Component.translatable("msg.livingadventurers.excavator.addon_invalid")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        int target = (slot >= 0 && slot < 2 && installedAddons[slot] == null) ? slot : -1;
        if (target < 0) {
            for (int i = 0; i < 2; i++) {
                if (installedAddons[i] == null) { target = i; break; }
            }
        }
        if (target < 0) {
            player.displayClientMessage(Component.translatable("msg.livingadventurers.excavator.addon_full")
                    .withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        installedAddons[target] = type;
        if (!player.isCreative()) handStack.shrink(1);
        setChanged();
        syncToClient();
        level.playSound(null, addonPanelBlockPos(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.75F, 1.35F);
        player.displayClientMessage(Component.translatable("msg.livingadventurers.excavator.addon_installed",
                new ItemStack(type.item()).getHoverName(), totalAddons()).withStyle(ChatFormatting.GREEN), true);
        return true;
    }

    @Override
    public ItemStack removeAddon(int slot) {
        if (slot < 0 || slot >= 2 || installedAddons[slot] == null) return ItemStack.EMPTY;
        AddonType removed = installedAddons[slot];
        installedAddons[slot] = null;
        setChanged();
        syncToClient();
        return new ItemStack(removed.item());
    }

    public int speedAddonCount() {
        int c = 0;
        for (AddonType t : installedAddons) if (t == AddonType.SPEED) c++;
        return c;
    }

    public int effAddonCount() {
        int c = 0;
        for (AddonType t : installedAddons) if (t == AddonType.EFFICIENCY) c++;
        return c;
    }

    public int totalAddons() {
        int c = 0;
        for (AddonType t : installedAddons) if (t != null) c++;
        return c;
    }

    public void dropAddons(Level level, BlockPos pos) {
        for (int i = 0; i < 2; i++) {
            if (installedAddons[i] != null) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        new ItemStack(installedAddons[i].item()));
                installedAddons[i] = null;
            }
        }
    }

    // ---- Core getters & smooth client interpolation ----
    public Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(RotaryExcavatorBlock.FACING) ? s.getValue(RotaryExcavatorBlock.FACING) : Direction.NORTH;
    }

    public ModEnergyStorage energy() { return energy; }
    public IEnergyStorage inputView() { return inputView; }
    public FluidTank fluidTank() { return fluidTank; }
    public Container bufferContainer() { return bufferInv; }
    public Container fluidSlotContainer() { return fluidSlotInv; }
    public IItemHandler outputHandler() { return outputHandler; }
    public boolean formed() { return formed; }
    public boolean clientWorking() { return clientWorking; }
    public boolean clientShowMarkers() { return clientShowMarkers; }
    public boolean isDisassembling() { return disassembling; }
    public float volumeFraction() { return Math.max(0, Math.min(4, soundVolume)) * 0.25F; }

    public int currentScanY() {
        return scanY == Integer.MIN_VALUE ? (worldPosition.getY() - 1) : scanY;
    }

    public int clientScanY() {
        return clientScanY == Integer.MIN_VALUE ? (worldPosition.getY() - 1) : clientScanY;
    }

    public float targetDescentBlocks() {
        int groundY = worldPosition.getY() - 1;
        return Math.max(0.0F, groundY - clientScanY());
    }

    public int clientFillPct() {
        return clientFillPct;
    }

    /** Dedicated 20-TPS client tick: smoothly steps turret yaw & vertical descent with capped velocity (ZERO per-frame jitter!). */
    public static void clientTick(Level level, BlockPos pos, BlockState state, RotaryExcavatorBlockEntity be) {
        if (!state.hasProperty(RotaryExcavatorBlock.FORMED) || !state.getValue(RotaryExcavatorBlock.FORMED)) return;

        float targetDescent = be.targetDescentBlocks();
        if (!be.clientPoseInitialized) {
            be.clientPoseInitialized = true;
            be.clientTurretYawDeg = be.clientTargetYawDeg;
            be.prevClientTurretYawDeg = be.clientTargetYawDeg;
            be.clientDescent = targetDescent;
            be.prevClientDescent = targetDescent;
            return;
        }

        be.prevClientTurretYawDeg = be.clientTurretYawDeg;
        float yawDelta = Mth.wrapDegrees(be.clientTargetYawDeg - be.clientTurretYawDeg);
        float maxStep = 2.6F + be.speedAddonCount() * 1.4F; // smooth max degrees/tick
        float stepYaw = Mth.clamp(yawDelta * 0.22F, -maxStep, maxStep);
        if (Math.abs(yawDelta) < 0.05F) {
            be.clientTurretYawDeg = be.clientTargetYawDeg;
        } else {
            be.clientTurretYawDeg = Mth.wrapDegrees(be.clientTurretYawDeg + stepYaw);
        }

        be.prevClientDescent = be.clientDescent;
        float descDelta = targetDescent - be.clientDescent;
        float stepDesc = Mth.clamp(descDelta * 0.12F, -0.10F, 0.10F);
        if (Math.abs(descDelta) < 0.005F) {
            be.clientDescent = targetDescent;
        } else {
            be.clientDescent += stepDesc;
        }
    }

    /** Pure read-only render interpolation — safe to call multiple times per frame (base pass + glowmask pass). */
    public float smoothDescent(float partialTick) {
        return Mth.lerp(partialTick, prevClientDescent, clientDescent);
    }

    /** Pure read-only shortest-arc render interpolation for turret_rotator (zero per-frame mutation!). */
    public float smoothTurretYawDeg(float partialTick) {
        float diff = Mth.wrapDegrees(clientTurretYawDeg - prevClientTurretYawDeg);
        return Mth.wrapDegrees(prevClientTurretYawDeg + diff * partialTick);
    }

    public int activeRfPerTick() {
        double base = 5_000.0 * Math.pow(2.0, speedAddonCount());
        double eff = Math.max(0.40, 1.0 - 0.20 * effAddonCount());
        double silk = silkTouch ? 1.5 : 1.0;
        double fluid = hasFluidModule ? 1.15 : 1.0;
        return (int) Math.round(base * eff * silk * fluid);
    }

    /**
     * Grounded 5x3x3 Docking Station local coordinates:
     * lx in 0..4 (left -> right), ly in 0..2 (bottom -> top), lz in 0..2 (front -> back away from pit).
     * Controller sits at (2, 1, 0) facing TOWARD the circular pit.
     */
    public BlockPos localToWorld(int lx, int ly, int lz) {
        Direction front = facing();
        Direction back = front.getOpposite();
        Direction right = front.getCounterClockWise();
        return worldPosition.relative(right, lx - 2).relative(back, lz).above(ly - 1);
    }

    /** Center of the circular pit (ground level y = controller.y - 1, 13 blocks in front of the Docking Station). */
    public BlockPos pitCenterPos() {
        return worldPosition.relative(facing(), PIT_CENTER_FORWARD).below(1);
    }

    public boolean containsPart(BlockPos p) {
        BlockPos c0 = localToWorld(0, 0, 0);
        BlockPos c1 = localToWorld(4, 2, 2);
        int minX = Math.min(c0.getX(), c1.getX()), maxX = Math.max(c0.getX(), c1.getX());
        int minY = Math.min(c0.getY(), c1.getY()), maxY = Math.max(c0.getY(), c1.getY());
        int minZ = Math.min(c0.getZ(), c1.getZ()), maxZ = Math.max(c0.getZ(), c1.getZ());
        return p.getX() >= minX && p.getX() <= maxX && p.getY() >= minY && p.getY() <= maxY
                && p.getZ() >= minZ && p.getZ() <= maxZ;
    }

    public boolean isAdjacentToChassis(BlockPos p) {
        if (containsPart(p)) return false;
        BlockPos c0 = localToWorld(0, 0, 0);
        BlockPos c1 = localToWorld(4, 2, 2);
        int minX = Math.min(c0.getX(), c1.getX()), maxX = Math.max(c0.getX(), c1.getX());
        int minY = Math.min(c0.getY(), c1.getY()), maxY = Math.max(c0.getY(), c1.getY());
        int minZ = Math.min(c0.getZ(), c1.getZ()), maxZ = Math.max(c0.getZ(), c1.getZ());
        int dx = p.getX() < minX ? minX - p.getX() : p.getX() > maxX ? p.getX() - maxX : 0;
        int dy = p.getY() < minY ? minY - p.getY() : p.getY() > maxY ? p.getY() - maxY : 0;
        int dz = p.getZ() < minZ ? minZ - p.getZ() : p.getZ() > maxZ ? p.getZ() - maxZ : 0;
        return dx + dy + dz == 1;
    }

    private List<BlockPos> findAttachedModules(Level level) {
        List<BlockPos> found = new ArrayList<>();
        BlockPos c0 = localToWorld(0, 0, 0);
        BlockPos c1 = localToWorld(4, 2, 2);
        int minX = Math.min(c0.getX(), c1.getX()) - 1, maxX = Math.max(c0.getX(), c1.getX()) + 1;
        int minY = Math.min(c0.getY(), c1.getY()) - 1, maxY = Math.max(c0.getY(), c1.getY()) + 1;
        int minZ = Math.min(c0.getZ(), c1.getZ()) - 1, maxZ = Math.max(c0.getZ(), c1.getZ()) + 1;
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!isAdjacentToChassis(p)) continue;
                    if (level.getBlockState(p).getBlock() instanceof ExcavatorModuleBlock) {
                        found.add(p);
                    }
                }
            }
        }
        return found;
    }

    /**
     * Validates the grounded 5x3x3 Excavator Docking Station:
     * - y=0 (5x3): x=0,4 -> 6 Heavy Machine Frames; x=1..3 -> 9 Excavator Casings
     * - y=1 (5x3): (2,1,0)=Controller, (1,1,0)&(3,1,0)=Tungsten Glass, (1,1,2)=Power Port, (3,1,2)=Output Port, rest=Excavator Casing
     * - y=2 (3x3 roof over x=1..3, z=0..2): 9 Excavator Casings
     */
    private boolean matchesDockingStation(Level level) {
        for (int y = 0; y <= 2; y++) {
            for (int x = 0; x <= 4; x++) {
                for (int z = 0; z <= 2; z++) {
                    BlockPos p = localToWorld(x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (y == 0) {
                        if (x == 0 || x == 4) {
                            if (!s.is(IndustryRegistry.HEAVY_MACHINE_FRAME.get())) return false;
                        } else {
                            if (!s.is(IndustryRegistry.EXCAVATOR_CASING.get())) return false;
                        }
                    } else if (y == 1) {
                        if (x == 2 && z == 0) {
                            if (!p.equals(worldPosition)) return false;
                        } else if ((x == 1 || x == 3) && z == 0) {
                            if (!s.is(IndustryRegistry.TUNGSTEN_GLASS.get())) return false;
                        } else if (x == 1 && z == 2) {
                            if (!s.is(IndustryRegistry.EXCAVATOR_POWER_PORT.get())) return false;
                        } else if (x == 3 && z == 2) {
                            if (!s.is(IndustryRegistry.EXCAVATOR_OUTPUT_PORT.get())) return false;
                        } else {
                            if (!s.is(IndustryRegistry.EXCAVATOR_CASING.get())) return false;
                        }
                    } else { // y == 2: 3x3 roof over center
                        if (x >= 1 && x <= 3) {
                            if (!s.is(IndustryRegistry.EXCAVATOR_CASING.get())) return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    public void recount(Level level) {
        if (level.isClientSide() || disassembling) return;
        checked = true;
        boolean ok = matchesDockingStation(level);
        if (ok) {
            formed = true;
            setPartsFormed(level, true);
            bindPorts(level, worldPosition);
            boolean fluidM = false, oreM = false;
            for (BlockPos mp : findAttachedModules(level)) {
                if (level.getBlockState(mp).getBlock() instanceof ExcavatorModuleBlock mod) {
                    if (mod.kind() == ExcavatorModuleBlock.Kind.FLUID_PUMP) fluidM = true;
                    if (mod.kind() == ExcavatorModuleBlock.Kind.ORE_FILTER) oreM = true;
                }
            }
            hasFluidModule = fluidM;
            hasOreModule = oreM;
            if (!hasOreModule) oresOnlyFilter = false;
        } else {
            unbindPorts(level);
            setPartsFormed(level, false);
            formed = false;
            running = false;
            hasFluidModule = false;
            hasOreModule = false;
        }
        syncToClient();
    }

    public void setPartsFormed(Level level, boolean value) {
        if (level.isClientSide()) return;
        for (int y = 0; y <= 2; y++) {
            for (int x = 0; x <= 4; x++) {
                for (int z = 0; z <= 2; z++) {
                    if (y == 2 && (x == 0 || x == 4)) continue;
                    BlockPos p = localToWorld(x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (s.hasProperty(ExcavatorCasingBlock.FORMED) && s.getValue(ExcavatorCasingBlock.FORMED) != value) {
                        level.setBlock(p, s.setValue(ExcavatorCasingBlock.FORMED, value), 2 | 16);
                    } else if (s.hasProperty(HeavyMachineFrameBlock.FORMED) && s.getValue(HeavyMachineFrameBlock.FORMED) != value) {
                        level.setBlock(p, s.setValue(HeavyMachineFrameBlock.FORMED, value), 2 | 16);
                    }
                }
            }
        }
    }

    private void bindPorts(Level level, @Nullable BlockPos ctrl) {
        BlockPos pPort = localToWorld(1, 1, 2);
        if (level.isLoaded(pPort) && level.getBlockEntity(pPort) instanceof ExcavatorPowerPortBlockEntity be) {
            be.bindController(ctrl);
        }
        BlockPos oPort = localToWorld(3, 1, 2);
        if (level.isLoaded(oPort) && level.getBlockEntity(oPort) instanceof ExcavatorOutputPortBlockEntity be) {
            be.bindController(ctrl);
        }
    }

    public void unbindPorts(Level level) {
        bindPorts(level, null);
    }

    public boolean isInventoryEmpty() {
        for (int i = 0; i < BUFFER_SLOTS; i++) {
            if (!bufferInv.getItem(i).isEmpty()) return false;
        }
        return fluidSlotInv.getItem(0).isEmpty() && fluidSlotInv.getItem(1).isEmpty();
    }

    public boolean canDisassemble() {
        return formed && finished && isInventoryEmpty() && fluidTank.isEmpty();
    }

    public void toggleRunning() { if (formed) { running = !running; setChanged(); syncToClient(); } }
    public void toggleFilter() { if (hasOreModule) { oresOnlyFilter = !oresOnlyFilter; setChanged(); } }
    public void toggleSilk() { silkTouch = !silkTouch; setChanged(); }
    public void toggleMarkers() { showMarkers = !showMarkers; setChanged(); syncToClient(); }
    public void cycleSoundVolume() { soundVolume = (soundVolume + 4) % 5; setChanged(); syncToClient(); }

    public void resetQuarry() {
        scanIdx = 0;
        scanY = pitCenterPos().getY() + 3;
        finished = false;
        setChanged();
        syncToClient();
    }

    /** Packs up the entire 5x3x3 Docking Station, attached modules & addons once bedrock is reached and storage is empty! */
    public void tryDisassemble(Player player) {
        if (!(level instanceof ServerLevel sl) || !formed) return;
        if (!finished) {
            player.displayClientMessage(Component.translatable("msg.livingadventurers.excavator.not_at_bedrock")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        if (!isInventoryEmpty() || !fluidTank.isEmpty()) {
            player.displayClientMessage(Component.translatable("msg.livingadventurers.excavator.not_empty")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        disassembling = true;
        running = false;
        unbindPorts(sl);

        List<ItemStack> drops = new ArrayList<>();
        ItemStack ctrlStack = new ItemStack(IndustryRegistry.EXCAVATOR_CONTROLLER_ITEM.get());
        EnergyUtil.saveEnergy(ctrlStack, energy.getEnergyStored());
        drops.add(ctrlStack);

        for (int i = 0; i < 2; i++) {
            if (installedAddons[i] != null) {
                drops.add(new ItemStack(installedAddons[i].item()));
                installedAddons[i] = null;
            }
        }

        for (BlockPos mp : findAttachedModules(sl)) {
            BlockState ms = sl.getBlockState(mp);
            drops.add(new ItemStack(ms.getBlock()));
            sl.setBlock(mp, Blocks.AIR.defaultBlockState(), 3);
        }

        for (int y = 0; y <= 2; y++) {
            for (int x = 0; x <= 4; x++) {
                for (int z = 0; z <= 2; z++) {
                    if (y == 2 && (x == 0 || x == 4)) continue;
                    BlockPos p = localToWorld(x, y, z);
                    if (p.equals(worldPosition)) continue;
                    BlockState bs = sl.getBlockState(p);
                    if (!bs.isAir() && isDockingStationBlock(bs)) {
                        drops.add(new ItemStack(bs.getBlock()));
                        sl.removeBlockEntity(p);
                        sl.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }

        sl.removeBlockEntity(worldPosition);
        sl.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), 3);

        for (ItemStack item : drops) {
            if (!player.getInventory().add(item)) {
                player.drop(item, false);
            }
        }
        sl.playSound(null, player.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.0F, 1.2F);
        player.closeContainer();
        player.displayClientMessage(Component.translatable("msg.livingadventurers.excavator.disassembled")
                .withStyle(ChatFormatting.GREEN), true);
    }

    private static boolean isDockingStationBlock(BlockState s) {
        return s.is(IndustryRegistry.HEAVY_MACHINE_FRAME.get())
                || s.is(IndustryRegistry.EXCAVATOR_CASING.get())
                || s.is(IndustryRegistry.TUNGSTEN_GLASS.get())
                || s.is(IndustryRegistry.EXCAVATOR_POWER_PORT.get())
                || s.is(IndustryRegistry.EXCAVATOR_OUTPUT_PORT.get());
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.excavator_controller");
    }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new RotaryExcavatorMenu(id, inv, bufferInv, fluidSlotInv, data, this);
    }

    private boolean isValuable(BlockState state) {
        if (state.is(Tags.Blocks.ORES) || state.is(BlockTags.COAL_ORES) || state.is(BlockTags.IRON_ORES)
                || state.is(BlockTags.COPPER_ORES) || state.is(BlockTags.GOLD_ORES) || state.is(BlockTags.REDSTONE_ORES)
                || state.is(BlockTags.LAPIS_ORES) || state.is(BlockTags.DIAMOND_ORES) || state.is(BlockTags.EMERALD_ORES)) {
            return true;
        }
        return !JUNK_BLOCKS.contains(state.getBlock());
    }

    private boolean hasBufferSpace() {
        for (int i = 0; i < BUFFER_SLOTS; i++) {
            if (bufferInv.getItem(i).isEmpty()) return true;
        }
        return false;
    }

    private void insertDrop(ItemStack drop) {
        if (drop.isEmpty()) return;
        ItemStack rem = drop.copy();
        for (int i = 0; i < BUFFER_SLOTS && !rem.isEmpty(); i++) {
            ItemStack cur = bufferInv.getItem(i);
            if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, rem)) {
                int move = Math.min(rem.getCount(), cur.getMaxStackSize() - cur.getCount());
                if (move > 0) { cur.grow(move); rem.shrink(move); }
            }
        }
        for (int i = 0; i < BUFFER_SLOTS && !rem.isEmpty(); i++) {
            if (bufferInv.getItem(i).isEmpty()) {
                bufferInv.setItem(i, rem.copy());
                rem = ItemStack.EMPTY;
            }
        }
        bufferInv.setChanged();
    }

    private void processFluidContainerSlot() {
        if (fluidTank.isEmpty()) return;
        ItemStack in = fluidSlotInv.getItem(0);
        if (in.isEmpty()) return;
        var res = FluidUtil.tryFillContainer(in.copyWithCount(1), fluidTank, Integer.MAX_VALUE, null, false);
        if (!res.isSuccess()) return;
        ItemStack filled = res.getResult();
        ItemStack out = fluidSlotInv.getItem(1);
        if (!out.isEmpty() && (!ItemStack.isSameItemSameComponents(out, filled) || out.getCount() + filled.getCount() > out.getMaxStackSize())) {
            return;
        }
        var real = FluidUtil.tryFillContainer(in.copyWithCount(1), fluidTank, Integer.MAX_VALUE, null, true);
        if (real.isSuccess()) {
            in.shrink(1);
            if (out.isEmpty()) fluidSlotInv.setItem(1, real.getResult());
            else out.grow(real.getResult().getCount());
            fluidSlotInv.setChanged();
        }
    }

    private void pushOutputsToNeighbors(Level level) {
        BlockPos oPort = localToWorld(3, 1, 2);
        for (Direction dir : Direction.values()) {
            BlockPos adj = oPort.relative(dir);
            if (containsPart(adj)) continue;

            IItemHandler target = level.getCapability(Capabilities.ItemHandler.BLOCK, adj, dir.getOpposite());
            if (target != null) {
                for (int s = 0; s < BUFFER_SLOTS; s++) {
                    ItemStack stack = bufferInv.getItem(s);
                    if (stack.isEmpty()) continue;
                    ItemStack rem = stack.copy();
                    for (int t = 0; t < target.getSlots() && !rem.isEmpty(); t++) {
                        rem = target.insertItem(t, rem, false);
                    }
                    if (rem.getCount() != stack.getCount()) {
                        bufferInv.setItem(s, rem);
                        bufferInv.setChanged();
                        break;
                    }
                }
            }

            if (!fluidTank.isEmpty()) {
                IFluidHandler fTarget = level.getCapability(Capabilities.FluidHandler.BLOCK, adj, dir.getOpposite());
                if (fTarget != null) {
                    FluidStack offer = fluidTank.drain(2_000, IFluidHandler.FluidAction.SIMULATE);
                    if (!offer.isEmpty()) {
                        int filled = fTarget.fill(offer, IFluidHandler.FluidAction.EXECUTE);
                        if (filled > 0) fluidTank.drain(filled, IFluidHandler.FluidAction.EXECUTE);
                    }
                }
            }
        }
    }

    private ItemStack createVirtualPickaxe(ServerLevel sl) {
        ItemStack tool = new ItemStack(Items.NETHERITE_PICKAXE);
        if (silkTouch) {
            sl.registryAccess().lookup(Registries.ENCHANTMENT)
                    .flatMap(r -> r.get(Enchantments.SILK_TOUCH))
                    .ifPresent(holder -> tool.enchant(holder, 1));
        }
        return tool;
    }

    @Nullable
    private BlockPos nextTargetBlock(ServerLevel sl) {
        BlockPos center = pitCenterPos();
        if (scanY == Integer.MIN_VALUE) scanY = center.getY() + 3;
        int minY = sl.getMinBuildHeight() + 2;

        for (int tries = 0; tries < 128; tries++) {
            if (scanY < minY) {
                finished = true;
                running = false;
                return null;
            }
            if (scanIdx >= CIRCLE_ORDER.size()) {
                scanIdx = 0;
                scanY--;
                continue;
            }

            PolarCell cell = CIRCLE_ORDER.get(scanIdx++);
            BlockPos cand = new BlockPos(center.getX() + cell.dx(), scanY, center.getZ() + cell.dz());

            if (!sl.isLoaded(cand)) continue;
            if (containsPart(cand)) continue;
            BlockState s = sl.getBlockState(cand);
            if (s.getBlock() instanceof ExcavatorModuleBlock && isAdjacentToChassis(cand)) continue;
            if (s.isAir() || s.hasBlockEntity()) continue;
            if (DungeonProtection.isLocked(sl, cand)) continue;

            // Pump liquids inside circular pit if Fluid Pump Module is attached
            FluidState fs = s.getFluidState();
            if (!fs.isEmpty()) {
                if (hasFluidModule) {
                    if (fs.isSource()) {
                        FluidStack pumped = new FluidStack(fs.getType(), 1000);
                        int fit = fluidTank.fill(pumped, IFluidHandler.FluidAction.SIMULATE);
                        if (fit == 1000) {
                            fluidTank.fill(pumped, IFluidHandler.FluidAction.EXECUTE);
                            sl.setBlock(cand, Blocks.AIR.defaultBlockState(), 2);
                        }
                    } else if (s.getBlock() instanceof LiquidBlock) {
                        sl.setBlock(cand, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                continue;
            }

            if (s.getDestroySpeed(sl, cand) < 0.0F) continue;
            // Synchronize turret yaw directly toward this disappearing block!
            if (cell.dx() != 0 || cell.dz() != 0) {
                targetTurretYawDeg = cell.worldYawDeg();
            }
            return cand;
        }
        return null;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RotaryExcavatorBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || be.disassembling) return;
        if (!be.checked || level.getGameTime() % 20 == 0) {
            be.recount(level);
        }
        if (!be.formed) return;

        be.processFluidContainerSlot();
        if (level.getGameTime() % 4 == 0) {
            be.pushOutputsToNeighbors(level);
        }

        boolean workingNow = false;
        int rfCost = be.activeRfPerTick();
        int prevY = be.currentScanY();

        if (be.running && !be.finished && be.energy.getEnergyStored() >= rfCost && be.hasBufferSpace()) {
            be.energy.consumeEnergyInternal(rfCost);
            workingNow = true;

            // Deliberate, synchronized digging cadence:
            // 0 Speed Addons -> 1 block every 3 ticks (~6.7/s -> ~60s per 360° circular sweep!)
            // 1 Speed Addon  -> 1 block every 2 ticks (10/s -> ~40s per sweep)
            // 2 Speed Addons -> 1 block every 1 tick  (20/s -> ~20s per sweep)
            int spd = be.speedAddonCount();
            int stepInterval = spd >= 2 ? 1 : spd == 1 ? 2 : 3;

            if (++be.digCooldown >= stepInterval) {
                be.digCooldown = 0;
                BlockPos target = be.nextTargetBlock(sl);
                if (target != null) {
                    ItemStack pick = be.createVirtualPickaxe(sl);
                    boolean filterActive = be.hasOreModule && be.oresOnlyFilter;
                    BlockState ts = sl.getBlockState(target);
                    boolean keep = !filterActive || be.isValuable(ts);
                    if (keep) {
                        List<ItemStack> drops = Block.getDrops(ts, sl, target, null, null, pick);
                        for (ItemStack d : drops) be.insertDrop(d);
                    }
                    sl.setBlock(target, Blocks.AIR.defaultBlockState(), 2);
                    be.blocksMined++;
                    sl.sendParticles(ParticleTypes.CLOUD, target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5,
                            2, 0.28, 0.22, 0.28, 0.02);
                }
            }

            if (level.getGameTime() % 18 == 0) {
                IndustrySounds.playExcavatorDig(sl, pos, be.volumeFraction());
            }
            be.setChanged();
        }

        int fillPct = be.computeBufferFillPct();
        boolean fillChanged = Math.abs(fillPct - be.lastSyncedFillPct) >= 4;
        boolean yawMoved = Math.abs(Mth.wrapDegrees(be.targetTurretYawDeg - be.lastSyncedYawDeg)) >= 1.5F;
        if (workingNow != be.clientWorking || prevY != be.currentScanY() || fillChanged || (yawMoved && level.getGameTime() % 4 == 0)) {
            be.clientWorking = workingNow;
            be.lastSyncedYawDeg = be.targetTurretYawDeg;
            be.lastSyncedFillPct = fillPct;
            be.syncToClient();
        }
    }

    private int computeBufferFillPct() {
        int occupied = 0;
        for (int i = 0; i < BUFFER_SLOTS; i++) {
            ItemStack st = bufferInv.getItem(i);
            if (!st.isEmpty()) occupied += Math.max(1, st.getCount() * 100 / Math.max(1, st.getMaxStackSize()));
        }
        return Math.min(100, occupied / BUFFER_SLOTS);
    }

    public void syncToClient() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putBoolean("Running", running);
        tag.putBoolean("OresOnly", oresOnlyFilter);
        tag.putBoolean("Silk", silkTouch);
        tag.putBoolean("Markers", showMarkers);
        tag.putInt("SoundVol", soundVolume);
        tag.putInt("FillPct", computeBufferFillPct());
        tag.putInt("SIdx", scanIdx);
        tag.putInt("SY", scanY);
        tag.putFloat("Yaw", targetTurretYawDeg);
        tag.putBoolean("Finished", finished);
        tag.putInt("Mined", blocksMined);

        int[] ad = new int[2];
        for (int i = 0; i < 2; i++) ad[i] = installedAddons[i] == null ? -1 : installedAddons[i].ordinal();
        tag.putIntArray("Addons", ad);

        CompoundTag tankTag = new CompoundTag();
        fluidTank.writeToNBT(registries, tankTag);
        tag.put("FluidTank", tankTag);

        NonNullList<ItemStack> list = NonNullList.withSize(BUFFER_SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < BUFFER_SLOTS; i++) list.set(i, bufferInv.getItem(i));
        ContainerHelper.saveAllItems(tag, list, registries);

        CompoundTag fSlotsTag = new CompoundTag();
        NonNullList<ItemStack> fl = NonNullList.withSize(2, ItemStack.EMPTY);
        fl.set(0, fluidSlotInv.getItem(0));
        fl.set(1, fluidSlotInv.getItem(1));
        ContainerHelper.saveAllItems(fSlotsTag, fl, registries);
        tag.put("FluidSlots", fSlotsTag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.setEnergy(tag.getInt("Energy"));
        running = tag.getBoolean("Running");
        oresOnlyFilter = tag.getBoolean("OresOnly");
        silkTouch = tag.getBoolean("Silk");
        showMarkers = !tag.contains("Markers") || tag.getBoolean("Markers");
        soundVolume = tag.contains("SoundVol") ? Math.max(0, Math.min(4, tag.getInt("SoundVol"))) : 4;
        scanIdx = Math.max(0, Math.min(CIRCLE_ORDER.size(), tag.getInt("SIdx")));
        scanY = tag.contains("SY") ? tag.getInt("SY") : Integer.MIN_VALUE;
        targetTurretYawDeg = tag.getFloat("Yaw");
        finished = tag.getBoolean("Finished");
        blocksMined = tag.getInt("Mined");

        int[] ad = tag.getIntArray("Addons");
        if (ad.length == 2) {
            for (int i = 0; i < 2; i++) installedAddons[i] = AddonType.byOrdinal(ad[i]);
        }
        if (tag.contains("FluidTank")) {
            fluidTank.readFromNBT(registries, tag.getCompound("FluidTank"));
        }

        NonNullList<ItemStack> list = NonNullList.withSize(BUFFER_SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, list, registries);
        for (int i = 0; i < BUFFER_SLOTS; i++) bufferInv.setItem(i, list.get(i));

        if (tag.contains("FluidSlots")) {
            NonNullList<ItemStack> fl = NonNullList.withSize(2, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag.getCompound("FluidSlots"), fl, registries);
            fluidSlotInv.setItem(0, fl.get(0));
            fluidSlotInv.setItem(1, fl.get(1));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Working", clientWorking);
        tag.putBoolean("Markers", showMarkers);
        tag.putInt("ScanY", currentScanY());
        tag.putFloat("Yaw", targetTurretYawDeg);
        tag.putInt("SoundVol", soundVolume);
        tag.putInt("FillPct", computeBufferFillPct());
        int[] ad = new int[2];
        for (int i = 0; i < 2; i++) ad[i] = installedAddons[i] == null ? -1 : installedAddons[i].ordinal();
        tag.putIntArray("Addons", ad);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        clientWorking = tag.getBoolean("Working");
        clientShowMarkers = !tag.contains("Markers") || tag.getBoolean("Markers");
        clientScanY = tag.contains("ScanY") ? tag.getInt("ScanY") : (worldPosition.getY() - 1);
        clientTargetYawDeg = tag.getFloat("Yaw");
        if (tag.contains("SoundVol")) soundVolume = Math.max(0, Math.min(4, tag.getInt("SoundVol")));
        clientFillPct = tag.getInt("FillPct");
        int[] ad = tag.getIntArray("Addons");
        if (ad.length == 2) {
            for (int i = 0; i < 2; i++) installedAddons[i] = AddonType.byOrdinal(ad[i]);
        }
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider lookupProvider) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) handleUpdateTag(tag, lookupProvider);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
