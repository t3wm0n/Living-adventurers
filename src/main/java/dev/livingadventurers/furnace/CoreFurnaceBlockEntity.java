package dev.livingadventurers.furnace;

import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.industry.CoreAlloyInput;
import dev.livingadventurers.industry.CoreAlloyRecipe;
import dev.livingadventurers.industry.CoreSmeltingRecipe;
import dev.livingadventurers.industry.IndustryRegistry;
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
import net.minecraft.world.item.crafting.RecipeHolder;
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
import java.util.Optional;

/**
 * 3x3x4 multiblock Core Furnace with ultra-high temperatures (20 C .. 4050 C).
 * Without a Furnace Crucible: 4 parallel smelting slots supporting vanilla smelting and high-temp core_smelting.
 * With a Furnace Crucible at base.above(1): 2x2 alloy brewing grid producing industrial alloys (core_alloy).
 */
public class CoreFurnaceBlockEntity extends BlockEntity implements MenuProvider {
    public static final int INPUTS = 4;
    public static final int FUEL = 8;
    public static final int SIZE = 9;
    public static final int DATA = 19;
    public static final int COOK_TIME = 40;
    public static final float AMBIENT_TEMP = 20.0F;
    public static final float MAX_HEAT = CoreStats.MAX_POSSIBLE_TEMP;

    private record SmeltWork(ItemStack result, int minTemp, int cookTime) {}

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
    private final RecipeManager.CachedCheck<SingleRecipeInput, SmeltingRecipe> vanillaCheck = RecipeManager.createCheck(RecipeType.SMELTING);
    private final RecipeManager.CachedCheck<SingleRecipeInput, CoreSmeltingRecipe> coreSmeltCheck =
            RecipeManager.createCheck(IndustryRegistry.CORE_SMELTING.get());
    private final RecipeManager.CachedCheck<CoreAlloyInput, CoreAlloyRecipe> alloyCheck =
            RecipeManager.createCheck(IndustryRegistry.CORE_ALLOY.get());

    private final float[] progress = new float[INPUTS];
    private final int[] slotCookTimes = {COOK_TIME, COOK_TIME, COOK_TIME, COOK_TIME};
    private final int[] counts = new int[5];
    private CoreStats stats = CoreStats.of(0, 0, 0, 0, 0, false, false);
    private boolean checked;
    private boolean formed;
    private boolean volcano;
    private boolean vent;
    private boolean crucible;
    private boolean alloyMode = true;
    private final java.util.List<BlockPos> inputValves = new java.util.ArrayList<>();
    private final java.util.List<BlockPos> outputValves = new java.util.ArrayList<>();
    private BlockPos burnPos;
    private int burnTicks;
    private int burnLeft;
    private int burnTotal;
    /** Internal chamber temperature in degrees Celsius (20 .. 4050). */
    private float temp = AMBIENT_TEMP;
    private int requiredTemp;
    private int syncedTempBucket = -1;
    private int soundVolume = 4;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            if (i == 0) return burnTotal <= 0 ? 0 : (int) (1000L * burnLeft / burnTotal);
            if (i == 1) return Math.round(temp);
            if (i < 6) {
                int idx = i - 2;
                int ct = Math.max(1, slotCookTimes[idx]);
                return Math.min(1000, (int) (1000.0F * progress[idx] / ct));
            }
            if (i == 11) return formed ? 1 : 0;
            if (i == 12) return volcano ? 1 : 0;
            if (i == 13) return vent ? 1 : 0;
            if (i == 14) return crucible ? 1 : 0;
            if (i == 15) return stats.maxTemp();
            if (i == 16) return requiredTemp;
            if (i == 17) return isAlloyModeActive() ? 1 : 0;
            if (i == 18) return soundVolume;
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
        return Component.translatable(isAlloyModeActive() ? "block.livingadventurers.furnace_crucible" : "block.livingadventurers.core_furnace");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new CoreFurnaceMenu(id, inventory, inv, data, crucible, isAlloyModeActive(), this);
    }

    public boolean formed() {
        return formed;
    }

    public boolean hasCrucible() {
        return crucible;
    }

    public boolean isAlloyModeActive() {
        return crucible && alloyMode;
    }

    public float volumeFraction() {
        return Math.max(0, Math.min(4, soundVolume)) * 0.25F;
    }

    public void cycleSoundVolume() {
        soundVolume = (soundVolume + 4) % 5; // 4(100%) -> 3(75%) -> 2(50%) -> 1(25%) -> 0(0%) -> 4
        setChanged();
    }

    public void toggleAlloyMode(ServerPlayer player) {
        if (!crucible) return;
        alloyMode = !alloyMode;
        for (int i = 0; i < INPUTS; i++) progress[i] = 0.0F;
        setChanged();
        player.openMenu(this, buf -> {
            buf.writeBoolean(crucible);
            buf.writeBoolean(isAlloyModeActive());
        });
    }

    public float temperature() {
        return temp;
    }

    /** Normalized 0..1 visual glow intensity (reaches 1.0 at ~1220 C and stays full at ultra-temperatures). */
    public float heatFraction() {
        return Math.max(0.0F, Math.min(1.0F, (temp - AMBIENT_TEMP) / 1200.0F));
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

    /** Checks the 3x3x4 body and reads Volcano (y=2), Heat Vent (y=3), Crucible (y=1) and core blocks below. */
    public void recount(Level level) {
        checked = true;
        java.util.Arrays.fill(counts, 0);
        inputValves.clear();
        outputValves.clear();
        boolean ok = true;
        boolean hasVolcano = false;
        boolean hasVent = false;
        boolean hasCrucible = false;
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
                        hasCrucible = s.is(IndustryRegistry.FURNACE_CRUCIBLE.get());
                        ok &= hasCrucible || casing;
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
        setPartsFormed(level, ok);
        boolean prevCrucible = crucible;
        formed = ok;
        volcano = ok && hasVolcano;
        vent = ok && hasVent;
        crucible = ok && hasCrucible;
        stats = CoreStats.of(counts[0], counts[1], counts[2], counts[3], counts[4], volcano, vent);
        if (prevCrucible != crucible && level instanceof ServerLevel sl) {
            for (int i = 0; i < INPUTS; i++) progress[i] = 0.0F;
            sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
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

    private boolean isAlloyIngredient(Level level, ItemStack stack) {
        for (RecipeHolder<CoreAlloyRecipe> holder : level.getRecipeManager().getAllRecipesFor(IndustryRegistry.CORE_ALLOY.get())) {
            if (holder.value().acceptsIngredient(stack)) return true;
        }
        return false;
    }

    /** Routes valid smelting / alloy ingredients to input slots; non-processable fuels go to the fuel slot. */
    private int targetSlot(Level level, ItemStack stack) {
        boolean validInput = isAlloyModeActive() ? isAlloyIngredient(level, stack) : smeltWorkFor(level, stack) != null;
        if (validInput) {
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

    /** Flame jet out of the heat vent. Reach scales up to 10 blocks with heat fraction. */
    private void ventStream(ServerLevel level) {
        int reach = Math.min(10, (int) Math.floor(10.0F * heatFraction() + 1.0E-4F));
        if (reach <= 0) {
            burnPos = null;
            burnTicks = 0;
            return;
        }
        BlockPos top = basePos().above(3);
        if (level.getBlockState(top.above()).is(IndustryRegistry.THERMAL_TURBINE.get())) {
            // Thermal Turbine captures the exhaust cleanly without burning blocks or entities
            burnPos = null;
            burnTicks = 0;
            return;
        }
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
            var flame = temp >= 2500.0F ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;
            for (int i = 0; i < count; i++) {
                double py = top.getY() + 1.15 + level.random.nextDouble() * span;
                level.sendParticles(flame,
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
    private SmeltWork smeltWorkFor(Level level, ItemStack in) {
        if (in.isEmpty()) return null;
        SingleRecipeInput input = new SingleRecipeInput(in);
        Optional<RecipeHolder<CoreSmeltingRecipe>> high = coreSmeltCheck.getRecipeFor(input, level);
        if (high.isPresent()) {
            CoreSmeltingRecipe r = high.get().value();
            ItemStack out = r.assemble(input, level.registryAccess());
            if (!out.isEmpty()) return new SmeltWork(out, r.minTemp(), Math.max(10, r.cookTime()));
        }
        Optional<RecipeHolder<SmeltingRecipe>> van = vanillaCheck.getRecipeFor(input, level);
        if (van.isPresent()) {
            ItemStack out = van.get().value().assemble(input, level.registryAccess());
            if (!out.isEmpty()) return new SmeltWork(out, 0, COOK_TIME);
        }
        return null;
    }

    private static boolean fits(ItemStack out, ItemStack result) {
        if (out.isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(out, result) && out.getCount() + result.getCount() <= out.getMaxStackSize();
    }

    private void syncTempIfChanged(ServerLevel level, BlockState state) {
        int bucket = Math.round(temp / 80.0F);
        if (bucket != syncedTempBucket) {
            syncedTempBucket = bucket;
            level.sendBlockUpdated(worldPosition, state, state, 2);
        }
    }

    private void stepTemperature(boolean lit) {
        float target = lit ? (float) stats.maxTemp() : AMBIENT_TEMP;
        if (temp < target) {
            float gain = (float) (2.2 * stats.heatGain());
            temp = Math.min(target, temp + gain);
        } else if (temp > target) {
            float loss = lit ? 4.0F : 3.5F;
            temp = Math.max(target, temp - loss);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CoreFurnaceBlockEntity be) {
        if (!(level instanceof ServerLevel server)) return;
        if (!be.checked || level.getGameTime() % 20 == 0) {
            be.recount(level);
            state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CoreFurnaceBlock)) return;
        }
        if (!be.formed) {
            boolean dirty = false;
            if (be.temp > AMBIENT_TEMP) {
                be.temp = Math.max(AMBIENT_TEMP, be.temp - 4.0F);
                dirty = true;
            }
            for (int i = 0; i < INPUTS; i++) {
                if (be.progress[i] > 0.0F) {
                    be.progress[i] = Math.max(0.0F, be.progress[i] - 2.0F);
                    dirty = true;
                }
            }
            be.requiredTemp = 0;
            be.burnPos = null;
            be.burnTicks = 0;
            if (state.getValue(CoreFurnaceBlock.LIT)) {
                state = state.setValue(CoreFurnaceBlock.LIT, false);
                level.setBlock(pos, state, 3);
                dirty = true;
            }
            be.syncTempIfChanged(server, state);
            if (dirty) be.setChanged();
            return;
        }
        if (level.getGameTime() % 10 == 0) {
            for (BlockPos valve : be.inputValves) be.pull(level, valve);
            for (BlockPos valve : be.outputValves) be.push(level, valve);
        }

        int prevBurn = be.burnLeft;
        float prevTemp = be.temp;
        boolean dirty = false;
        be.requiredTemp = 0;

        if (be.isAlloyModeActive()) {
            dirty |= be.tickCrucibleMode(server, pos);
        } else {
            dirty |= be.tickSmeltMode(server, pos);
        }

        boolean lit = be.burnLeft > 0;
        if (be.burnLeft != prevBurn || Math.abs(be.temp - prevTemp) > 0.01F) dirty = true;

        be.scorch(server);
        // Multi-stage Core Furnace audio: smoldering embers when cooling, 3 roaring tiers when lit
        if (lit) {
            int interval = be.temp >= 2500.0F ? 14 : be.temp >= 1200.0F ? 16 : 20;
            if (level.getGameTime() % interval == 0) {
                dev.livingadventurers.industry.IndustrySounds.playFurnaceBurn(server, pos, be.temp, be.volumeFraction());
            }
        } else if (be.temp > 120.0F && level.getGameTime() % 30 == 0) {
            dev.livingadventurers.industry.IndustrySounds.playFurnaceSmolder(server, pos, be.volumeFraction());
        }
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
        be.syncTempIfChanged(server, state);
        if (dirty) be.setChanged();
    }

    private boolean tickSmeltMode(ServerLevel server, BlockPos pos) {
        boolean dirty = false;
        SmeltWork[] works = new SmeltWork[INPUTS];
        boolean canStartHeat = false;
        int highestBlockedOrWaiting = 0;

        for (int i = 0; i < INPUTS; i++) {
            SmeltWork work = smeltWorkFor(server, inv.getItem(i));
            if (work != null && fits(inv.getItem(INPUTS + i), work.result())) {
                works[i] = work;
                slotCookTimes[i] = work.cookTime();
                if (work.minTemp() > 0 && temp < work.minTemp()) {
                    highestBlockedOrWaiting = Math.max(highestBlockedOrWaiting, work.minTemp());
                }
                // Only ignite fuel if this furnace's maxTemp can actually reach the recipe's minTemp
                if (stats.maxTemp() >= work.minTemp()) {
                    canStartHeat = true;
                }
            } else {
                slotCookTimes[i] = COOK_TIME;
            }
        }
        requiredTemp = highestBlockedOrWaiting;

        if (canStartHeat && burnLeft <= 0) ignite();
        boolean lit = burnLeft > 0;
        if (lit) {
            burnLeft -= Math.max(1, (int) Math.round(100.0 * stats.burnRate()));
            if (burnLeft < 0) burnLeft = 0;
        }
        stepTemperature(lit);

        for (int i = 0; i < INPUTS; i++) {
            SmeltWork work = works[i];
            boolean ready = work != null && lit && temp + 0.5F >= work.minTemp();
            if (!ready) {
                if (progress[i] > 0.0F) {
                    progress[i] = Math.max(0.0F, progress[i] - 2.0F);
                    dirty = true;
                }
                continue;
            }
            progress[i] += (float) stats.speed();
            dirty = true;
            if (progress[i] < work.cookTime()) continue;
            progress[i] = 0.0F;
            ItemStack out = inv.getItem(INPUTS + i);
            ItemStack made = work.result().copy();
            if (server.random.nextDouble() < stats.doubleChance()) {
                made.setCount(made.getCount() * 2);
                server.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 12, 0.4, 0.3, 0.4, 0.5);
            }
            int room = out.isEmpty() ? made.getMaxStackSize() : out.getMaxStackSize() - out.getCount();
            if (made.getCount() > room) made.setCount(Math.max(work.result().getCount(), room));
            if (out.isEmpty()) inv.setItem(INPUTS + i, made);
            else out.grow(made.getCount());
            inv.getItem(i).shrink(1);
            inv.setChanged();
        }
        return dirty;
    }

    private boolean tickCrucibleMode(ServerLevel server, BlockPos pos) {
        boolean dirty = false;
        for (int i = 1; i < INPUTS; i++) progress[i] = 0.0F;

        CoreAlloyInput alloyIn = new CoreAlloyInput(inv);
        Optional<RecipeHolder<CoreAlloyRecipe>> match = alloyCheck.getRecipeFor(alloyIn, server);
        CoreAlloyRecipe recipe = null;
        ItemStack result = ItemStack.EMPTY;
        if (match.isPresent()) {
            CoreAlloyRecipe cand = match.get().value();
            ItemStack outStack = cand.assemble(alloyIn, server.registryAccess());
            if (!outStack.isEmpty() && fits(inv.getItem(INPUTS), outStack)) {
                recipe = cand;
                result = outStack;
                slotCookTimes[0] = Math.max(20, recipe.cookTime());
                if (temp < recipe.minTemp()) {
                    requiredTemp = recipe.minTemp();
                }
            }
        }
        if (recipe == null) {
            slotCookTimes[0] = 100;
        }

        boolean canStartHeat = recipe != null && stats.maxTemp() >= recipe.minTemp();
        if (canStartHeat && burnLeft <= 0) ignite();
        boolean lit = burnLeft > 0;
        if (lit) {
            burnLeft -= Math.max(1, (int) Math.round(100.0 * stats.burnRate()));
            if (burnLeft < 0) burnLeft = 0;
        }
        stepTemperature(lit);

        boolean ready = recipe != null && lit && temp + 0.5F >= recipe.minTemp();
        if (!ready) {
            if (progress[0] > 0.0F) {
                progress[0] = Math.max(0.0F, progress[0] - 2.0F);
                dirty = true;
            }
            return dirty;
        }

        progress[0] += (float) stats.speed();
        dirty = true;
        if (progress[0] < recipe.cookTime()) return dirty;

        progress[0] = 0.0F;
        ItemStack out = inv.getItem(INPUTS);
        ItemStack made = result.copy();
        if (server.random.nextDouble() < stats.doubleChance()) {
            made.setCount(made.getCount() * 2);
            server.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 14, 0.4, 0.3, 0.4, 0.5);
        }
        int room = out.isEmpty() ? made.getMaxStackSize() : out.getMaxStackSize() - out.getCount();
        if (made.getCount() > room) made.setCount(Math.max(result.getCount(), room));
        if (out.isEmpty()) inv.setItem(INPUTS, made);
        else out.grow(made.getCount());
        recipe.consumeFrom(inv);
        inv.setChanged();
        return true;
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
        float frac = heatFraction();
        if (frac < 0.25F) return;
        BlockPos base = basePos();
        if (level.getGameTime() % 6 == 0) {
            var p = temp >= 2500.0F ? ParticleTypes.SOUL_FIRE_FLAME : (frac > 0.6F ? ParticleTypes.FLAME : ParticleTypes.SMOKE);
            level.sendParticles(p, base.getX() + 0.5, base.getY() + 2.0, base.getZ() + 0.5, 4, 1.6, 1.4, 1.6, 0.01);
        }
        double mul = stats.damage();
        if (mul < 0.05 || level.getGameTime() % 20 != 0) return;
        // Ultra-high temperatures amplify the thermal aura gently above 1200 C
        float tempScale = 1.0F + Math.max(0.0F, (temp - 1200.0F) / 2850.0F) * 0.65F;
        float dmg = (float) ((0.5 + 3.0 * frac) * mul * tempScale);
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
        tag.putFloat("TempC", temp);
        tag.putBoolean("AlloyMode", alloyMode);
        tag.putInt("SoundVol", soundVolume);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NonNullList<ItemStack> list = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, list, registries);
        for (int i = 0; i < SIZE; i++) inv.setItem(i, list.get(i));
        burnLeft = tag.getInt("BurnLeft");
        burnTotal = tag.getInt("BurnTotal");
        alloyMode = !tag.contains("AlloyMode") || tag.getBoolean("AlloyMode");
        soundVolume = tag.contains("SoundVol") ? Math.max(0, Math.min(4, tag.getInt("SoundVol"))) : 4;
        if (tag.contains("TempC")) {
            temp = Math.max(AMBIENT_TEMP, Math.min(MAX_HEAT, tag.getFloat("TempC")));
        } else if (tag.contains("Heat")) {
            // Migrate legacy 0..1200 heat into Celsius
            temp = AMBIENT_TEMP + Math.max(0.0F, tag.getFloat("Heat")) * (1000.0F / 1200.0F);
        } else {
            temp = AMBIENT_TEMP;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("TempC", temp);
        tag.putBoolean("AlloyMode", alloyMode);
        tag.putInt("SoundVol", soundVolume);
        tag.putBoolean("Crucible", crucible);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.contains("TempC")) temp = tag.getFloat("TempC");
        if (tag.contains("Crucible")) crucible = tag.getBoolean("Crucible");
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
