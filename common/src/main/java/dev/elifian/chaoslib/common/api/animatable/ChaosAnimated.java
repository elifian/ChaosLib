package dev.elifian.chaoslib.common.api.animatable;

import dev.elifian.chaoslib.common.animatable.cache.AnimatableInstanceCache;
import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.animation.AnimatableManager;
import dev.elifian.chaoslib.common.api.animation.ChaosAnimationProvider;
import dev.elifian.chaoslib.common.api.animation.ChaosAnimations;
import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Animatable of one entity or block entity whose class does not implement {@link GeoAnimatable}, made by
 * {@link ChaosAnimations} from the registered {@link ChaosAnimationProvider}. It lives on its owner, so controllers and
 * their state last exactly as long as the instance and are dropped when it is removed or unloaded. Geo models of such
 * owners are written for {@code ChaosAnimated<Owner>}.
 */
@ChaosApi.Since("3.1.0")
public final class ChaosAnimated<O> implements GeoAnimatable {
    private final O owner;
    private final ChaosAnimationProvider<O> provider;
    private final AnimatableInstanceCache cache = new AnimatableInstanceCache(this);

    /** Made by {@link ChaosAnimations}; mods read it through {@link ChaosAnimations#of}. */
    public ChaosAnimated(O owner, ChaosAnimationProvider<O> provider) {
        this.owner = owner;
        this.provider = provider;
    }

    public O owner() {
        return this.owner;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        this.provider.registerControllers(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    /** The entity's tick count, or the level's chaos clock for a block entity, like own animatables of either kind. */
    @Override
    public double getTick() {
        if (this.owner instanceof Entity entity) return entity.tickCount;
        if (this.owner instanceof BlockEntity blockEntity && blockEntity.getLevel() != null) return ChaosTicks.of(blockEntity.getLevel());
        return 0.0d;
    }
}
