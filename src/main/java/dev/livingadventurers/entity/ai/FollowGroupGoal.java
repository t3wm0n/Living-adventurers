package dev.livingadventurers.entity.ai;

import dev.livingadventurers.entity.AdventurerEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.Comparator;
import java.util.EnumSet;

/** Wandering groups stay together by following the member with the lowest UUID. */
public class FollowGroupGoal extends Goal {
    private final AdventurerEntity self;
    private AdventurerEntity leader;
    private int searchDelay;

    public FollowGroupGoal(AdventurerEntity self) {
        this.self = self;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (self.hasHome() || self.getTarget() != null || self.data().groupId().isEmpty() || --searchDelay > 0) return false;
        searchDelay = 40;
        leader = self.level().getEntitiesOfClass(AdventurerEntity.class, self.getBoundingBox().inflate(48),
                        other -> other.isAlive() && self.sameGroup(other))
                .stream().min(Comparator.comparing(AdventurerEntity::getUUID)).orElse(null);
        return leader != null && leader.getUUID().compareTo(self.getUUID()) < 0 && self.distanceToSqr(leader) > 100;
    }

    @Override
    public boolean canContinueToUse() {
        return leader != null && leader.isAlive() && self.getTarget() == null
                && !self.getNavigation().isDone() && self.distanceToSqr(leader) > 25;
    }

    @Override
    public void start() {
        self.getNavigation().moveTo(leader, 0.85D);
    }
}
