package dev.livingadventurers.industry.machine;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.IndustrySounds;
import dev.livingadventurers.industry.energy.ModEnergyStorage;
import dev.livingadventurers.industry.gear.GearEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

import javax.annotation.Nullable;
import java.util.List;

/** 2x2x1 Induction Charging Platform BlockEntity. Master (min-X, min-Z corner) handles wireless player charging & rendering. */
public class InductionPadBlockEntity extends BlockEntity {
    public static final int CAPACITY = 500_000;
    public static final int MAX_RECEIVE = 100_000;
    public static final int CHARGE_RATE = 50_000;

    private final ModEnergyStorage energy = new ModEnergyStorage(CAPACITY, MAX_RECEIVE, 0, this::setChanged);
    private final IEnergyStorage inputView = energy.view(true, false);
    private boolean chargingActive;

    public InductionPadBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.INDUCTION_PAD_BE.get(), pos, state);
    }

    public ModEnergyStorage energy() { return energy; }
    public boolean chargingActive() { return chargingActive; }

    public IEnergyStorage energyForSide(@Nullable Direction side) {
        return inputView;
    }

    public static void recheckAround(Level level, BlockPos changed) {
        // First clear formed/master on any pads in 3x3 around changed that lost their 2x2 partner
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos p = changed.offset(dx, 0, dz);
                BlockState s = level.getBlockState(p);
                if (s.is(IndustryRegistry.INDUCTION_PAD.get())) {
                    BlockPos master = find2x2Master(level, p);
                    boolean formed = master != null;
                    boolean isMaster = formed && master.equals(p);
                    if (s.getValue(InductionPadBlock.FORMED) != formed || s.getValue(InductionPadBlock.MASTER) != isMaster) {
                        level.setBlock(p, s.setValue(InductionPadBlock.FORMED, formed).setValue(InductionPadBlock.MASTER, isMaster), 3);
                    }
                }
            }
        }
    }

    @Nullable
    private static BlockPos find2x2Master(Level level, BlockPos pos) {
        for (int ox = -1; ox <= 0; ox++) {
            for (int oz = -1; oz <= 0; oz++) {
                BlockPos m = pos.offset(ox, 0, oz);
                if (isPad(level, m) && isPad(level, m.offset(1, 0, 0))
                        && isPad(level, m.offset(0, 0, 1)) && isPad(level, m.offset(1, 0, 1))) {
                    return m;
                }
            }
        }
        return null;
    }

    private static boolean isPad(Level level, BlockPos p) {
        return level.getBlockState(p).is(IndustryRegistry.INDUCTION_PAD.get());
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, InductionPadBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (level.getGameTime() % 40 == 0) {
            recheckAround(level, pos);
            state = level.getBlockState(pos);
        }
        if (!state.getValue(InductionPadBlock.FORMED) || !state.getValue(InductionPadBlock.MASTER)) {
            // Slave pad funnels its RF into the master pad
            if (state.getValue(InductionPadBlock.FORMED) && be.energy.getEnergyStored() > 0) {
                BlockPos masterPos = find2x2Master(level, pos);
                if (masterPos != null && !masterPos.equals(pos)
                        && level.getBlockEntity(masterPos) instanceof InductionPadBlockEntity master) {
                    int move = Math.min(be.energy.getEnergyStored(), CAPACITY - master.energy.getEnergyStored());
                    if (move > 0) {
                        be.energy.consumeEnergyInternal(move);
                        master.energy.addEnergyInternal(move);
                    }
                }
            }
            return;
        }

        // Master pad: scan players standing on the 2x2 platform
        AABB padBox = new AABB(pos.getX(), pos.getY() + 0.4, pos.getZ(), pos.getX() + 2.0, pos.getY() + 2.2, pos.getZ() + 2.0);
        List<ServerPlayer> players = sl.getEntitiesOfClass(ServerPlayer.class, padBox, p -> p.isAlive() && !p.isSpectator());
        boolean didCharge = false;

        if (!players.isEmpty() && be.energy.getEnergyStored() > 0) {
            int budget = Math.min(CHARGE_RATE, be.energy.getEnergyStored());
            for (ServerPlayer player : players) {
                if (budget <= 0) break;
                int used = chargePlayerGear(player, budget);
                if (used > 0) {
                    be.energy.consumeEnergyInternal(used);
                    budget -= used;
                    didCharge = true;
                }
            }
        }

        if (didCharge) {
            if (level.getGameTime() % 3 == 0) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 1.0, pos.getY() + 0.65, pos.getZ() + 1.0,
                        8, 0.72, 0.25, 0.72, 0.04);
            }
            if (level.getGameTime() % 14 == 0) {
                IndustrySounds.playChargingPad(sl, pos);
            }
        }

        if (be.chargingActive != didCharge) {
            be.chargingActive = didCharge;
            be.setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
        }
    }

    private static int chargePlayerGear(ServerPlayer player, int maxRf) {
        int totalUsed = 0;
        // 1. Armor slots
        for (ItemStack s : player.getInventory().armor) {
            totalUsed += chargeStack(s, maxRf - totalUsed);
            if (totalUsed >= maxRf) return totalUsed;
        }
        // 2. Curios back slot (e.g. Hunter Jetpack worn on back!)
        ItemStack curiosPack = GearEvents.findCuriosJetpack(player);
        if (!curiosPack.isEmpty()) {
            totalUsed += chargeStack(curiosPack, maxRf - totalUsed);
            if (totalUsed >= maxRf) return totalUsed;
        }
        // 3. Offhand + Main inventory
        for (ItemStack s : player.getInventory().offhand) {
            totalUsed += chargeStack(s, maxRf - totalUsed);
            if (totalUsed >= maxRf) return totalUsed;
        }
        for (ItemStack s : player.getInventory().items) {
            totalUsed += chargeStack(s, maxRf - totalUsed);
            if (totalUsed >= maxRf) return totalUsed;
        }
        return totalUsed;
    }

    private static int chargeStack(ItemStack stack, int offer) {
        if (stack.isEmpty() || offer <= 0) return 0;
        IEnergyStorage cap = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        if (cap == null || !cap.canReceive()) return 0;
        return cap.receiveEnergy(offer, false);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.setEnergy(tag.getInt("Energy"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Charging", chargingActive);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        chargingActive = tag.getBoolean("Charging");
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
