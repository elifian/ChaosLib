package dev.elifian.chaoslib.common.api.example.entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumSet;
import java.util.function.Consumer;

/**
 * Vanilla-style movement goal for a walker without vanilla navigation: while the mob has a target (chosen by the usual
 * {@code targetSelector}), it feeds that target's position to a walker controller, mirroring how MeleeAttackGoal feeds
 * the vanilla navigation. The example mobs wire the sink to a reactive controller or a surface navigation.
 */
public class WalkerChaseTargetGoal extends Goal {
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib");
    private static final boolean DEBUG = Boolean.getBoolean("chaoslib.gpu.debug");

    private final Mob mob;
    private final Consumer<@Nullable Vec3> sink;

    public WalkerChaseTargetGoal(Mob mob, Consumer<@Nullable Vec3> sink) {
        this.mob = mob;
        this.sink = sink;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (DEBUG && this.mob.tickCount % 40 == 0) {
            LivingEntity t = this.mob.getTarget();
            LOGGER.info("[walker-chase] target={} dist={}", t, t == null ? -1.0 : this.mob.distanceTo(t));
        }
        LivingEntity target = this.mob.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse();
    }

    @Override
    public void tick() {
        LivingEntity target = this.mob.getTarget();
        if (target != null) {
            this.mob.getLookControl().setLookAt(target);
            this.sink.accept(target.position());
        }
    }

    @Override
    public void stop() {
        this.sink.accept(null);
    }
}
