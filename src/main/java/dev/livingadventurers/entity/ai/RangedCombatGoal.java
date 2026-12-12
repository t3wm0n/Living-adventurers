package dev.livingadventurers.entity.ai;

import dev.livingadventurers.core.CombatStyle;
import dev.livingadventurers.entity.AdventurerEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Shared by archers and mages: keep distance, kite when crowded, attack on a cooldown. */
public class RangedCombatGoal extends Goal {
    private static final double TOO_CLOSE = 7.0D;
    private static final double TOO_FAR = 15.0D;

    private final AdventurerEntity self;
    private final CombatStyle style;
    private int cooldown = 20;
    private boolean strafeLeft;

    public RangedCombatGoal(AdventurerEntity self, CombatStyle style) {
        this.self = self;
        this.style = style;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = self.getTarget();
        return self.style() == style && !self.isDrinking() && !dev.livingadventurers.compat.mrpg.MobSpells.isCasting(self)
                && target != null && target.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        self.setAggressive(true);
    }

    @Override
    public void stop() {
        self.setAggressive(false);
        self.stopUsingItem();
        self.getNavigation().stop();
    }

    @Override
    public void tick() {
        LivingEntity target = self.getTarget();
        if (target == null) return;
        double distance = self.distanceTo(target);
        boolean sees = self.getSensing().hasLineOfSight(target);
        self.getLookControl().setLookAt(target, 30.0F, 30.0F);

        if (!sees || distance > TOO_FAR) {
            self.getNavigation().moveTo(target, 1.05D);
        } else if (distance < TOO_CLOSE) {
            if (self.getNavigation().isDone()) {
                Vec3 away = DefaultRandomPos.getPosAway(self, 12, 5, target.position());
                if (away != null) self.getNavigation().moveTo(away.x, away.y, away.z, 1.25D);
            }
        } else {
            self.getNavigation().stop();
            if (self.getRandom().nextInt(40) == 0) strafeLeft = !strafeLeft;
            self.getMoveControl().strafe(0.0F, strafeLeft ? 0.4F : -0.4F);
            self.lookAt(target, 30.0F, 30.0F);
        }

        if (cooldown > 0) {
            cooldown--;
            if (style == CombatStyle.ARCHER && cooldown == 15 && sees) self.startUsingItem(InteractionHand.MAIN_HAND);
        } else if (sees && distance < 24.0D) {
            self.performRangedAttack(target, 1.0F);
            self.stopUsingItem();
            cooldown = Math.max(18, (style.caster() ? 60 : 45) - self.rank().ordinal() * 4);
        }
    }
}
