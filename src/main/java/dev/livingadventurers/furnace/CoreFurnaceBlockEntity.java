package dev.livingadventurers.furnace;

import dev.livingadventurers.ModRegistry;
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
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import javax.annotation.Nullable;

/**
 * 3x3x4 multiblock furnace with 4 parallel smelting slots (5x faster than a vanilla furnace).
 * The Furnace Maw (this block) sits on the center of any outer edge on the second layer (y = 1), facing outward.
 */
public class CoreFurnaceBlockEntity extends BlockEntity implements MenuProvider {
    public static final int INPUTS = 4;
    public static final int FUEL = 8;
    public static final int SIZE = 9;
    public static final int DATA = 14;
    public static final int COOK_TIME = 40;
    public static final float MAX_HEAT = 1200.0F;

    private final SimpleContainer inv = new SimpleContainer(SIZE) {
        @Override
        public void setChanged() {
            super.setChanged();
            CoreFurnaceBlockEntity.this.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return formed && Container.stillValidBlockEntity(CoreFurnaceBlockEntity.this, player);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            if (slot >= INPUTS && slot < FUEL) return false;
            if (slot == FUEL) return stack.getBurnTime(RecipeType.SMELTING) > 0;
            return true;
        }
    };
    private final RecipeManager.CachedCheck<SingleRecipeInput, SmeltingRecipe> check = RecipeManager.createCheck(RecipeType.SMELTING);
    private final float[] progress = new float[INPUTS];
    private final int[] counts = new int[5];
    private CoreStats stats = CoreStats.of(0, 0, 0, 0, 0, false, false);
    private boolean checked;
    private boolean formed;
    private boolean volcano;
    private boolean vent;
    private final java.util.List<BlockPos> inputValves = new java.util.ArrayList<>();
    private final java.util.List<BlockPos> outputValves = new java.util.ArrayList<>();
    private BlockPos burnPos;
    private int burnTicks;
    private int burnLeft;
    private int burnTotal;
    private float heat;
    private int syncedHeatBucket = -1;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            if (i == 0) return burnTotal <= 0 ? 0 : (int) (1000L * burnLeft / burnTotal);
            if (i == 1) return (int) (1000.0F * heat / MAX_HEAT);
            if (i < 6) return (int) (1000.0F * progress[i - 2] / COOK_TIME);
            if (i == 11) return formed ? 1 : 0;
            if (i == 12) return volcano ? 1 : 0;
            if (i == 13) return vent ? 1 : 0;
            return counts[i - 6];
        }

        @Override
        public void set(int i, int value) {}

        @Override
        public int getCount() {
            return DATA;
        }
    };

    public CoreFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.CORE_FURNACE_BE.get(), pos, state);
    }

    public Container container() {
        return inv;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.livingadventurers.core_furnace");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new CoreFurnaceMenu(id, inventory, inv, data);
    }

    public boolean formed() {
        return formed;
    }

    public float heatFraction() {
        return Math.max(0.0F, Math.min(1.0F, heat / MAX_HEAT));
    }

    /** Bottom-center (layer 0) of the 3x3x4 body behind the outward-facing Furnace Maw (layer 1 edge center). */
    public BlockPos basePos() {
        BlockState state = getBlockState();
        Direction back = state.hasProperty(CoreFurnaceBlock.FACING)
                ? state.getValue(CoreFurnaceBlock.FACING).getOpposite()
                : Direction.SOUTH;
        return worldPosition.relative(back).below();
    }

    public boolean containsPart(BlockPos p) {
        BlockPos base = basePos();
        return Math.abs(p.getX() - base.getX()) <= 1 && Math.abs(p.getZ() - base.getZ()) <= 1
                && p.getY() >= base.getY() && p.getY() <= base.getY() + 3;
    }

    /** Checks the 3x3x4 body (this block sits at the center of one outer edge in layer 1) and reads modules and core blocks below. */
    public void recount(Level level) {
        checked = true;
        java.util.Arrays.fill(counts, 0);
        inputValves.clear();
        outputValves.clear();
        boolean ok = true;
        boolean hasVolcano = false;
        boolean hasVent = false;
        BlockPos base = basePos();
        for (int y = 0; y <= 3; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = base.offset(dx, y, dz);
                    if (p.equals(worldPosition)) continue;
                    boolean center = dx == 0 && dz == 0;
                    BlockState s = level.getBlockState(p);
                    boolean casing = s.is(ModRegistry.CORE_FURNACE_CASING.get());
                    if (center && y == 2) {
                        hasVolcano = s.is(ModRegistry.FURNACE_VOLCANO.get());
                        ok &= hasVolcano || casing;
                    } else if (center && y == 3) {
                        hasVent = s.is(ModRegistry.FURNACE_HEAT_VENT.get());
                        ok &= hasVent || casing;
                    } else if (center && y == 1) {
                        ok &= casing;
                    } else if (s.is(ModRegistry.FURNACE_INPUT_VALVE.get())) {
                        inputValves.add(p);
                    } else if (s.is(ModRegistry.FURNACE_OUTPUT_VALVE.get())) {
                        outputValves.add(p);
                    } else {
                        ok &= casing;
                    }
                }
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockState s = level.getBlockState(base.offset(dx, -1, dz));
                if (s.is(ModRegistry.FLAME_CORE_BLOCK.get())) counts[0]++;
                else if (s.is(ModRegistry.FROST_CORE_BLOCK.get())) counts[1]++;
                else if (s.is(ModRegistry.STORM_CORE_BLOCK.get())) counts[2]++;
                else if (s.is(ModRegistry.SOUL_CORE_BLOCK.get())) counts[3]++;
                else if (s.is(ModRegistry.ARCANE_CORE_BLOCK.get())) counts[4]++;
            }
        }
        // Always sync part FORMED flags (only writes blocks whose flag actually differs), preventing Z-fighting after fast block swaps.
        setPartsFormed(level, ok);
        formed = ok;
        volcano = ok && hasVolcano;
        vent = ok && hasVent;
        stats = CoreStats.of(counts[0], counts[1], counts[2], counts[3], counts[4], volcano, vent);
    }

    /** Hides the body blocks (and this maw) while assembled so the renderer can draw one sculpted monolithic furnace. */
    public void setPartsFormed(Level level, boolean value) {
        if (level.isClientSide()) return;
        BlockPos base = basePos();
        for (int y = 0; y <= 3; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = base.offset(dx, y, dz);
                    BlockState s = level.getBlockState(p);
                    if (s.getBlock() instanceof FurnacePartBlock && s.getValue(FurnacePartBlock.FORMED) != value) {
                        level.setBlock(p, s.setValue(FurnacePartBlock.FORMED, value), 2 | 16);
                    }
                }
            }
        }
        BlockState self = level.getBlockState(worldPosition);
        if (self.getBlock() instanceof CoreFurnaceBlock && self.getValue(CoreFurnaceBlock.FORMED) != value) {
            level.setBlock(worldPosition, self.setValue(CoreFurnaceBlock.FORMED, value), 2 | 16);
        }
    }

    /** Smeltable items (such as logs) prefer input slots; non-smeltable fuels go to the fuel slot. */
    private int targetSlot(Level level, ItemStack stack) {
        if (resultFor(level, stack) != null) {
            int empty = -1;
            for (int i = 0; i < INPUTS; i++) {
                ItemStack cur = inv.getItem(i);
                if (cur.isEmpty()) {
                    if (empty < 0) empty = i;
                } else if (ItemStack.isSameItemSameComponents(cur, stack) && cur.getCount() < cur.getMaxStackSize()) {
                    return i;
                }
            }
            if (empty >= 0) return empty;
        }
        ItemStack fuel = inv.getItem(FUEL);
        if (stack.getBurnTime(RecipeType.SMELTING) > 0
                && (fuel.isEmpty() || (ItemStack.isSameItemSameComponents(fuel, stack) && fuel.getCount() < fuel.getMaxStackSize()))) {
            return FUEL;
        }
        return -1;
    }

    private void pull(Level level, BlockPos valve) {
        for (Direction dir : Direction.values()) {
            BlockPos neighbour = valve.relative(dir);
            if (containsPart(neighbour)) continue;
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, neighbour, dir.getOpposite());
            if (handler == null) continue;
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack peek = handler.extractItem(slot, 64, true);
                if (peek.isEmpty()) continue;
                int target = targetSlot(level, peek);
                if (target < 0) continue;
                ItemStack cur = inv.getItem(target);
                int room = cur.isEmpty() ? peek.getMaxStackSize() : cur.getMaxStackSize() - cur.getCount();
                int move = Math.min(room, peek.getCount());
                if (move <= 0) continue;
                ItemStack taken = handler.extractItem(slot, move, false);
                if (taken.isEmpty()) continue;
                if (cur.isEmpty()) inv.setItem(target, taken);
                else cur.grow(taken.getCount());
                inv.setChanged();
                return;
            }
        }
    }

    private void push(Level level, BlockPos valve) {
        for (Direction dir : Direction.values()) {
            BlockPos neighbour = valve.relative(dir);
            if (containsPart(neighbour)) continue;
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, neighbour, dir.getOpposite());
            if (handler == null) continue;
            for (int i = INPUTS; i < FUEL; i++) {
                ItemStack stack = inv.getItem(i);
                if (stack.isEmpty()) continue;
                ItemStack rest = ItemHandlerHelper.insertItem(handler, stack.copy(), false);
                int moved = stack.getCount() - rest.getCount();
                if (moved <= 0) continue;
                stack.shrink(moved);
                inv.setChanged();
                return;
            }
            // Also extract spent fuel containers (e.g. empty buckets left by lava buckets) so fuel input never jams.
            ItemStack fuel = inv.getItem(FUEL);
            if (!fuel.isEmpty() && fuel.getBurnTime(RecipeType.SMELTING) <= 0) {
                ItemStack rest = ItemHandlerHelper.insertItem(handler, fuel.copy(), false);
                int moved = fuel.getCount() - rest.getCount();
                if (moved > 0) {
                    fuel.shrink(moved);
                    inv.setChanged();
                    return;
                }
            }
        }
    }

    /**
     * Flame jet out of the heat vent. Reach scales with heat: 10 blocks at 100%, losing 1 block per 10% below 100%.
     * Stops at the first solid block and burns soft non-BlockEntity blocks after 10 seconds.
     */
    private void ventStream(ServerLevel level) {
        int reach = Math.min(10, (int) Math.floor(10.0F * heat / MAX_HEAT + 1.0E-4F));
        if (reach <= 0) {
            burnPos = null;
            burnTicks = 0;
            return;
        }
        BlockPos top = basePos().above(3);
        BlockPos target = null;
        int openHeight = reach;
        for (int i = 1; i <= reach; i++) {
            BlockPos p = top.above(i);
            if (!level.getBlockState(p).isAir()) {
                target = p;
                openHeight = i - 1;
                break;
            }
        }
        double x = top.getX() + 0.5;
        double z = top.getZ() + 0.5;
        if (openHeight > 0) {
            int count = Math.max(1, (openHeight + 2) / 3);
            double span = Math.max(0.15, openHeight - 0.6);
            for (int i = 0; i < count; i++) {
                double py = top.getY() + 1.15 + level.random.nextDouble() * span;
                level.sendParticles(ParticleTypes.FLAME,
                        x + (level.random.nextDouble() - 0.5) * 0.35, py, z + (level.random.nextDouble() - 0.5) * 0.35,
                        0, 0.0, 1.0, 0.0, 0.05 + level.random.nextDouble() * 0.04);
            }
            if (level.getGameTime() % 4 == 0) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE,
                        x, top.getY() + 1.15 + openHeight * 0.75, z,
                        0, 0.0, 1.0, 0.0, 0.06);
            }
            if (level.getGameTime() % 10 == 0) {
                AABB jet = new AABB(top.getX(), top.getY() + 1, top.getZ(),
                        top.getX() + 1, top.getY() + 1 + openHeight, top.getZ() + 1);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, jet, LivingEntity::isAlive)) {
                    e.hurt(level.damageSources().inFire(), 2.0F);
                    e.igniteForSeconds(4.0F);
                }
            }
        }
        if (target == null) {
            burnPos = null;
            burnTicks = 0;
            return;
        }
        BlockState targetState = level.getBlockState(target);
        float hardness = targetState.getDestroySpeed(level, target);
        float obsidian = Blocks.OBSIDIAN.defaultBlockState().getDestroySpeed(level, target);
        if (hardness < 0.0F || hardness >= obsidian || targetState.hasBlockEntity()) {
            burnPos = null;
            burnTicks = 0;
            return;
        }
        if (!target.equals(burnPos)) {
            burnPos = target;
            burnTicks = 0;
        }
        if (++burnTicks % 10 == 0) {
            level.sendParticles(ParticleTypes.FLAME, target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 4, 0.4, 0.4, 0.4, 0.02);
        }
        if (burnTicks >= 200) {
            level.destroyBlock(target, false);
            burnPos = null;
            burnTicks = 0;
        }
    }

    @Nullable
    private ItemStack resultFor(Level level, ItemStack in) {
        if (in.isEmpty()) return null;
        SingleRecipeInput input = new SingleRecipeInput(in);
        return check.getRecipeFor(input, level).map(r -> r.value().assemble(input, level.registryAccess())).orElse(null);
    }

    private static boolean fits(ItemStack out, ItemStack result) {
        if (out.isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(out, result) && out.getCount() + result.getCount() <= out.getMaxStackSize();
    }

    private void syncHeatIfChanged(ServerLevel level, BlockState state) {
        int bucket = Math.round(heat / 60.0F);
        if (bucket != syncedHeatBucket) {
            syncedHeatBucket = bucket;
            level.sendBlockUpdated(worldPosition, state, state, 2);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CoreFurnaceBlockEntity be) {
        if (!(level instanceof ServerLevel server)) return;
        if (!be.checked || level.getGameTime() % 20 == 0) {
            be.recount(level);
            // Refresh state after recount so FORMED updates are never overwritten by LIT updates below.
            state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CoreFurnaceBlock)) return;
        }
        if (!be.formed) {
            boolean dirty = false;
            if (be.heat > 0.0F) {
                be.heat = Math.max(0.0F, be.heat - 3.0F);
                dirty = true;
            }
            for (int i = 0; i < INPUTS; i++) {
                if (be.progress[i] > 0.0F) {
                    be.progress[i] = Math.max(0.0F, be.progress[i] - 2.0F);
                    dirty = true;
                }
            }
            be.burnPos = null;
            be.burnTicks = 0;
            if (state.getValue(CoreFurnaceBlock.LIT)) {
                state = state.setValue(CoreFurnaceBlock.LIT, false);
                level.setBlock(pos, state, 3);
                dirty = true;
            }
            be.syncHeatIfChanged(server, state);
            if (dirty) be.setChanged();
            return;
        }
        if (level.getGameTime() % 10 == 0) {
            for (BlockPos valve : be.inputValves) be.pull(level, valve);
            for (BlockPos valve : be.outputValves) be.push(level, valve);
        }
        int prevBurn = be.burnLeft;
        float prevHeat = be.heat;
        boolean dirty = false;
        boolean[] work = new boolean[INPUTS];
        ItemStack[] results = new ItemStack[INPUTS];
        boolean any = false;
        for (int i = 0; i < INPUTS; i++) {
            ItemStack result = be.resultFor(level, be.inv.getItem(i));
            if (result != null && !result.isEmpty() && fits(be.inv.getItem(INPUTS + i), result)) {
                work[i] = true;
                results[i] = result;
                any = true;
            }
        }
        if (any && be.burnLeft <= 0) be.ignite();
        boolean lit = be.burnLeft > 0;
        if (lit) {
            be.burnLeft -= Math.max(1, (int) Math.round(100.0 * be.stats.burnRate()));
            if (be.burnLeft < 0) be.burnLeft = 0;
            be.heat = Math.min(MAX_HEAT, be.heat + (float) be.stats.heatGain());
        } else {
            be.heat = Math.max(0.0F, be.heat - 3.0F);
        }
        if (be.burnLeft != prevBurn || be.heat != prevHeat) dirty = true;
        for (int i = 0; i < INPUTS; i++) {
            if (!work[i] || !lit) {
                if (be.progress[i] > 0.0F) {
                    be.progress[i] = Math.max(0.0F, be.progress[i] - 2.0F);
                    dirty = true;
                }
                continue;
            }
            be.progress[i] += (float) be.stats.speed();
            dirty = true;
            if (be.progress[i] < COOK_TIME) continue;
            be.progress[i] = 0.0F;
            ItemStack out = be.inv.getItem(INPUTS + i);
            ItemStack made = results[i].copy();
            if (level.random.nextDouble() < be.stats.doubleChance()) {
                made.setCount(made.getCount() * 2);
                server.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 12, 0.4, 0.3, 0.4, 0.5);
            }
            int room = out.isEmpty() ? made.getMaxStackSize() : out.getMaxStackSize() - out.getCount();
            if (made.getCount() > room) made.setCount(Math.max(results[i].getCount(), room));
            if (out.isEmpty()) be.inv.setItem(INPUTS + i, made);
            else out.grow(made.getCount());
            be.inv.getItem(i).shrink(1);
            be.inv.setChanged();
        }
        be.scorch(server);
        if (lit && be.vent) be.ventStream(server);
        else {
            be.burnPos = null;
            be.burnTicks = 0;
        }
        if (state.getValue(CoreFurnaceBlock.LIT) != lit) {
            state = state.setValue(CoreFurnaceBlock.LIT, lit);
            level.setBlock(pos, state, 3);
            dirty = true;
        }
        be.syncHeatIfChanged(server, state);
        if (dirty) be.setChanged();
    }

    private void ignite() {
        ItemStack fuel = inv.getItem(FUEL);
        int time = fuel.getBurnTime(RecipeType.SMELTING);
        if (fuel.isEmpty() || time <= 0) return;
        burnTotal = time * 100;
        burnLeft = burnTotal;
        ItemStack rem = fuel.getCraftingRemainingItem();
        fuel.shrink(1);
        if (!rem.isEmpty()) {
            if (fuel.isEmpty()) {
                inv.setItem(FUEL, rem);
            } else if (level != null) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, rem);
            }
        }
        inv.setChanged();
    }

    private void scorch(ServerLevel level) {
        float frac = heat / MAX_HEAT;
        if (frac < 0.25F) return;
        BlockPos base = basePos();
        if (level.getGameTime() % 6 == 0) {
            level.sendParticles(frac > 0.6F ? ParticleTypes.FLAME : ParticleTypes.SMOKE,
                    base.getX() + 0.5, base.getY() + 2.0, base.getZ() + 0.5,
                    4, 1.6, 1.4, 1.6, 0.01);
        }
        double mul = stats.damage();
        if (mul < 0.05 || level.getGameTime() % 20 != 0) return;
        float dmg = (float) ((0.5 + 3.0 * frac) * mul);
        AABB zone = new AABB(base.getX() - 1, base.getY(), base.getZ() - 1,
                base.getX() + 2, base.getY() + 4, base.getZ() + 2).inflate(1.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone, LivingEntity::isAlive)) {
            e.hurt(level.damageSources().inFire(), dmg);
            if (frac > 0.6F) e.igniteForSeconds(2.0F);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        NonNullList<ItemStack> list = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        for (int i = 0; i < SIZE; i++) list.set(i, inv.getItem(i));
        ContainerHelper.saveAllItems(tag, list, registries);
        tag.putInt("BurnLeft", burnLeft);
        tag.putInt("BurnTotal", burnTotal);
        tag.putFloat("Heat", heat);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NonNullList<ItemStack> list = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, list, registries);
        for (int i = 0; i < SIZE; i++) inv.setItem(i, list.get(i));
        burnLeft = tag.getInt("BurnLeft");
        burnTotal = tag.getInt("BurnTotal");
        heat = tag.getFloat("Heat");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("Heat", heat);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.contains("Heat")) heat = tag.getFloat("Heat");
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
