package dev.elifian.chaoslib.common.api.example.entity;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

/**
 * Targets the nearest player in range regardless of game mode, so the example walkers keep chasing even a creative
 * player. Unlike NearestAttackableTargetGoal it does not require the player be attackable; it only picks a target for
 * the movement goals to follow.
 */
public class NearestPlayerTargetGoal extends Goal {
    private final Mob mob;
    private final double range;

    public NearestPlayerTargetGoal(Mob mob, double range) {
        this.mob = mob;
        this.range = range;
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    private Player nearest() {
        Player player = this.mob.level().getNearestPlayer(this.mob, this.range);
        return player != null && player.isAlive() && !player.isSpectator() ? player : null;
    }

    @Override
    public boolean canUse() {
        return this.nearest() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return this.mob.getTarget() != null && this.mob.getTarget().isAlive()
                && this.mob.distanceTo(this.mob.getTarget()) <= this.range * 1.5d;
    }

    @Override
    public void start() {
        this.mob.setTarget(this.nearest());
    }

    @Override
    public void tick() {
        Player player = this.nearest();
        if (player != null) this.mob.setTarget(player);
    }

    @Override
    public void stop() {
        this.mob.setTarget(null);
    }
}
