package dev.livingadventurers.abyss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.neoforged.neoforge.items.IItemHandler;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class PressControllerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int DESCENT_TICKS = 22;
    public static final int SQUEEZE_IN_TICKS = 18;
    public static final int RELEASE_TICKS = 6;
    public static final int ASCENT_TICKS = 18;
    public static final int RETRACT_TICKS = RELEASE_TICKS + ASCENT_TICKS;
    public static final int MENU_DATA_COUNT = 8;

    private final SimpleContainer outputInv = new SimpleContainer(1) {
        @Override public void setChanged() { super.setChanged(); PressControllerBlockEntity.this.setChanged(); }
        @Override public boolean stillValid(Player player) { return formed && Container.stillValidBlockEntity(PressControllerBlockEntity.this, player); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return false; }
    };
    private final SimpleContainer displayInv = new SimpleContainer(6);

    private final IItemHandler outputHandler = new IItemHandler() {
        @Override public int getSlots() { return 1; }
        @Override public ItemStack getStackInSlot(int slot) { return outputInv.getItem(0); }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot != 0 || amount <= 0) return ItemStack.EMPTY;
            ItemStack cur = outputInv.getItem(0);
            if (cur.isEmpty()) return ItemStack.EMPTY;
            int take = Math.min(amount, cur.getCount());
            ItemStack out = cur.copyWithCount(take);
            if (!simulate) { cur.shrink(take); outputInv.setChanged(); }
            return out;
        }
    };

    private int uiBattery;
    private int uiRecipeCost;
    private int uiBatch = 1;
    private int uiStatus;
    private boolean uiConveyor;
    private int soundVolume = 4;

    private final ContainerData menuData = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> uiBattery;
                case 1 -> PressBatteryBlockEntity.MAX;
                case 2 -> running ? Math.min(1000, progress * 1000 / Math.max(1, total)) : 0;
                case 3 -> uiRecipeCost;
                case 4 -> uiBatch;
                case 5 -> uiStatus;
                case 6 -> uiConveyor ? 1 : 0;
                case 7 -> soundVolume;
                default -> 0;
            };
        }
        @Override public void set(int i, int v) {}
        @Override public int getCount() { return MENU_DATA_COUNT; }
    };

    private boolean running;
    private boolean crafted;
    private int progress;
    private int craftTick;
    private int total;
    private int cost;
    private int usedMask;
    private int batch = 1;
    private ItemStack result = ItemStack.EMPTY;
    private ResourceLocation centerId = ResourceLocation.withDefaultNamespace("air");
    private BlockPos centerPos = BlockPos.ZERO;
    private final List<BlockPos> fluxes = new ArrayList<>();
    private boolean checked;
    private boolean formed;
    @Nullable
    private BlockPos lastPedestal;
    @Nullable
    private PressStructure.Layout clientLayout;

    public PressControllerBlockEntity(BlockPos pos, BlockState state) {
        super(AbyssRegistry.PRESS_CONTROLLER_BE.get(), pos, state);
    }

    public IItemHandler outputHandler() { return outputHandler; }
    public float volumeFraction() { return Math.max(0, Math.min(4, soundVolume)) * 0.25F; }
    public void cycleSoundVolume() { soundVolume = (soundVolume + 4) % 5; setChanged(); }
    public boolean isFormedNow(Level level) { return PressStructure.find(level, worldPosition) != null; }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.press_controller");
    }

    @org.jetbrains.annotations.Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        if (level != null) refreshDisplaySlots(level);
        return new PressControllerMenu(id, inv, outputInv, displayInv, menuData, this);
    }

    /** Refreshes the read-only display slots & live telemetry shown in PressControllerScreen. */
    public void refreshDisplaySlots(Level level) {
        if (level.isClientSide()) return;
        PressStructure.Layout layout = PressStructure.find(level, worldPosition);
        for (int i = 0; i < 6; i++) displayInv.setItem(i, ItemStack.EMPTY);
        if (layout == null) {
            uiBattery = 0; uiRecipeCost = 0; uiBatch = 1; uiStatus = 5;
            return;
        }
        uiConveyor = layout.conveyor();
        uiBattery = (level.getBlockEntity(layout.battery()) instanceof PressBatteryBlockEntity b) ? b.energy() : 0;
        boolean depleted = false;
        List<ItemStack> items = new ArrayList<>();
        int minStack = Integer.MAX_VALUE;
        for (int i = 0; i < Math.min(4, layout.fluxes().size()); i++) {
            BlockPos fp = layout.fluxes().get(i);
            if (level.getBlockState(fp).getValue(AbyssalFluxBlock.CHARGES) < 1) depleted = true;
            if (level.getBlockEntity(fp) instanceof AbyssalFluxBlockEntity flux && !flux.stored().isEmpty()) {
                displayInv.setItem(i, flux.stored().copy());
                items.add(flux.stored().copyWithCount(1));
                minStack = Math.min(minStack, flux.stored().getCount());
            }
        }
        BlockState cs = level.getBlockState(layout.center());
        if (!cs.isAir()) {
            int centerCount = (layout.conveyor() && level.getBlockEntity(layout.pedestal()) instanceof PressPedestalBlockEntity pedBe)
                    ? pedBe.totalCenterCount(cs.getBlock()) : 1;
            displayInv.setItem(4, new ItemStack(cs.getBlock(), Math.min(64, centerCount)));
        }

        VacuumPressRecipe recipe = null;
        if (!items.isEmpty()) {
            PressInput input = new PressInput(cs.getBlock(), items);
            for (RecipeHolder<VacuumPressRecipe> holder : level.getRecipeManager().getAllRecipesFor(AbyssRegistry.VACUUM_PRESS.get())) {
                if (holder.value().matches(input, level)) {
                    recipe = holder.value();
                    break;
                }
            }
        }
        if (recipe == null) {
            uiRecipeCost = 0; uiBatch = 1; uiStatus = running ? 2 : 0;
            return;
        }
        int batchSize = 1;
        if (layout.conveyor() && minStack != Integer.MAX_VALUE) {
            if (recipe.center() == Blocks.AIR) {
                batchSize = Math.max(1, minStack);
            } else if (level.getBlockEntity(layout.pedestal()) instanceof PressPedestalBlockEntity pedBe) {
                batchSize = Math.max(1, Math.min(pedBe.totalCenterCount(recipe.center()), minStack));
            }
        }
        int eCost = recipe.energy() + (batchSize - 1) * Math.max(1, recipe.energy() / 8);
        uiBatch = batchSize;
        uiRecipeCost = eCost;
        ItemStack preview = recipe.result().copy();
        preview.setCount(Math.min(preview.getMaxStackSize(), preview.getCount() * batchSize));
        displayInv.setItem(5, preview);

        if (running) uiStatus = 2;
        else if (depleted) uiStatus = 4;
        else if (uiBattery < eCost) uiStatus = 3;
        else uiStatus = 1;
    }

    public boolean running() {
        return running;
    }

    public boolean crafted() {
        return crafted;
    }

    public int progress() {
        return progress;
    }

    public int craftTick() {
        return craftTick;
    }

    public int total() {
        return total;
    }

    public BlockPos centerPos() {
        return centerPos;
    }

    public List<BlockPos> fluxes() {
        return fluxes;
    }

    @Nullable
    public PressStructure.Layout clientLayout() {
        return clientLayout;
    }

    private static void message(Player player, String key) {
        player.displayClientMessage(Component.translatable("msg.livingadventurers.press." + key), true);
    }

    public void tryStart(Player player) {
        if (running || !(level instanceof ServerLevel server)) return;
        PressStructure.Layout layout = PressStructure.find(server, worldPosition);
        if (layout == null) {
            message(player, "incomplete");
            return;
        }
        for (BlockPos pos : layout.fluxes()) {
            if (server.getBlockState(pos).getValue(AbyssalFluxBlock.CHARGES) < 1) {
                message(player, "depleted");
                return;
            }
        }
        BlockState centerState = server.getBlockState(layout.center());
        List<ItemStack> items = new ArrayList<>();
        int mask = 0;
        int minStack = Integer.MAX_VALUE;
        for (int i = 0; i < layout.fluxes().size(); i++) {
            if (server.getBlockEntity(layout.fluxes().get(i)) instanceof AbyssalFluxBlockEntity flux && !flux.stored().isEmpty()) {
                items.add(flux.stored().copyWithCount(1));
                mask |= 1 << i;
                minStack = Math.min(minStack, flux.stored().getCount());
            }
        }
        VacuumPressRecipe recipe = null;
        if (!items.isEmpty()) {
            PressInput input = new PressInput(centerState.getBlock(), items);
            for (RecipeHolder<VacuumPressRecipe> holder : server.getRecipeManager().getAllRecipesFor(AbyssRegistry.VACUUM_PRESS.get())) {
                if (holder.value().matches(input, server)) {
                    recipe = holder.value();
                    break;
                }
            }
        }
        if (recipe == null) {
            message(player, "no_recipe");
            return;
        }
        // Flux Conveyor enables full stack batching for BOTH powder recipes AND center-block recipes (via Pedestal Buffer)!
        int batchSize = 1;
        if (layout.conveyor() && minStack != Integer.MAX_VALUE) {
            if (recipe.center() == Blocks.AIR) {
                batchSize = Math.max(1, minStack);
            } else if (server.getBlockEntity(layout.pedestal()) instanceof PressPedestalBlockEntity pedBe) {
                int availCenter = pedBe.totalCenterCount(recipe.center());
                batchSize = Math.max(1, Math.min(availCenter, minStack));
            }
        }
        int energyCost = recipe.energy() + (batchSize - 1) * Math.max(1, recipe.energy() / 8);

        if (!(server.getBlockEntity(layout.battery()) instanceof PressBatteryBlockEntity battery) || battery.energy() < energyCost) {
            message(player, "no_energy");
            return;
        }
        running = true;
        crafted = false;
        progress = 0;
        batch = batchSize;
        craftTick = Math.max(DESCENT_TICKS + SQUEEZE_IN_TICKS + 10, recipe.ticks() + Math.min(80, (batchSize - 1) * 2));
        total = craftTick + RETRACT_TICKS;
        cost = energyCost;
        usedMask = mask;
        result = recipe.result().copy();
        centerId = BuiltInRegistries.BLOCK.getKey(centerState.getBlock());
        centerPos = layout.center();
        fluxes.clear();
        fluxes.addAll(layout.fluxes());
        setFluxState(server, true, true);
        setActive(server, true);
        server.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 0.5F);
        server.playSound(null, centerPos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1.0F, 0.7F);
        sync();
    }

    private void setFluxState(ServerLevel server, boolean locked, boolean animating) {
        for (BlockPos pos : fluxes) {
            if (server.getBlockEntity(pos) instanceof AbyssalFluxBlockEntity flux) flux.setLocked(locked);
            BlockState state = server.getBlockState(pos);
            if (state.is(AbyssRegistry.ABYSSAL_FLUX.get()) && state.getValue(AbyssalFluxBlock.ANIMATING) != animating) {
                server.setBlock(pos, state.setValue(AbyssalFluxBlock.ANIMATING, animating), 3);
            }
        }
    }

    private void setActive(ServerLevel server, boolean active) {
        BlockState state = server.getBlockState(worldPosition);
        if (state.is(AbyssRegistry.PRESS_CONTROLLER.get())) server.setBlock(worldPosition, state.setValue(PressControllerBlock.ACTIVE, active), 3);
    }

    private void cancel(ServerLevel server) {
        running = false;
        crafted = false;
        batch = 1;
        setFluxState(server, false, false);
        setActive(server, false);
        server.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 0.8F);
        sync();
    }

    public void recheckStructure(Level level) {
        if (level.isClientSide()) return;
        checked = true;
        PressStructure.Layout layout = PressStructure.find(level, worldPosition);
        if (layout != null) {
            if (lastPedestal != null && !lastPedestal.equals(layout.pedestal())) {
                setPartsFormed(level, lastPedestal, false);
            }
            lastPedestal = layout.pedestal();
            formed = true;
            setPartsFormed(level, lastPedestal, true);
        } else {
            if (lastPedestal != null) {
                setPartsFormed(level, lastPedestal, false);
                lastPedestal = null;
            }
            BlockState self = level.getBlockState(worldPosition);
            if (self.getBlock() instanceof PressControllerBlock && self.getValue(PressControllerBlock.FORMED)) {
                level.setBlock(worldPosition, self.setValue(PressControllerBlock.FORMED, false), 2 | 16);
            }
            formed = false;
        }
    }

    public void setPartsFormed(Level level, BlockPos pedestal, boolean value) {
        if (level.isClientSide()) return;
        for (int y = 0; y <= 4; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = pedestal.offset(dx, y, dz);
                    BlockState s = level.getBlockState(p);
                    if (s.hasProperty(PressPartBlock.FORMED) && s.getValue(PressPartBlock.FORMED) != value) {
                        level.setBlock(p, s.setValue(PressPartBlock.FORMED, value), 2 | 16);
                    }
                }
            }
        }
    }

    void onBroken(ServerLevel server) {
        Containers.dropContents(server, worldPosition, outputInv);
        if (lastPedestal != null) {
            setPartsFormed(server, lastPedestal, false);
            lastPedestal = null;
        }
        formed = false;
        if (!running) return;
        running = false;
        crafted = false;
        setFluxState(server, false, false);
        server.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 0.8F);
    }

    private boolean intact(ServerLevel server) {
        PressStructure.Layout layout = PressStructure.find(server, worldPosition);
        if (layout == null || !layout.center().equals(centerPos)) return false;
        if (crafted) return true;
        if (!BuiltInRegistries.BLOCK.getKey(server.getBlockState(centerPos).getBlock()).equals(centerId)) return false;
        for (int i = 0; i < layout.fluxes().size(); i++) {
            if ((usedMask & (1 << i)) != 0
                    && !(server.getBlockEntity(layout.fluxes().get(i)) instanceof AbyssalFluxBlockEntity flux && flux.stored().getCount() >= batch)) {
                return false;
            }
        }
        return true;
    }

    private int tint() {
        String path = centerId.getPath();
        if (path.contains("flame")) return 0xFF6A1A;
        if (path.contains("storm")) return 0xE8F46A;
        if (path.contains("frost")) return 0x9FE8FF;
        if (path.contains("arcane")) return 0xC060FF;
        if (path.contains("soul")) return 0x39E0D0;
        return 0x2BFF6B;
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, PressControllerBlockEntity be) {
        if (be.clientLayout == null || level.getGameTime() % 10 == 0) {
            be.clientLayout = PressStructure.find(level, pos);
        }
        if (be.running && be.progress < be.total) {
            be.progress++;
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PressControllerBlockEntity be) {
        if (!(level instanceof ServerLevel server)) return;
        if (!be.checked || level.getGameTime() % 20 == 0) {
            be.recheckStructure(level);
        }
        if (level.getGameTime() % 5 == 0) {
            be.refreshDisplaySlots(level);
        }
        if (!be.running) return;
        be.progress++;
        if (be.progress % 5 == 0 && !be.intact(server)) {
            if (be.crafted) be.finishCycle(server);
            else be.cancel(server);
            return;
        }
        if (!be.crafted) {
            if (be.progress >= DESCENT_TICKS) be.effects(server);
            if (be.progress >= be.craftTick) be.completeCraft(server);
        } else {
            if (be.progress == be.craftTick + RELEASE_TICKS) {
                server.playSound(null, be.centerPos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.0F, 0.75F);
            }
            if (be.progress >= be.total) be.finishCycle(server);
        }
    }

    private void effects(ServerLevel server) {
        Vec3 center = Vec3.atCenterOf(centerPos);
        DustParticleOptions green = new DustParticleOptions(Vec3.fromRGB24(0x2BFF6B).toVector3f(), 1.0F);
        DustParticleOptions black = new DustParticleOptions(Vec3.fromRGB24(0x101010).toVector3f(), 1.2F);
        DustParticleOptions element = new DustParticleOptions(Vec3.fromRGB24(tint()).toVector3f(), 1.0F);
        for (BlockPos flux : fluxes) {
            Vec3 from = Vec3.atCenterOf(flux.below(2));
            for (DustParticleOptions particle : new DustParticleOptions[]{green, black, element}) {
                Vec3 p = from.lerp(center, server.random.nextDouble());
                server.sendParticles(particle, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
            }
        }
        if (progress % 10 == 0) {
            float ratio = Math.min(1.0F, (progress - DESCENT_TICKS) / (float) Math.max(1, craftTick - DESCENT_TICKS));
            server.playSound(null, centerPos, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 1.5F, 0.6F + 0.8F * ratio);
        }
        for (LivingEntity entity : server.getEntitiesOfClass(LivingEntity.class, new AABB(centerPos).inflate(1.0, 0.5, 1.0), LivingEntity::isAlive)) {
            Vec3 pull = center.subtract(entity.position()).normalize().scale(0.12);
            entity.setDeltaMovement(entity.getDeltaMovement().add(pull));
            entity.hurtMarked = true;
            if (progress % 10 == 0) entity.hurt(server.damageSources().generic(), 2.0F);
        }
    }

    private void completeCraft(ServerLevel server) {
        PressStructure.Layout layout = PressStructure.find(server, worldPosition);
        if (layout == null || !(server.getBlockEntity(layout.battery()) instanceof PressBatteryBlockEntity battery) || !battery.extract(cost)) {
            cancel(server);
            return;
        }
        if (!server.getBlockState(centerPos).isAir()) {
            Block placedBlock = server.getBlockState(centerPos).getBlock();
            boolean keepVisual = server.getBlockEntity(layout.pedestal()) instanceof PressPedestalBlockEntity pedBe
                    && pedBe.consumeCenterBatch(placedBlock, batch);
            if (!keepVisual) {
                server.setBlock(centerPos, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        int chargeSpend = Math.max(1, (batch + 15) / 16);
        for (int i = 0; i < fluxes.size(); i++) {
            BlockPos pos = fluxes.get(i);
            boolean used = (usedMask & (1 << i)) != 0;
            if (used && server.getBlockEntity(pos) instanceof AbyssalFluxBlockEntity flux) {
                flux.shrink(batch);
            }
            if (used) {
                BlockState state = server.getBlockState(pos);
                if (state.is(AbyssRegistry.ABYSSAL_FLUX.get())) {
                    server.setBlock(pos, state.setValue(AbyssalFluxBlock.CHARGES, Math.max(0, state.getValue(AbyssalFluxBlock.CHARGES) - chargeSpend)), 3);
                }
            }
        }
        Vec3 center = Vec3.atCenterOf(centerPos);
        int totalOut = result.getCount() * Math.max(1, batch);
        int maxStack = Math.max(1, result.getMaxStackSize());
        // Insert finished output cleanly into the Press Controller Output Slot first; only overflow drops gently at center!
        ItemStack curOut = outputInv.getItem(0);
        if (curOut.isEmpty()) {
            int putCount = Math.min(totalOut, maxStack);
            outputInv.setItem(0, result.copyWithCount(putCount));
            outputInv.setChanged();
            totalOut -= putCount;
        } else if (ItemStack.isSameItemSameComponents(curOut, result)) {
            int room = Math.max(0, curOut.getMaxStackSize() - curOut.getCount());
            int putCount = Math.min(totalOut, room);
            if (putCount > 0) {
                curOut.grow(putCount);
                outputInv.setChanged();
                totalOut -= putCount;
            }
        }
        while (totalOut > 0) {
            int dropCount = Math.min(totalOut, maxStack);
            ItemStack part = result.copyWithCount(dropCount);
            ItemEntity drop = new ItemEntity(server, center.x, center.y - 0.15, center.z, part, 0.0, 0.12, 0.0);
            drop.setDefaultPickUpDelay();
            server.addFreshEntity(drop);
            totalOut -= dropCount;
        }
        server.playSound(null, centerPos, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.BLOCKS, 0.5F, 0.6F);
        server.sendParticles(ParticleTypes.POOF, center.x, center.y, center.z, 30, 0.4, 0.4, 0.4, 0.05);
        server.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 24, 0.4, 0.4, 0.4, 0.1);
        server.sendParticles(new DustParticleOptions(Vec3.fromRGB24(tint()).toVector3f(), 1.5F), center.x, center.y, center.z, 30, 0.5, 0.5, 0.5, 0.0);
        crafted = true;
        result = ItemStack.EMPTY;
        batch = 1;
        sync();
    }

    private void finishCycle(ServerLevel server) {
        running = false;
        crafted = false;
        progress = 0;
        batch = 1;
        setFluxState(server, false, false);
        setActive(server, false);
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        NonNullList<ItemStack> outList = NonNullList.withSize(1, ItemStack.EMPTY);
        outList.set(0, outputInv.getItem(0));
        ContainerHelper.saveAllItems(tag, outList, registries);
        tag.putInt("SoundVol", soundVolume);
        if (lastPedestal != null) tag.putLong("LastPedestal", lastPedestal.asLong());
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Running", running);
        if (!running) return;
        tag.putBoolean("Crafted", crafted);
        tag.putInt("Progress", progress);
        tag.putInt("CraftTick", craftTick);
        tag.putInt("Total", total);
        tag.putInt("Cost", cost);
        tag.putInt("Used", usedMask);
        tag.putInt("Batch", batch);
        tag.putString("Center", centerId.toString());
        tag.putLong("CenterPos", centerPos.asLong());
        tag.putLongArray("Fluxes", fluxes.stream().mapToLong(BlockPos::asLong).toArray());
        if (!result.isEmpty()) tag.put("Result", result.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NonNullList<ItemStack> outList = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, outList, registries);
        outputInv.setItem(0, outList.get(0));
        soundVolume = tag.contains("SoundVol") ? Math.max(0, Math.min(4, tag.getInt("SoundVol"))) : 4;
        lastPedestal = tag.contains("LastPedestal") ? BlockPos.of(tag.getLong("LastPedestal")) : null;
        formed = tag.getBoolean("Formed");
        running = tag.getBoolean("Running");
        if (!running) {
            crafted = false;
            progress = 0;
            batch = 1;
            return;
        }
        crafted = tag.getBoolean("Crafted");
        progress = tag.getInt("Progress");
        total = Math.max(1, tag.getInt("Total"));
        craftTick = tag.contains("CraftTick") ? tag.getInt("CraftTick") : Math.max(1, total - RETRACT_TICKS);
        cost = tag.getInt("Cost");
        usedMask = tag.getInt("Used");
        batch = Math.max(1, tag.getInt("Batch"));
        centerId = tag.contains("Center") ? ResourceLocation.parse(tag.getString("Center")) : ResourceLocation.withDefaultNamespace("air");
        centerPos = BlockPos.of(tag.getLong("CenterPos"));
        fluxes.clear();
        for (long l : tag.getLongArray("Fluxes")) fluxes.add(BlockPos.of(l));
        result = tag.contains("Result") ? ItemStack.parse(registries, tag.get("Result")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
