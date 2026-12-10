package dev.livingadventurers.furnace;

import dev.livingadventurers.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;

/** 4 parallel smelting slots (5x faster than a furnace). Heat builds while burning and scorches the surroundings. */
public class CoreFurnaceBlockEntity extends BlockEntity implements MenuProvider {
    public static final int INPUTS = 4;
    public static final int FUEL = 8;
    public static final int SIZE = 9;
    public static final int DATA = 11;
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
            return Container.stillValidBlockEntity(CoreFurnaceBlockEntity.this, player);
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
    private CoreStats stats = CoreStats.of(0, 0, 0, 0, 0);
    private int burnLeft;
    private int burnTotal;
    private float heat;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            if (i == 0) return burnTotal <= 0 ? 0 : (int) (1000L * burnLeft / burnTotal);
            if (i == 1) return (int) (1000.0F * heat / MAX_HEAT);
            if (i < 6) return (int) (1000.0F * progress[i - 2] / COOK_TIME);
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

    private void recount(Level level) {
        java.util.Arrays.fill(counts, 0);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockState s = level.getBlockState(worldPosition.offset(dx, -1, dz));
                if (s.is(ModRegistry.FLAME_CORE_BLOCK.get())) counts[0]++;
                else if (s.is(ModRegistry.FROST_CORE_BLOCK.get())) counts[1]++;
                else if (s.is(ModRegistry.STORM_CORE_BLOCK.get())) counts[2]++;
                else if (s.is(ModRegistry.SOUL_CORE_BLOCK.get())) counts[3]++;
                else if (s.is(ModRegistry.ARCANE_CORE_BLOCK.get())) counts[4]++;
            }
        }
        stats = CoreStats.of(counts[0], counts[1], counts[2], counts[3], counts[4]);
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

    public static void serverTick(Level level, BlockPos pos, BlockState state, CoreFurnaceBlockEntity be) {
        if (!(level instanceof ServerLevel server)) return;
        if (level.getGameTime() % 20 == 0 || be.stats == null) be.recount(level);
        boolean wasLit = be.burnLeft > 0;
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
        for (int i = 0; i < INPUTS; i++) {
            if (!work[i] || !lit) {
                be.progress[i] = Math.max(0.0F, be.progress[i] - 2.0F);
                continue;
            }
            be.progress[i] += (float) be.stats.speed();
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
        be.scorch(server, pos);
        if (wasLit != lit) {
            level.setBlock(pos, state.setValue(CoreFurnaceBlock.LIT, lit), 3);
        }
        be.setChanged();
    }

    private void ignite() {
        ItemStack fuel = inv.getItem(FUEL);
        int time = fuel.getBurnTime(RecipeType.SMELTING);
        if (fuel.isEmpty() || time <= 0) return;
        burnTotal = time * 100;
        burnLeft = burnTotal;
        if (fuel.hasCraftingRemainingItem() && fuel.getCount() == 1) inv.setItem(FUEL, fuel.getCraftingRemainingItem());
        else fuel.shrink(1);
        inv.setChanged();
    }

    private void scorch(ServerLevel level, BlockPos pos) {
        float frac = heat / MAX_HEAT;
        if (frac < 0.25F) return;
        if (level.getGameTime() % 6 == 0) {
            level.sendParticles(frac > 0.6F ? ParticleTypes.FLAME : ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                    3, 0.9, 0.4, 0.9, 0.01);
        }
        double mul = stats.damage();
        if (mul < 0.05 || level.getGameTime() % 20 != 0) return;
        float dmg = (float) ((0.5 + 3.0 * frac) * mul);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(1.0), LivingEntity::isAlive)) {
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
}
