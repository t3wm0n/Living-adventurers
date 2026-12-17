package dev.livingadventurers.industry.machine;

import dev.livingadventurers.industry.IndustryRegistry;
import dev.livingadventurers.industry.energy.EnergyUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Optional;

/**
 * 4x4x4 Multiblock Atomic Assembler 3D-Printer & Replicator:
 * - 1 Controller (either front-middle y=0 slot) + 39 Heavy Machine Frames + 16 Tungsten Glass (four 2x2 windows)
 * - 3 Internal Polymer tanks (Carbon Polymer, Ferro-Gel, Aether Resin; 4000 ml each)
 * - Single unified GUI automatically switching between Blue Assembly mode and Red Replication mode by blueprint color
 * - 4 built-in 1/4-block Mini-Addon sockets on the rear 2x2 panel directly opposite the controller
 */
public class AtomicAssemblerBlockEntity extends AbstractPoweredMachineBlockEntity {
    public static final int BASE_CAPACITY = 5_000_000;
    public static final int BASE_RECEIVE = 250_000;
    public static final int MAX_POLYMER_ML = 4_000;
    public static final int SIZE = 5; // 0 = Blueprint, 1 = Polymer Cartridge Feed, 2..3 = Catalysts, 4 = Output
    public static final int DATA_COUNT = 17;

    // Mode constants synced to AtomicAssemblerScreen
    public static final int MODE_NONE = 0;
    public static final int MODE_ASSEMBLY = 1;
    public static final int MODE_REPLICATION = 2;

    private final SimpleContainer inv = new SimpleContainer(SIZE) {
        @Override public void setChanged() { super.setChanged(); AtomicAssemblerBlockEntity.this.setChanged(); }
        @Override public boolean stillValid(Player player) { return formed && Container.stillValidBlockEntity(AtomicAssemblerBlockEntity.this, player); }
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            if (slot == 0) return stack.getItem() instanceof BlueprintItem;
            if (slot == 1) return stack.getItem() instanceof PolymerCartridgeItem;
            return slot == 2 || slot == 3;
        }
    };

    private final IItemHandler itemHandler = new IItemHandler() {
        @Override public int getSlots() { return SIZE; }
        @Nonnull @Override public ItemStack getStackInSlot(int slot) { return inv.getItem(slot); }
        @Override public int getSlotLimit(int slot) { return slot == 0 ? 1 : 64; }
        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            if (slot == 1) return stack.getItem() instanceof PolymerCartridgeItem;
            return slot == 2 || slot == 3;
        }

        @Nonnull @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !isItemValid(slot, stack)) return stack;
            ItemStack cur = inv.getItem(slot);
            if (cur.isEmpty()) {
                int move = Math.min(stack.getCount(), stack.getMaxStackSize());
                if (!simulate) { inv.setItem(slot, stack.copyWithCount(move)); inv.setChanged(); }
                return move == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - move);
            }
            if (!ItemStack.isSameItemSameComponents(cur, stack)) return stack;
            int room = cur.getMaxStackSize() - cur.getCount();
            if (room <= 0) return stack;
            int move = Math.min(room, stack.getCount());
            if (!simulate) { cur.grow(move); inv.setChanged(); }
            return move == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - move);
        }

        @Nonnull @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot != 4 || amount <= 0) return ItemStack.EMPTY;
            ItemStack cur = inv.getItem(4);
            if (cur.isEmpty()) return ItemStack.EMPTY;
            int take = Math.min(amount, cur.getCount());
            ItemStack out = cur.copyWithCount(take);
            if (!simulate) { cur.shrink(take); inv.setChanged(); }
            return out;
        }
    };

    private boolean checked;
    private boolean formed;
    /** Controller's local X slot along the 4-wide front face: 1 or 2 (auto-detected so either center slot forms!). */
    private int controllerLocalX = 1;
    private int carbonMl;
    private int ferroMl;
    private int aetherMl;
    private int reqCarbon;
    private int reqFerro;
    private int reqAether;
    private int activeMode = MODE_NONE;
    private float progress;
    private int currentTotal = 140;
    private int currentRfTick = 250;
    private ItemStack previewItem = ItemStack.EMPTY;
    private ItemStack syncedOutput = ItemStack.EMPTY;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> EnergyUtil.lo16(energy.getEnergyStored());
                case 1 -> EnergyUtil.hi16(energy.getEnergyStored());
                case 2 -> EnergyUtil.lo16(energy.getMaxEnergyStored());
                case 3 -> EnergyUtil.hi16(energy.getMaxEnergyStored());
                case 4 -> Math.min(1000, (int) (1000.0F * progress / Math.max(1, currentTotal)));
                case 5 -> EnergyUtil.lo16(currentRfTick);
                case 6 -> addons.pack();
                case 7 -> activeMode;
                case 8 -> carbonMl;
                case 9 -> ferroMl;
                case 10 -> aetherMl;
                case 11 -> reqCarbon;
                case 12 -> reqFerro;
                case 13 -> reqAether;
                case 14 -> working ? 1 : 0;
                case 15 -> soundVolumeStep();
                case 16 -> EnergyUtil.hi16(currentRfTick);
                default -> 0;
            };
        }

        @Override public void set(int i, int value) {}
        @Override public int getCount() { return DATA_COUNT; }
    };

    public AtomicAssemblerBlockEntity(BlockPos pos, BlockState state) {
        super(IndustryRegistry.ATOMIC_ASSEMBLER_BE.get(), pos, state, BASE_CAPACITY, BASE_RECEIVE);
    }

    public boolean formed() { return formed; }
    public int controllerLocalX() { return controllerLocalX; }
    public int activeMode() { return activeMode; }
    public IItemHandler itemHandler() { return itemHandler; }
    public ItemStack previewItem() { return previewItem; }
    public ItemStack printedItem() { return inv.getItem(4); }
    public float progressFraction() { return Math.min(1.0F, progress / Math.max(1, currentTotal)); }

    /**
     * Converts local 4x4x4 coordinates (lx in 0..3 left->right looking at front, ly in 0..3, lz in 0..3 front->back)
     * into world BlockPos using the detected controllerLocalX (1 or 2).
     */
    public BlockPos localToWorld(int lx, int ly, int lz, int ctrlLx) {
        Direction front = facing();
        Direction back = front.getOpposite();
        Direction right = front.getCounterClockWise();
        int dxRight = lx - ctrlLx;
        return worldPosition.relative(right, dxRight).relative(back, lz).above(ly);
    }

    public BlockPos localToWorld(int lx, int ly, int lz) {
        return localToWorld(lx, ly, lz, controllerLocalX);
    }

    /** Exact rear-wall HeavyMachineFrameBlock carrying the 2x2 Mini-Addon mounting panel. */
    public BlockPos addonPanelBlockPos() {
        return worldPosition.relative(facing().getOpposite(), 3);
    }

    public boolean containsPart(BlockPos p) {
        BlockPos c0 = localToWorld(0, 0, 0);
        BlockPos c1 = localToWorld(3, 3, 3);
        int minX = Math.min(c0.getX(), c1.getX()), maxX = Math.max(c0.getX(), c1.getX());
        int minY = Math.min(c0.getY(), c1.getY()), maxY = Math.max(c0.getY(), c1.getY());
        int minZ = Math.min(c0.getZ(), c1.getZ()), maxZ = Math.max(c0.getZ(), c1.getZ());
        return p.getX() >= minX && p.getX() <= maxX && p.getY() >= minY && p.getY() <= maxY
                && p.getZ() >= minZ && p.getZ() <= maxZ;
    }

    private boolean matches4x4x4(Level level, int ctrlLx) {
        for (int y = 0; y <= 3; y++) {
            for (int x = 0; x <= 3; x++) {
                for (int z = 0; z <= 3; z++) {
                    BlockPos p = localToWorld(x, y, z, ctrlLx);
                    if (p.equals(worldPosition)) continue;
                    BlockState s = level.getBlockState(p);
                    boolean onEdgeX = (x == 0 || x == 3);
                    boolean onEdgeZ = (z == 0 || z == 3);
                    boolean isCorner = onEdgeX && onEdgeZ;
                    boolean isWall = onEdgeX ^ onEdgeZ;

                    if (y == 0 || y == 3) {
                        if (!s.is(IndustryRegistry.HEAVY_MACHINE_FRAME.get())) return false;
                    } else {
                        if (isCorner) {
                            if (!s.is(IndustryRegistry.HEAVY_MACHINE_FRAME.get())) return false;
                        } else if (isWall) {
                            if (!s.is(IndustryRegistry.TUNGSTEN_GLASS.get())) return false;
                        } else {
                            if (!s.getCollisionShape(level, p).isEmpty()) return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    public void recount(Level level) {
        if (level.isClientSide()) return;
        checked = true;
        int matchedLx = -1;
        if (matches4x4x4(level, controllerLocalX)) {
            matchedLx = controllerLocalX;
        } else {
            int alt = controllerLocalX == 1 ? 2 : 1;
            if (matches4x4x4(level, alt)) {
                setPartsFormed(level, false);
                controllerLocalX = alt;
                matchedLx = alt;
            }
        }
        if (matchedLx >= 0) {
            boolean wasFormed = formed;
            formed = true;
            setPartsFormed(level, true);
            if (!wasFormed) syncToClient();
        } else {
            setPartsFormed(level, false);
            if (formed) {
                formed = false;
                syncToClient();
            }
        }
    }

    public void setPartsFormed(Level level, boolean value) {
        if (level.isClientSide()) return;
        for (int y = 0; y <= 3; y++) {
            for (int x = 0; x <= 3; x++) {
                for (int z = 0; z <= 3; z++) {
                    BlockPos p = localToWorld(x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (s.hasProperty(HeavyMachineFrameBlock.FORMED) && s.getValue(HeavyMachineFrameBlock.FORMED) != value) {
                        level.setBlock(p, s.setValue(HeavyMachineFrameBlock.FORMED, value), 2 | 16);
                    }
                }
            }
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.atomic_assembler");
    }

    @Nullable @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new AtomicAssemblerMenu(id, playerInv, inv, data, this);
    }

    @Override
    public void dropInventory(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, inv);
    }

    private void drainPolymerCartridges() {
        ItemStack feed = inv.getItem(1);
        if (feed.isEmpty() || !(feed.getItem() instanceof PolymerCartridgeItem cart)) return;
        int vol = cart.mlAmount();
        boolean absorbed = switch (cart.polymer()) {
            case CARBON -> {
                if (carbonMl + vol <= MAX_POLYMER_ML) { carbonMl += vol; yield true; }
                yield false;
            }
            case FERRO -> {
                if (ferroMl + vol <= MAX_POLYMER_ML) { ferroMl += vol; yield true; }
                yield false;
            }
            case AETHER -> {
                if (aetherMl + vol <= MAX_POLYMER_ML) { aetherMl += vol; yield true; }
                yield false;
            }
        };
        if (absorbed) {
            feed.shrink(1);
            inv.setChanged();
        }
    }

    private static boolean fits(ItemStack out, ItemStack made) {
        if (out.isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(out, made) && out.getCount() + made.getCount() <= out.getMaxStackSize();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AtomicAssemblerBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (!be.checked || level.getGameTime() % 20 == 0) {
            be.recount(level);
        }
        be.drainPolymerCartridges();
        if (!be.formed) {
            if (be.working) { be.working = false; be.syncToClient(); }
            return;
        }

        ItemStack bp = be.inv.getItem(0);
        AtomicAssemblyRecipe asmRec = null;
        ReplicationRecipe repRec = null;
        int nextMode = MODE_NONE;

        if (bp.getItem() instanceof BlueprintItem bpItem) {
            ResourceLocation id = BlueprintItem.getRecipeId(bp);
            if (id != null) {
                Optional<RecipeHolder<?>> holder = level.getRecipeManager().byKey(id);
                if (holder.isPresent()) {
                    if (!bpItem.isReplication() && holder.get().value() instanceof AtomicAssemblyRecipe a) {
                        asmRec = a;
                        nextMode = MODE_ASSEMBLY;
                    } else if (bpItem.isReplication() && holder.get().value() instanceof ReplicationRecipe r) {
                        repRec = r;
                        nextMode = MODE_REPLICATION;
                    }
                }
            }
        }

        boolean modeChanged = be.activeMode != nextMode;
        be.activeMode = nextMode;

        ItemStack nextPreview = asmRec != null ? asmRec.result().copy()
                : repRec != null ? repRec.target().copy() : ItemStack.EMPTY;
        boolean previewChanged = !ItemStack.isSameItemSameComponents(be.previewItem, nextPreview);
        be.previewItem = nextPreview;

        int needC = asmRec != null ? asmRec.carbonMl() : repRec != null ? repRec.carbonMl() : 0;
        int needF = asmRec != null ? asmRec.ferroMl() : repRec != null ? repRec.ferroMl() : 0;
        int needA = asmRec != null ? asmRec.aetherMl() : repRec != null ? repRec.aetherMl() : 0;
        be.reqCarbon = needC;
        be.reqFerro = needF;
        be.reqAether = needA;

        boolean prevWorking = be.working;
        if (asmRec != null || repRec != null) {
            int baseTicks = asmRec != null ? asmRec.ticks() : repRec.ticks();
            int baseRf = asmRec != null ? asmRec.rfPerTick() : repRec.rfPerTick();
            ItemStack outItem = asmRec != null ? asmRec.result().copy() : repRec.target().copy();

            be.currentTotal = Math.max(20, baseTicks);
            be.currentRfTick = Math.max(20, (int) Math.round(baseRf * be.addons.energyMultiplier()));

            boolean hasPolymers = be.carbonMl >= needC && be.ferroMl >= needF && be.aetherMl >= needA;
            boolean hasCatalysts = asmRec == null || asmRec.matches(new AtomicAssemblyInput(be.inv, 2), level);

            if (hasPolymers && hasCatalysts && fits(be.inv.getItem(4), outItem)
                    && be.energy.getEnergyStored() >= be.currentRfTick) {
                be.energy.consumeEnergyInternal(be.currentRfTick);
                be.progress += (float) be.addons.speedMultiplier();
                be.working = true;

                BlockPos c0 = be.localToWorld(1, 1, 1);
                BlockPos c1 = be.localToWorld(2, 1, 2);
                double cx = (c0.getX() + c1.getX() + 1) * 0.5;
                double cy = c0.getY() + 0.35 + be.progressFraction() * 0.9;
                double cz = (c0.getZ() + c1.getZ() + 1) * 0.5;
                if (level.getGameTime() % 3 == 0) {
                    sl.sendParticles(be.activeMode == MODE_REPLICATION ? ParticleTypes.CRIMSON_SPORE : ParticleTypes.ELECTRIC_SPARK,
                            cx, cy, cz, 3, 0.25, 0.08, 0.25, 0.03);
                }
                if (level.getGameTime() % 14 == 0) {
                    dev.livingadventurers.industry.IndustrySounds.playAssemblerPrint(sl, c0, be.activeMode == MODE_REPLICATION, be.volumeFraction());
                }

                if (be.progress >= be.currentTotal) {
                    be.progress = 0.0F;
                    be.carbonMl -= needC;
                    be.ferroMl -= needF;
                    be.aetherMl -= needA;
                    if (asmRec != null) asmRec.consumeCatalysts(be.inv, 2);

                    if (be.addons.bonusChance() > 0.0F && sl.random.nextFloat() < be.addons.bonusChance()
                            && fits(be.inv.getItem(4), outItem.copyWithCount(outItem.getCount() + 1))) {
                        outItem.grow(1);
                    }
                    ItemStack curOut = be.inv.getItem(4);
                    if (curOut.isEmpty()) be.inv.setItem(4, outItem);
                    else curOut.grow(outItem.getCount());
                    be.inv.setChanged();
                    sl.playSound(null, c0, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.5F, 1.45F);
                    sl.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 18, 0.35, 0.35, 0.35, 0.06);
                }
                be.setChanged();
            } else {
                be.working = false;
            }
        } else {
            be.working = false;
            if (be.progress > 0.0F) { be.progress = 0.0F; be.setChanged(); }
        }

        ItemStack curOutNow = be.inv.getItem(4);
        boolean outputChanged = !ItemStack.isSameItemSameComponents(be.syncedOutput, curOutNow)
                || be.syncedOutput.getCount() != curOutNow.getCount();
        if (outputChanged) be.syncedOutput = curOutNow.copy();
        if (prevWorking != be.working || previewChanged || modeChanged || outputChanged || (be.working && level.getGameTime() % 4 == 0)) {
            be.syncToClient();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        NonNullList<ItemStack> list = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        for (int i = 0; i < SIZE; i++) list.set(i, inv.getItem(i));
        ContainerHelper.saveAllItems(tag, list, registries);
        tag.putInt("CtrlLx", controllerLocalX);
        tag.putInt("CarbonMl", carbonMl);
        tag.putInt("FerroMl", ferroMl);
        tag.putInt("AetherMl", aetherMl);
        tag.putFloat("Progress", progress);
        tag.putInt("Mode", activeMode);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NonNullList<ItemStack> list = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, list, registries);
        for (int i = 0; i < SIZE; i++) inv.setItem(i, list.get(i));
        controllerLocalX = tag.contains("CtrlLx") ? Math.max(1, Math.min(2, tag.getInt("CtrlLx"))) : 1;
        carbonMl = Math.max(0, Math.min(MAX_POLYMER_ML, tag.getInt("CarbonMl")));
        ferroMl = Math.max(0, Math.min(MAX_POLYMER_ML, tag.getInt("FerroMl")));
        aetherMl = Math.max(0, Math.min(MAX_POLYMER_ML, tag.getInt("AetherMl")));
        progress = tag.getFloat("Progress");
        activeMode = tag.getInt("Mode");
    }

    @Override
    protected void writeClientTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeClientTag(tag, registries);
        tag.putInt("CtrlLx", controllerLocalX);
        tag.putInt("Mode", activeMode);
        if (!previewItem.isEmpty()) tag.put("Preview", previewItem.save(registries));
        if (!inv.getItem(4).isEmpty()) tag.put("Printed", inv.getItem(4).save(registries));
        tag.putInt("Total", currentTotal);
        tag.putFloat("Prog", progressFraction());
    }

    @Override
    protected void readClientTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.readClientTag(tag, registries);
        if (tag.contains("CtrlLx")) controllerLocalX = Math.max(1, Math.min(2, tag.getInt("CtrlLx")));
        activeMode = tag.getInt("Mode");
        previewItem = tag.contains("Preview") ? ItemStack.parseOptional(registries, tag.getCompound("Preview")) : ItemStack.EMPTY;
        inv.setItem(4, tag.contains("Printed") ? ItemStack.parseOptional(registries, tag.getCompound("Printed")) : ItemStack.EMPTY);
        if (tag.contains("Total")) currentTotal = Math.max(20, tag.getInt("Total"));
        progress = tag.getFloat("Prog") * currentTotal;
    }
}
