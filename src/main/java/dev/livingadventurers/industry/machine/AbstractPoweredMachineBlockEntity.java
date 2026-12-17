package dev.livingadventurers.industry.machine;

import dev.livingadventurers.industry.energy.EnergyCableBlock;
import dev.livingadventurers.industry.energy.EnergySideMode;
import dev.livingadventurers.industry.energy.ISideConfigurable;
import dev.livingadventurers.industry.energy.ModEnergyStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

import javax.annotation.Nullable;
import java.util.Arrays;

/**
 * Shared base for Stage 3 RF machines:
 * - Per-face configurable RF INPUT / DISABLED with visual port overlays & instant cable detach
 * - 4 built-in 1/4-block Mini-Addon sockets directly on the 2x2 rear mounting grid
 */
public abstract class AbstractPoweredMachineBlockEntity extends BlockEntity
        implements MenuProvider, ISideConfigurable, IMiniAddonHost {
    protected final int baseCapacity;
    protected final int baseReceive;
    protected ModEnergyStorage energy;
    protected IEnergyStorage inputView;
    protected final EnergySideMode[] sides = new EnergySideMode[6];
    protected final AddonType[] installedAddons = new AddonType[4];
    protected AddonStats addons = AddonStats.NONE;
    protected boolean working;
    protected int soundVolume = 4;

    protected AbstractPoweredMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
                                                int baseCapacity, int baseReceive) {
        super(type, pos, state);
        this.baseCapacity = baseCapacity;
        this.baseReceive = baseReceive;
        this.energy = new ModEnergyStorage(baseCapacity, baseReceive, 0, this::setChanged);
        this.inputView = this.energy.view(true, false);
        initDefaultSides(facing());
    }

    public Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(HorizontalDirectionalBlock.FACING) ? s.getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
    }

    public void initDefaultSides(Direction front) {
        Arrays.fill(sides, EnergySideMode.INPUT);
        sides[front.ordinal()] = EnergySideMode.DISABLED;
        sides[front.getOpposite().ordinal()] = EnergySideMode.DISABLED;
    }

    @Override
    public Direction addonMountFace() {
        return facing().getOpposite();
    }

    @Nullable
    @Override
    public AddonType getAddon(int slot) {
        return (slot >= 0 && slot < 4) ? installedAddons[slot] : null;
    }

    @Override
    public boolean tryInstallAddon(int slot, AddonType type, Player player, ItemStack handStack) {
        if (level == null || level.isClientSide() || type == null) return false;
        int target = (slot >= 0 && slot < 4 && installedAddons[slot] == null) ? slot : -1;
        if (target < 0) {
            for (int i = 0; i < 4; i++) {
                if (installedAddons[i] == null) { target = i; break; }
            }
        }
        if (target < 0) {
            player.displayClientMessage(Component.translatable("msg.livingadventurers.addon.full")
                    .withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        installedAddons[target] = type;
        if (!player.isCreative()) handStack.shrink(1);
        recalculateAddons();
        syncToClient();
        level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.75F, 1.35F);
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                    worldPosition.getZ() + 0.5, 8, 0.35, 0.35, 0.35, 0.04);
        }
        player.displayClientMessage(Component.translatable("msg.livingadventurers.addon.installed",
                new ItemStack(type.item()).getHoverName(), addons.total()).withStyle(ChatFormatting.GREEN), true);
        return true;
    }

    @Override
    public ItemStack removeAddon(int slot) {
        if (slot < 0 || slot >= 4 || installedAddons[slot] == null) return ItemStack.EMPTY;
        AddonType removed = installedAddons[slot];
        installedAddons[slot] = null;
        recalculateAddons();
        syncToClient();
        return new ItemStack(removed.item());
    }

    public void recalculateAddons() {
        AddonStats next = AddonStats.fromSlots(installedAddons);
        addons = next;
        int newCap = (int) Math.min(Integer.MAX_VALUE / 2, Math.round(baseCapacity * addons.capacityMultiplier()));
        double recvScale = Math.max(addons.capacityMultiplier(), addons.energyMultiplier());
        int newRecv = (int) Math.min(Integer.MAX_VALUE / 2, Math.round(baseReceive * recvScale));
        int stored = Math.min(newCap, energy.getEnergyStored());
        energy = new ModEnergyStorage(newCap, newRecv, 0, this::setChanged);
        energy.setEnergy(stored);
        inputView = energy.view(true, false);
        if (level != null && !level.isClientSide()) {
            level.invalidateCapabilities(worldPosition);
        }
        setChanged();
    }

    public void dropAddons(Level level, BlockPos pos) {
        for (int i = 0; i < 4; i++) {
            if (installedAddons[i] != null) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        new ItemStack(installedAddons[i].item()));
                installedAddons[i] = null;
            }
        }
    }

    public ModEnergyStorage energy() { return energy; }
    public AddonStats addons() { return addons; }
    public boolean isWorking() { return working; }
    public int soundVolumeStep() { return Math.max(0, Math.min(4, soundVolume)); }
    public float volumeFraction() { return soundVolumeStep() * 0.25F; }
    public void cycleSoundVolume() { soundVolume = (soundVolume + 4) % 5; setChanged(); }

    @Override
    public EnergySideMode getSideMode(Direction side) {
        return sides[side.ordinal()];
    }

    @Override
    public EnergySideMode cycleSideMode(Direction side) {
        if (!showSideOverlay(side)) return EnergySideMode.DISABLED;
        sides[side.ordinal()] = sides[side.ordinal()].toggleInputOnly();
        setChanged();
        syncToClient();
        if (level != null && !level.isClientSide()) {
            EnergyCableBlock.refreshAdjacentCables(level, worldPosition);
        }
        return sides[side.ordinal()];
    }

    @Override
    public boolean showSideOverlay(Direction side) {
        Direction f = facing();
        return side != f && side != f.getOpposite();
    }

    @Nullable
    public IEnergyStorage energyForSide(@Nullable Direction side) {
        if (side == null) return inputView;
        return sides[side.ordinal()] == EnergySideMode.INPUT ? inputView : null;
    }

    public void syncToClient() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public abstract void dropInventory(Level level, BlockPos pos);

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy.getEnergyStored());
        int[] packed = new int[6];
        for (int i = 0; i < 6; i++) packed[i] = sides[i].ordinal();
        tag.putIntArray("Sides", packed);
        int[] ad = new int[4];
        for (int i = 0; i < 4; i++) ad[i] = installedAddons[i] == null ? -1 : installedAddons[i].ordinal();
        tag.putIntArray("Addons", ad);
        tag.putBoolean("Working", working);
        tag.putInt("SoundVol", soundVolume);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int[] ad = tag.getIntArray("Addons");
        if (ad.length == 4) {
            for (int i = 0; i < 4; i++) installedAddons[i] = AddonType.byOrdinal(ad[i]);
        }
        addons = AddonStats.fromSlots(installedAddons);
        int newCap = (int) Math.min(Integer.MAX_VALUE / 2, Math.round(baseCapacity * addons.capacityMultiplier()));
        double recvScale = Math.max(addons.capacityMultiplier(), addons.energyMultiplier());
        int newRecv = (int) Math.min(Integer.MAX_VALUE / 2, Math.round(baseReceive * recvScale));
        energy = new ModEnergyStorage(newCap, newRecv, 0, this::setChanged);
        energy.setEnergy(tag.getInt("Energy"));
        inputView = energy.view(true, false);

        int[] packed = tag.getIntArray("Sides");
        if (packed.length == 6) {
            for (int i = 0; i < 6; i++) sides[i] = EnergySideMode.byOrdinal(packed[i]);
        }
        working = tag.getBoolean("Working");
        soundVolume = tag.contains("SoundVol") ? Math.max(0, Math.min(4, tag.getInt("SoundVol"))) : 4;
    }

    protected void writeClientTag(CompoundTag tag, HolderLookup.Provider registries) {
        int[] packed = new int[6];
        for (int i = 0; i < 6; i++) packed[i] = sides[i].ordinal();
        tag.putIntArray("Sides", packed);
        int[] ad = new int[4];
        for (int i = 0; i < 4; i++) ad[i] = installedAddons[i] == null ? -1 : installedAddons[i].ordinal();
        tag.putIntArray("Addons", ad);
        tag.putBoolean("Working", working);
        tag.putInt("SoundVol", soundVolume);
    }

    protected void readClientTag(CompoundTag tag, HolderLookup.Provider registries) {
        int[] packed = tag.getIntArray("Sides");
        if (packed.length == 6) {
            for (int i = 0; i < 6; i++) sides[i] = EnergySideMode.byOrdinal(packed[i]);
        }
        int[] ad = tag.getIntArray("Addons");
        if (ad.length == 4) {
            for (int i = 0; i < 4; i++) installedAddons[i] = AddonType.byOrdinal(ad[i]);
        }
        addons = AddonStats.fromSlots(installedAddons);
        working = tag.getBoolean("Working");
        soundVolume = tag.contains("SoundVol") ? Math.max(0, Math.min(4, tag.getInt("SoundVol"))) : 4;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeClientTag(tag, registries);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        readClientTag(tag, registries);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider lookupProvider) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) handleUpdateTag(tag, lookupProvider);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
