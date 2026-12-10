package dev.livingadventurers.entity;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Every hostile mob attacks adventurers on sight. */
public final class HostilityHandler {
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob)
                || !(mob instanceof Enemy) || mob instanceof NeutralMob) return;
        mob.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(mob, AdventurerEntity.class, 10, true, false, e -> true));
    }

    private HostilityHandler() {}
}
