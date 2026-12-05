package dev.livingadventurers.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** SS/SSS fight: three health phases plus an enrage below 15%. */
public class BossController {
    private final AdventurerEntity self;
    private final ServerBossEvent bar = new ServerBossEvent(Component.empty(),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_6);
    private int phase = 1;
    private boolean enraged;
    private int abilityCooldown = 100;

    BossController(AdventurerEntity self) {
        this.self = self;
    }

    void tick(ServerLevel level) {
        float ratio = self.getHealth() / self.getMaxHealth();
        bar.setName(self.getDisplayName());
        bar.setProgress(Math.max(0.0F, Math.min(1.0F, ratio)));
        // The bar only shows while fighting.
        bar.setVisible(self.getTarget() != null || ratio < 1.0F);

        int newPhase = ratio > 0.66F ? 1 : ratio > 0.33F ? 2 : 3;
        if (newPhase > phase) {
            announce(level, Component.translatable("boss.livingadventurers.phase", newPhase));
            shockwave(level, 7.0D, 4.0F);
        }
        phase = newPhase;
        boolean nowEnraged = ratio < 0.15F;
        if (nowEnraged && !enraged) announce(level, Component.translatable("boss.livingadventurers.enrage"));
        enraged = nowEnraged;

        bar.setColor(enraged || phase == 3 ? BossEvent.BossBarColor.RED
                : phase == 2 ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.YELLOW);

        if (enraged && self.tickCount % 20 == 0) {
            self.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 1));
            self.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1));
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, self.getX(), self.getY() + 2.0, self.getZ(), 5, 0.4, 0.3, 0.4, 0);
        }

        LivingEntity target = self.getTarget();
        if (target == null || --abilityCooldown > 0) return;
        abilityCooldown = enraged ? 60 : phase == 3 ? 90 : 130;
        double distance = self.distanceTo(target);
        if (phase >= 2 && distance < 5.0D) {
            shockwave(level, 5.5D, 5.0F);
        } else if (phase >= 3 && distance < 24.0D && self.onGround()) {
            var push = target.position().subtract(self.position()).normalize().scale(1.4D);
            self.setDeltaMovement(push.x, 0.55D, push.z);
            self.playSound(SoundEvents.RAVAGER_ROAR, 1.0F, 1.2F);
        } else if (distance < 24.0D && self.getSensing().hasLineOfSight(target)) {
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), self);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), self);
            level.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY() + 1.0, target.getZ(), 20, 0.4, 0.6, 0.4, 0.02);
        }
    }

    private void announce(ServerLevel level, Component message) {
        bar.getPlayers().forEach(p -> p.displayClientMessage(message, true));
        self.playSound(SoundEvents.RAVAGER_ROAR, 1.5F, 0.8F);
    }

    private void shockwave(ServerLevel level, double radius, float damage) {
        level.sendParticles(ParticleTypes.EXPLOSION, self.getX(), self.getY() + 0.5, self.getZ(), 6, 1.5, 0.2, 1.5, 0);
        for (Player player : level.getEntitiesOfClass(Player.class, self.getBoundingBox().inflate(radius),
                p -> !p.isCreative() && !p.isSpectator())) {
            player.hurt(self.damageSources().mobAttack(self), damage + self.rank().ordinal());
            player.knockback(1.2D, self.getX() - player.getX(), self.getZ() - player.getZ());
            player.hurtMarked = true;
        }
    }

    void addViewer(ServerPlayer player) {
        bar.addPlayer(player);
    }

    void removeViewer(ServerPlayer player) {
        bar.removePlayer(player);
    }

    void discard() {
        bar.removeAllPlayers();
    }
}
