package dev.livingadventurers.alchemy;

import dev.livingadventurers.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Collects ingredients thrown into a water cauldron; once all five are in, the cauldron starts brewing. */
public final class GrannyBrew {
    public static List<Item> ingredients() {
        return List.of(ModRegistry.OAK_ROOT.get(), ModRegistry.SWAMP_SILT.get(), ModRegistry.WOLF_CLAW.get(),
                ModRegistry.WATER_TEAR.get(), ModRegistry.TRAVELER_DUST.get());
    }

    private static final int FULL = 31;

    public static void onItemTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ItemEntity item) || !(item.level() instanceof ServerLevel level) || item.tickCount % 4 != 0) return;
        int index = ingredients().indexOf(item.getItem().getItem());
        if (index < 0) return;
        BlockPos pos = item.blockPosition();
        if (!level.getBlockState(pos).is(Blocks.WATER_CAULDRON)) return;
        BrewData data = BrewData.get(level);
        String key = level.dimension().location() + "@" + pos.asLong();
        int mask = data.mask(key);
        if ((mask & (1 << index)) != 0) return;
        item.getItem().shrink(1);
        if (item.getItem().isEmpty()) item.discard();
        mask |= 1 << index;
        level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8F, 1.2F);
        level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 12, 0.25, 0.1, 0.25, 0.05);
        int count = Integer.bitCount(mask);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, new net.minecraft.world.phys.AABB(pos).inflate(8.0))) {
            player.displayClientMessage(Component.translatable("alchemy.livingadventurers.added", count, 5), true);
        }
        if (mask == FULL) {
            data.clear(key);
            GrannyCauldron.start(level, pos);
        } else {
            data.set(key, mask);
        }
    }

    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !event.getState().is(Blocks.WATER_CAULDRON)) return;
        BrewData data = BrewData.get(level);
        if (!data.isEmpty()) data.clear(level.dimension().location() + "@" + event.getPos().asLong());
    }

    /** Clears stored ingredients if a tracked cauldron was drained, broken or replaced. */
    public static void tick(MinecraftServer server) {
        BrewData data = BrewData.get(server.overworld());
        if (data.isEmpty()) return;
        for (String key : new java.util.ArrayList<>(data.keys())) {
            int sep = key.indexOf('@');
            if (sep <= 0) {
                data.clear(key);
                continue;
            }
            ResourceLocation dimId = ResourceLocation.tryParse(key.substring(0, sep));
            if (dimId == null) {
                data.clear(key);
                continue;
            }
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimId));
            if (level == null) continue;
            BlockPos pos;
            try {
                pos = BlockPos.of(Long.parseLong(key.substring(sep + 1)));
            } catch (NumberFormatException e) {
                data.clear(key);
                continue;
            }
            if (level.hasChunkAt(pos) && !level.getBlockState(pos).is(Blocks.WATER_CAULDRON)) {
                data.clear(key);
            }
        }
    }

    public static final class BrewData extends SavedData {
        private final Map<String, Integer> masks = new HashMap<>();

        public static BrewData get(ServerLevel level) {
            return level.getServer().overworld().getDataStorage()
                    .computeIfAbsent(new SavedData.Factory<>(BrewData::new, BrewData::load), "livingadventurers_granny_brew");
        }

        int mask(String key) {
            return masks.getOrDefault(key, 0);
        }

        void set(String key, int mask) {
            masks.put(key, mask);
            setDirty();
        }

        boolean isEmpty() {
            return masks.isEmpty();
        }

        java.util.Set<String> keys() {
            return masks.keySet();
        }

        void clear(String key) {
            if (masks.remove(key) != null) setDirty();
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CompoundTag out = new CompoundTag();
            masks.forEach(out::putInt);
            tag.put("masks", out);
            return tag;
        }

        static BrewData load(CompoundTag tag, HolderLookup.Provider registries) {
            BrewData data = new BrewData();
            CompoundTag in = tag.getCompound("masks");
            for (String key : in.getAllKeys()) data.masks.put(key, in.getInt(key));
            return data;
        }
    }

    private GrannyBrew() {}
}
