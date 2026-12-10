package dev.livingadventurers.abyss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class EternalCauldronBlockEntity extends BlockEntity {
    public static final int MAX = 4;
    public static final int BREW_TIME = 200;
    private static final int[] LAVA_COLOR = {0xFF, 0x73, 0x1A};
    private static final int[] ICHOR_COLOR = {0x2B, 0xFF, 0x6B};

    private CauldronFluid fluid = CauldronFluid.EMPTY;
    private int amount;
    private int ichorAdded;
    private int brew;

    public EternalCauldronBlockEntity(BlockPos pos, BlockState state) {
        super(AbyssRegistry.ETERNAL_CAULDRON_BE.get(), pos, state);
    }

    public CauldronFluid fluid() {
        return fluid;
    }

    public int amount() {
        return amount;
    }

    public int ichorAdded() {
        return ichorAdded;
    }

    public boolean brewing() {
        return fluid == CauldronFluid.LAVA && ichorAdded > 0;
    }

    public void set(CauldronFluid newFluid, int newAmount) {
        fluid = newAmount <= 0 ? CauldronFluid.EMPTY : newFluid;
        amount = Math.max(0, Math.min(MAX, newAmount));
        if (fluid != CauldronFluid.LAVA) {
            ichorAdded = 0;
            brew = 0;
        }
        sync();
    }

    public void addIchorBottle() {
        ichorAdded = Math.min(4, ichorAdded + 1);
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    private static DustParticleOptions dust(int[] from, int[] to, float t) {
        float r = (from[0] + (to[0] - from[0]) * t) / 255.0F;
        float g = (from[1] + (to[1] - from[1]) * t) / 255.0F;
        float b = (from[2] + (to[2] - from[2]) * t) / 255.0F;
        return new DustParticleOptions(new Vector3f(r, g, b), 1.0F);
    }

    public static void serverTick(Level world, BlockPos pos, BlockState state, EternalCauldronBlockEntity be) {
        if (!(world instanceof ServerLevel server)) return;
        if (be.fluid != CauldronFluid.LAVA || be.amount < MAX) {
            if (be.ichorAdded != 0 || be.brew != 0) {
                be.ichorAdded = 0;
                be.brew = 0;
                be.sync();
            }
            return;
        }
        if (be.ichorAdded < 4) {
            AABB bowl = new AABB(pos.getX() + 0.15, pos.getY() + 0.25, pos.getZ() + 0.15, pos.getX() + 0.85, pos.getY() + 1.0, pos.getZ() + 0.85);
            for (ItemEntity item : server.getEntitiesOfClass(ItemEntity.class, bowl, e -> e.getItem().is(AbyssRegistry.ICHOR.get()))) {
                ItemStack stack = item.getItem();
                while (!stack.isEmpty() && be.ichorAdded < 4) {
                    stack.shrink(1);
                    be.ichorAdded++;
                    ItemEntity bottle = new ItemEntity(server, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                            new ItemStack(Items.GLASS_BOTTLE), 0.0, 0.25, 0.0);
                    bottle.setDefaultPickUpDelay();
                    server.addFreshEntity(bottle);
                    server.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 0.9F);
                }
                if (stack.isEmpty()) item.discard();
                be.sync();
            }
        }
        if (be.ichorAdded <= 0) return;
        double cx = pos.getX() + 0.5;
        double cz = pos.getZ() + 0.5;
        double top = pos.getY() + 0.95;
        if (server.getGameTime() % 4 == 0) {
            server.sendParticles(dust(LAVA_COLOR, ICHOR_COLOR, be.ichorAdded / 4.0F), cx, top, cz, 3, 0.3, 0.05, 0.3, 0.0);
        }
        if (be.ichorAdded < 4) return;
        be.brew++;
        if (be.brew == 1) server.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 0.5F);
        if (be.brew % 20 == 0) server.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 1.0F, 0.5F + be.brew / 400.0F);
        double angle = be.brew * 0.45;
        double radius = 0.3 + 0.1 * Math.sin(be.brew * 0.2);
        for (int i = 0; i < 2; i++) {
            double a = angle + i * Math.PI;
            DustParticleOptions color = new DustParticleOptions(i == 0 ? new Vector3f(0.17F, 1.0F, 0.42F) : new Vector3f(0.63F, 0.25F, 1.0F), 1.1F);
            server.sendParticles(color, cx + Math.cos(a) * radius, top + 0.05 + (be.brew % 40) / 100.0, cz + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
        if (be.brew % 10 == 0) server.sendParticles(ParticleTypes.WITCH, cx, top + 0.1, cz, 4, 0.25, 0.1, 0.25, 0.0);
        if (be.brew >= BREW_TIME) {
            be.fluid = CauldronFluid.FLUX;
            be.amount = MAX;
            be.ichorAdded = 0;
            be.brew = 0;
            server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2F, 0.6F);
            server.sendParticles(ParticleTypes.END_ROD, cx, top, cz, 20, 0.3, 0.2, 0.3, 0.05);
            be.sync();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Fluid", fluid.name());
        tag.putInt("Amount", amount);
        tag.putInt("Ichor", ichorAdded);
        tag.putInt("Brew", brew);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fluid = CauldronFluid.byName(tag.getString("Fluid"));
        amount = tag.getInt("Amount");
        ichorAdded = tag.getInt("Ichor");
        brew = tag.getInt("Brew");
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
