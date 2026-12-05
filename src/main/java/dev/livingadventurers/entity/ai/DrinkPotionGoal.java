package dev.livingadventurers.entity.ai;

import dev.livingadventurers.entity.AdventurerEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/** A rank and above drink healing potions when badly hurt. */
public class DrinkPotionGoal extends Goal {
    private static final int DRINK_TIME = 32;
    private final AdventurerEntity self;
    private int ticks;

    public DrinkPotionGoal(AdventurerEntity self) {
        this.self = self;
    }

    @Override
    public boolean canUse() {
        return self.canDrinkPotion();
    }

    @Override
    public boolean canContinueToUse() {
        return ticks > 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        ticks = DRINK_TIME;
        self.stopUsingItem();
        self.setDrinking(true);
    }

    @Override
    public void tick() {
        ticks--;
        if (ticks % 6 == 0) self.drinkEffects();
        if (ticks == 0) self.finishDrinking();
    }

    @Override
    public void stop() {
        ticks = 0;
        self.setDrinking(false);
    }
}
