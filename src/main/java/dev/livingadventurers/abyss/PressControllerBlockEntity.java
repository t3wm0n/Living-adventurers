package dev.livingadventurers.abyss;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class PressControllerBlockEntity extends BlockEntity {
    public static final int DESCENT_TICKS = 22;
    public static final int SQUEEZE_IN_TICKS = 18;
    public static final int RELEASE_TICKS = 6;
    public static final int ASCENT_TICKS = 18;
    public static final int RETRACT_TICKS = RELEASE_TICKS + ASCENT_TICKS;

    private boolean running;
    private boolean crafted;
    private int progress;
    private int craftTick;
    private int total;
    private int cost;
    private int usedMask;
    private ItemStack result = ItemStack.EMPTY;
    private ResourceLocation centerId = ResourceLocation.withDefaultNamespace("air");
    private BlockPos centerPos = BlockPos.ZERO;
    private final List<BlockPos> fluxes = new ArrayList<>();
    @Nullable
    private PressStructure.Layout clientLayout;

    public PressControllerBlockEntity(BlockPos pos, BlockState state) {
        super(AbyssRegistry.PRESS_CONTROLLER_BE.get(), pos, state);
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
        for (int i = 0; i < layout.fluxes().size(); i++) {
            if (server.getBlockEntity(layout.fluxes().get(i)) instanceof AbyssalFluxBlockEntity flux && !flux.stored().isEmpty()) {
                items.add(flux.stored().copy());
                mask |= 1 << i;
            }
        }
        VacuumPressRecipe recipe = null;
        if (!centerState.isAir() && !items.isEmpty()) {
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
        if (!(server.getBlockEntity(layout.battery()) instanceof PressBatteryBlockEntity battery) || battery.energy() < recipe.energy()) {
            message(player, "no_energy");
            return;
        }
        running = true;
        crafted = false;
        progress = 0;
        craftTick = Math.max(DESCENT_TICKS + SQUEEZE_IN_TICKS + 10, recipe.ticks());
        total = craftTick + RETRACT_TICKS;
        cost = recipe.energy();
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
        setFluxState(server, false, false);
        setActive(server, false);
        server.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 0.8F);
        sync();
    }

    void onBroken(ServerLevel server) {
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
            if ((usedMask & (1 << i)) != 0 && !(server.getBlockEntity(layout.fluxes().get(i)) instanceof AbyssalFluxBlockEntity flux && !flux.stored().isEmpty())) return false;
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
        if (be.running) {
            if (be.progress < be.total) be.progress++;
        } else if (be.clientLayout == null || level.getGameTime() % 20 == 0) {
            be.clientLayout = PressStructure.find(level, pos);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PressControllerBlockEntity be) {
        if (!be.running || !(level instanceof ServerLevel server)) return;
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
        server.setBlock(centerPos, Blocks.AIR.defaultBlockState(), 3);
        for (int i = 0; i < fluxes.size(); i++) {
            BlockPos pos = fluxes.get(i);
            boolean used = (usedMask & (1 << i)) != 0;
            if (used && server.getBlockEntity(pos) instanceof AbyssalFluxBlockEntity flux) {
                flux.take();
            }
            if (used) {
                BlockState state = server.getBlockState(pos);
                if (state.is(AbyssRegistry.ABYSSAL_FLUX.get())) {
                    server.setBlock(pos, state.setValue(AbyssalFluxBlock.CHARGES, Math.max(0, state.getValue(AbyssalFluxBlock.CHARGES) - 1)), 3);
                }
            }
        }
        Vec3 center = Vec3.atCenterOf(centerPos);
        ItemStack left = result.copy();
        while (!left.isEmpty()) {
            ItemStack part = left.split(left.getMaxStackSize());
            ItemEntity drop = new ItemEntity(server, center.x, center.y - 0.15, center.z, part, 0.0, 0.15, 0.0);
            drop.setDefaultPickUpDelay();
            server.addFreshEntity(drop);
        }
        server.playSound(null, centerPos, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.BLOCKS, 0.5F, 0.6F);
        server.sendParticles(ParticleTypes.POOF, center.x, center.y, center.z, 30, 0.4, 0.4, 0.4, 0.05);
        server.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 24, 0.4, 0.4, 0.4, 0.1);
        server.sendParticles(new DustParticleOptions(Vec3.fromRGB24(tint()).toVector3f(), 1.5F), center.x, center.y, center.z, 30, 0.5, 0.5, 0.5, 0.0);
        crafted = true;
        result = ItemStack.EMPTY;
        sync();
    }

    private void finishCycle(ServerLevel server) {
        running = false;
        crafted = false;
        progress = 0;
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
        tag.putBoolean("Running", running);
        if (!running) return;
        tag.putBoolean("Crafted", crafted);
        tag.putInt("Progress", progress);
        tag.putInt("CraftTick", craftTick);
        tag.putInt("Total", total);
        tag.putInt("Cost", cost);
        tag.putInt("Used", usedMask);
        tag.putString("Center", centerId.toString());
        tag.putLong("CenterPos", centerPos.asLong());
        tag.putLongArray("Fluxes", fluxes.stream().mapToLong(BlockPos::asLong).toArray());
        if (!result.isEmpty()) tag.put("Result", result.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        running = tag.getBoolean("Running");
        if (!running) {
            crafted = false;
            progress = 0;
            return;
        }
        crafted = tag.getBoolean("Crafted");
        progress = tag.getInt("Progress");
        total = Math.max(1, tag.getInt("Total"));
        craftTick = tag.contains("CraftTick") ? tag.getInt("CraftTick") : Math.max(1, total - RETRACT_TICKS);
        cost = tag.getInt("Cost");
        usedMask = tag.getInt("Used");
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
