package dev.livingadventurers.entity.ai;

import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.core.CombatStyle;
import dev.livingadventurers.entity.AdventurerEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.item.ShieldItem;

/** Closes in, raises the shield between swings, and leaps at the target on high ranks. */
public class WarriorCombatGoal extends MeleeAttackGoal {
    private final AdventurerEntity self;
    private int blockTicks;
    private int leapCooldown;

    public WarriorCombatGoal(AdventurerEntity self) {
        super(self, 1.1D, true);
        this.self = self;
    }

    @Override
    public boolean canUse() {
        return self.style().melee() && !self.isDrinking() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return self.style().melee() && !self.isDrinking() && super.canContinueToUse();
    }

    @Override
    public void tick() {
        super.tick();
        LivingEntity target = self.getTarget();
        if (target == null) return;
        double distance = self.distanceTo(target);
        if (blockTicks > 0) {
            if (--blockTicks == 0 || distance < 2.0D) {
                blockTicks = 0;
                self.stopUsingItem();
            }
        } else if (self.getOffhandItem().getItem() instanceof ShieldItem && distance > 2.5D && distance < 8.0D
                && self.getRandom().nextInt(60) < 2 + self.rank().ordinal()) {
            self.startUsingItem(InteractionHand.OFF_HAND);
            blockTicks = 20 + self.rank().ordinal() * 4;
        }
        if (leapCooldown > 0) leapCooldown--;
        else if ((self.rank().atLeast(AdventurerRank.A) || self.style() == CombatStyle.ASSASSIN) && self.onGround()
                && distance > 3.0D && distance < 7.0D) {
            var push = target.position().subtract(self.position()).normalize().scale(0.7D);
            self.setDeltaMovement(push.x, 0.4D, push.z);
            leapCooldown = self.style() == CombatStyle.ASSASSIN ? 40 : 80;
        }
    }

    @Override
    public void stop() {
        super.stop();
        blockTicks = 0;
        self.stopUsingItem();
    }
}
