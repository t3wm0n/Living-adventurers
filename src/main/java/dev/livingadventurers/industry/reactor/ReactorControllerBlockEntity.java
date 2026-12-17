package dev.livingadventurers.industry.reactor;

import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyUtil;
import dev.livingadventurers.industry.energy.ModEnergyStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 7x7x7 Singularity Reactor Controller:
 * - 10,000,000 RF internal buffer (exported via 1..4 ReactorPowerPorts at up to 50,000 RF/t each)
 * - Safety Limiter (enabled by default): caps output to 70% (and heat to 80%) and auto-SCRAMs safely at 95% instability
 * - Overdrive (Limiter OFF): unlocks full 100% output, disables auto-SCRAM, and triggers Singularity Collapse at 100% instability
 */
public class ReactorControllerBlockEntity extends net.minecraft.world.level.block.entity.BlockEntity implements MenuProvider {
    public static final int CAPACITY = 10_000_000;
    public static final int MAX_EXTRACT = 200_000;
    public static final double SAFETY_OUTPUT_CAP = 0.70;
    public static final double SAFETY_HEAT_SCALE = 0.80;
    public static final int DATA_COUNT = 17;

    private final ModEnergyStorage energy = new ModEnergyStorage(CAPACITY, 0, MAX_EXTRACT, this::setChanged);
    private final IEnergyStorage extractView = energy.view(false, true);

    private final SimpleContainer reserveInv = new SimpleContainer(1) {
        @Override public void setChanged() { super.setChanged(); ReactorControllerBlockEntity.this.setChanged(); }
        @Override public boolean stillValid(Player player) { return formed && Container.stillValidBlockEntity(ReactorControllerBlockEntity.this, player); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return stack.is(ModRegistry.SINGULARITY_CORE.get()); }
    };
    private final IItemHandler itemHandler = new InvWrapper(reserveInv);

    @Nullable
    private ReactorStructure.Layout layout;
    private boolean formed;
    private boolean running;
    private boolean safetyFuse = true;
    private float temperature = 20.0F;
    private float instability = 0.0F;
    private int currentRfTick;
    private int currentHeatTick;
    private int currentCooling;
    private int activeCores;
    private int totalStabilizers;
    private int balancedCores;
    private int unbalancedCores;
    private int graphiteReductionPct;
    private int soundVolume = 4;

    // Client-synced active chamber snapshot for SingularityReactorRenderer
    private final List<BlockPos> clientActiveStabilizers = new ArrayList<>();
    private final List<BlockPos> clientFluxes = new ArrayList<>();
    private BlockPos clientCenter = BlockPos.ZERO;
    private int lastSyncHash;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> EnergyUtil.lo16(energy.getEnergyStored());
                case 1 -> EnergyUtil.hi16(energy.getEnergyStored());
                case 2 -> EnergyUtil.lo16(energy.getMaxEnergyStored());
                case 3 -> EnergyUtil.hi16(energy.getMaxEnergyStored());
                case 4 -> EnergyUtil.lo16(currentRfTick);
                case 5 -> EnergyUtil.hi16(currentRfTick);
                case 6 -> Math.round(temperature);
                case 7 -> Math.round(instability * 10.0F); // permille 0..1000 (0.0% .. 100.0%)
                case 8 -> currentHeatTick;
                case 9 -> currentCooling;
                case 10 -> activeCores;
                case 11 -> totalStabilizers;
                case 12 -> balancedCores;
                case 13 -> graphiteReductionPct;
                case 14 -> (running ? 1 : 0) | (safetyFuse ? 2 : 0) | (formed ? 4 : 0) | (unbalancedCores > 0 ? 8 : 0);
                case 15 -> unbalancedCores;
                case 16 -> soundVolume;
                default -> 0;
            };
        }

        @Override public void set(int i, int value) {}
        @Override public int getCount() { return DATA_COUNT; }
    };

    public ReactorControllerBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.REACTOR_CONTROLLER_BE.get(), pos, state);
    }

    public ModEnergyStorage energy() { return energy; }
    public IEnergyStorage extractView() { return extractView; }
    public Container reserveContainer() { return reserveInv; }
    public IItemHandler itemHandler() { return itemHandler; }
    public boolean formed() { return formed; }
    public boolean running() { return running; }
    public boolean safetyFuse() { return safetyFuse; }
    public float instabilityFraction() { return Math.max(0.0F, Math.min(1.0F, instability / 100.0F)); }
    public List<BlockPos> clientActiveStabilizers() { return clientActiveStabilizers; }
    public List<BlockPos> clientFluxes() { return clientFluxes; }
    public BlockPos clientCenter() { return clientCenter; }

    public Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(ReactorControllerBlock.FACING) ? s.getValue(ReactorControllerBlock.FACING) : Direction.NORTH;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.reactor_controller");
    }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new ReactorControllerMenu(id, inv, reserveInv, data, this);
    }

    public void toggleRunning() {
        if (!formed) {
            running = false;
            return;
        }
        running = !running;
        setChanged();
        syncToClient();
    }

    public float volumeFraction() { return Math.max(0, Math.min(4, soundVolume)) * 0.25F; }
    public void cycleSoundVolume() { soundVolume = (soundVolume + 4) % 5; setChanged(); }

    public void toggleSafetyFuse() {
        safetyFuse = !safetyFuse;
        setChanged();
        syncToClient();
    }

    public void unbindPorts(Level level) {
        if (layout != null) {
            for (BlockPos pp : layout.powerPorts()) {
                if (level.isLoaded(pp) && level.getBlockEntity(pp) instanceof ReactorPowerPortBlockEntity port) {
                    port.bindController(null);
                }
            }
        }
    }

    public void rescan(Level level) {
        if (level.isClientSide()) return;
        ReactorStructure.Layout prev = layout;
        ReactorStructure.Layout next = ReactorStructure.find(level, worldPosition, facing());

        if (prev != null && (next == null || !prev.minCorner().equals(next.minCorner()))) {
            unbindPorts(level);
        }
        layout = next;
        formed = next != null;

        if (next != null) {
            for (BlockPos pp : next.powerPorts()) {
                if (level.getBlockEntity(pp) instanceof ReactorPowerPortBlockEntity port) {
                    port.bindController(worldPosition);
                }
            }
            // Auto-load reserve Singularity Cores into any empty stabilizer inside the chamber
            autoFeedCores(level, next);
            // Refresh metrics if cores were just fed
            next = ReactorStructure.find(level, worldPosition, facing());
            layout = next;
            formed = next != null;
        }

        if (next != null) {
            currentCooling = next.coolingPower();
            activeCores = next.activeCores();
            totalStabilizers = next.stabilizers().size();
            balancedCores = next.balancedCores();
            unbalancedCores = next.unbalancedCores();
            graphiteReductionPct = next.avgWearReductionPct();
        } else {
            running = false;
            currentRfTick = 0;
            currentHeatTick = 0;
            currentCooling = 0;
            activeCores = 0;
            totalStabilizers = 0;
            balancedCores = 0;
            unbalancedCores = 0;
            graphiteReductionPct = 0;
        }
        syncRenderSnapshotIfChanged();
    }

    private void autoFeedCores(Level level, ReactorStructure.Layout l) {
        ItemStack reserve = reserveInv.getItem(0);
        if (reserve.isEmpty() || !reserve.is(ModRegistry.SINGULARITY_CORE.get())) return;
        for (BlockPos sp : l.stabilizers()) {
            if (reserve.isEmpty()) break;
            if (level.getBlockEntity(sp) instanceof SingularityStabilizerBlockEntity sbe && !sbe.hasCore()) {
                sbe.insertCore();
                reserve.shrink(1);
                reserveInv.setChanged();
            }
        }
    }

    private void syncRenderSnapshotIfChanged() {
        int h = (formed ? 1 : 0) | (running ? 2 : 0) | (safetyFuse ? 4 : 0) | (Math.round(instability) << 4);
        if (layout != null) {
            h = h * 31 + layout.activeCores();
            h = h * 31 + layout.fluxes().size();
            h = h * 31 + layout.center().hashCode();
        }
        if (h != lastSyncHash) {
            lastSyncHash = h;
            syncToClient();
        }
    }

    public void syncToClient() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ReactorControllerBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (be.layout == null || level.getGameTime() % 20 == 0) {
            be.rescan(level);
        }

        boolean lit = false;
        if (be.formed && be.layout != null && be.running && be.layout.activeCores() > 0) {
            lit = true;
            double outFactor = be.safetyFuse ? SAFETY_OUTPUT_CAP : 1.0;
            double heatFactor = be.safetyFuse ? SAFETY_HEAT_SCALE : 1.0;

            int rfGen = (int) Math.round(be.layout.fullOutputRf() * outFactor);
            int heatGen = (int) Math.round(be.layout.totalHeat() * heatFactor);
            be.currentRfTick = rfGen;
            be.currentHeatTick = heatGen;
            be.energy.addEnergyInternal(rfGen);

            // Wear each active Singularity Core (slowed by adjacent Graphite Blocks)
            boolean anyDepleted = false;
            for (ReactorStructure.StabilizerMetric m : be.layout.metrics()) {
                if (!m.hasCore()) continue;
                if (level.getBlockEntity(m.pos()) instanceof SingularityStabilizerBlockEntity sbe) {
                    if (sbe.consumeWear(m.wearMultiplier() * outFactor)) {
                        anyDepleted = true;
                    }
                }
            }
            if (anyDepleted) {
                be.rescan(level);
            }

            // Thermal & instability physics
            int netHeat = heatGen - be.currentCooling;
            if (netHeat > 0) {
                be.temperature = Math.min(1000.0F, be.temperature + Math.max(0.25F, netHeat * 0.015F));
            } else {
                float targetTemp = 260.0F + Math.min(180.0F, heatGen * 0.15F);
                if (be.temperature > targetTemp) {
                    be.temperature = Math.max(targetTemp, be.temperature - Math.max(0.5F, (-netHeat) * 0.02F));
                } else {
                    be.temperature = Math.min(targetTemp, be.temperature + 1.5F);
                }
            }

            float instDelta = 0.0F;
            if (be.temperature > 600.0F) {
                instDelta += (be.temperature - 600.0F) * 0.0012F;
            }
            if (be.unbalancedCores > 0) {
                instDelta += 0.12F * be.unbalancedCores;
            }
            if (instDelta > 0.0F) {
                be.instability = Math.min(100.0F, be.instability + instDelta);
            } else if (be.instability > 0.0F) {
                be.instability = Math.max(0.0F, be.instability - 0.15F);
            }

            // Ambient particles & warning effects inside chamber
            if (level.getGameTime() % 6 == 0) {
                BlockPos c = be.layout.center();
                var part = be.instability > 50.0F ? ParticleTypes.CRIMSON_SPORE : ParticleTypes.REVERSE_PORTAL;
                sl.sendParticles(part, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5,
                        be.instability > 50.0F ? 8 : 4, 1.4, 1.4, 1.4, 0.04);
            }
            if (level.getGameTime() % 28 == 0) {
                dev.livingadventurers.industry.IndustrySounds.playReactorHum(sl, be.layout.center(), be.instabilityFraction(), be.volumeFraction());
            }
            if (be.instability > 65.0F && level.getGameTime() % 30 == 0) {
                sl.playSound(null, be.layout.center(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 1.2F, 0.75F);
            }

            // Emergency Safety Fuse SCRAM at 95% instability
            if (be.safetyFuse && be.instability >= 95.0F) {
                be.running = false;
                be.currentRfTick = 0;
                be.currentHeatTick = 0;
                sl.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.4F, 0.6F);
                AABB area = new AABB(be.layout.center()).inflate(24.0);
                for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, area)) {
                    p.displayClientMessage(Component.translatable("msg.livingadventurers.reactor.scram")
                            .withStyle(ChatFormatting.YELLOW), true);
                }
            } else if (!be.safetyFuse && be.instability >= 100.0F) {
                be.triggerCollapse(sl);
                lit = false;
            }
            be.setChanged();
        } else {
            be.currentRfTick = 0;
            be.currentHeatTick = 0;
            if (be.temperature > 20.0F) {
                be.temperature = Math.max(20.0F, be.temperature - 2.5F);
                be.setChanged();
            }
            if (be.instability > 0.0F) {
                be.instability = Math.max(0.0F, be.instability - 0.35F);
                be.setChanged();
            }
        }

        if (state.hasProperty(ReactorControllerBlock.LIT) && state.getValue(ReactorControllerBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(ReactorControllerBlock.LIT, lit), 3);
        }
        if (level.getGameTime() % 10 == 0) {
            be.syncRenderSnapshotIfChanged();
        }
    }

    /** Controlled dramatic Singularity Collapse: wipes active cores inside the chamber + local void shockwave. */
    private void triggerCollapse(ServerLevel sl) {
        running = false;
        instability = 0.0F;
        temperature = 250.0F;
        currentRfTick = 0;
        currentHeatTick = 0;
        energy.setEnergy(0);

        BlockPos center = layout != null ? layout.center() : worldPosition;
        if (layout != null) {
            for (BlockPos sp : layout.stabilizers()) {
                if (sl.getBlockEntity(sp) instanceof SingularityStabilizerBlockEntity sbe) {
                    sbe.removeCore();
                }
                sl.setBlock(sp, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        sl.playSound(null, center, SoundEvents.WITHER_DEATH, SoundSource.BLOCKS, 2.0F, 0.55F);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5,
                3, 1.2, 1.2, 1.2, 0.0);
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5,
                80, 2.0, 2.0, 2.0, 0.35);

        AABB blastZone = new AABB(center).inflate(10.0);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, blastZone, LivingEntity::isAlive)) {
            e.hurt(sl.damageSources().magic(), 14.0F);
        }
        for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, new AABB(center).inflate(32.0))) {
            p.sendSystemMessage(Component.translatable("msg.livingadventurers.reactor.collapse")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
        rescan(sl);
        syncToClient();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putBoolean("Running", running);
        tag.putBoolean("SafetyFuse", safetyFuse);
        tag.putFloat("Temp", temperature);
        tag.putFloat("Instability", instability);
        tag.putInt("SoundVol", soundVolume);
        NonNullList<ItemStack> list = NonNullList.withSize(1, ItemStack.EMPTY);
        list.set(0, reserveInv.getItem(0));
        ContainerHelper.saveAllItems(tag, list, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.setEnergy(tag.getInt("Energy"));
        running = tag.getBoolean("Running");
        safetyFuse = !tag.contains("SafetyFuse") || tag.getBoolean("SafetyFuse");
        temperature = tag.contains("Temp") ? tag.getFloat("Temp") : 20.0F;
        instability = tag.getFloat("Instability");
        soundVolume = tag.contains("SoundVol") ? Math.max(0, Math.min(4, tag.getInt("SoundVol"))) : 4;
        NonNullList<ItemStack> list = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, list, registries);
        reserveInv.setItem(0, list.get(0));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Running", running);
        tag.putBoolean("SafetyFuse", safetyFuse);
        tag.putFloat("Instability", instability);
        tag.putInt("SoundVol", soundVolume);
        if (layout != null) {
            tag.putLong("Center", layout.center().asLong());
            long[] stabs = layout.metrics().stream().filter(ReactorStructure.StabilizerMetric::hasCore)
                    .mapToLong(m -> m.pos().asLong()).toArray();
            tag.putLongArray("Stabs", stabs);
            long[] flx = layout.fluxes().stream().mapToLong(BlockPos::asLong).toArray();
            tag.putLongArray("Fluxes", flx);
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        formed = tag.getBoolean("Formed");
        running = tag.getBoolean("Running");
        safetyFuse = !tag.contains("SafetyFuse") || tag.getBoolean("SafetyFuse");
        instability = tag.getFloat("Instability");
        soundVolume = tag.contains("SoundVol") ? Math.max(0, Math.min(4, tag.getInt("SoundVol"))) : 4;
        clientCenter = tag.contains("Center") ? BlockPos.of(tag.getLong("Center")) : worldPosition;
        clientActiveStabilizers.clear();
        for (long l : tag.getLongArray("Stabs")) clientActiveStabilizers.add(BlockPos.of(l));
        clientFluxes.clear();
        for (long l : tag.getLongArray("Fluxes")) clientFluxes.add(BlockPos.of(l));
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
