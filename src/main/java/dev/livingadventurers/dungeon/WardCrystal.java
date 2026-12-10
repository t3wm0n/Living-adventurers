package dev.livingadventurers.dungeon;

import dev.livingadventurers.entity.AdventurerEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Floating crystal that feeds the keeper's shield. Only players and adventurers can break it. */
public class WardCrystal extends EndCrystal {
    private float health = 60.0F;
    private int power = 1;
    private int cooldown = 60;
    private UUID owner;

    public WardCrystal(EntityType<? extends WardCrystal> type, Level level) {
        super(type, level);
        setShowBottom(false);
    }

    void setup(UUID owner, int power) {
        this.owner = owner;
        this.power = power;
        this.health = 2.0F * (22.0F + 8.0F * power);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isRemoved() || isInvulnerableTo(source)) return false;
        Entity cause = source.getEntity();
        if (!(cause instanceof Player) && !(cause instanceof AdventurerEntity)) return false;
        if (level() instanceof ServerLevel level) {
            health -= amount;
            level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.0, getZ(), 8, 0.4, 0.4, 0.4, 0.05);
            level.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.5F, 0.7F);
            if (health <= 0.0F) {
                level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1.0, getZ(), 3, 0.5, 0.5, 0.5, 0.0);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.0, getZ(), 30, 0.6, 0.6, 0.6, 0.1);
                level.playSound(null, blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.0F, 0.6F);
                discard();
            }
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (tickCount % 40 == 0 && (owner == null || !(level.getEntity(owner) instanceof KeeperEntity keeper) || !keeper.isAlive())) {
            discard();
            return;
        }
        if (--cooldown > 0) return;
        cooldown = 90 - power * 10 + random.nextInt(30);
        ServerPlayer target = null;
        double best = 20.0 * 20.0;
        for (ServerPlayer player : level.players()) {
            double d = player.distanceToSqr(this);
            if (d < best && !player.isCreative() && !player.isSpectator() && sees(level, player)) {
                best = d;
                target = player;
            }
        }
        if (target == null) return;
        Vec3 from = position().add(0.0, 1.0, 0.0);
        Vec3 to = target.position().add(0.0, 1.0, 0.0);
        for (int i = 0; i <= 16; i++) {
            Vec3 p = from.lerp(to, i / 16.0);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        target.hurt(damageSources().magic(), 3.0F + 1.5F * power);
        level.playSound(null, blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.0F, 1.4F);
    }

    private boolean sees(ServerLevel level, Player player) {
        Vec3 from = position().add(0.0, 1.0, 0.0);
        Vec3 to = player.getEyePosition();
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Health", health);
        tag.putInt("Power", power);
        if (owner != null) tag.putUUID("Owner", owner);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Health")) health = tag.getFloat("Health");
        power = Math.max(1, tag.getInt("Power"));
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
    }
}
