package dev.elifian.chaoslib.common.engine.animation;

import dev.elifian.chaoslib.common.api.animatable.ChaosAnimated;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimatableManager;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ChaosAnimationRuntimeTest {
    private final AtomicInteger registrations = new AtomicInteger();
    private final Function<Owner, @Nullable ChaosAnimated<?>> factory = owner -> new ChaosAnimated<>(owner, (animated, controllers) -> this.registrations.incrementAndGet());

    @Test
    void ownAnimatableWinsOverRegistration() {
        OwnAnimatable owner = new OwnAnimatable();
        assertSame(owner, ChaosAnimationRuntime.resolve(owner, this.factory));
        assertNull(owner.chaoslib$animated());
    }

    @Test
    void ownerWithoutRegistrationStaysUnanimated() {
        Owner owner = new Owner();
        assertNull(ChaosAnimationRuntime.resolve(owner, null));
        assertNull(owner.chaoslib$animated());
    }

    @Test
    void eachInstanceKeepsItsOwnControllers() {
        Owner first = new Owner();
        Owner second = new Owner();
        GeoAnimatable firstAnimated = ChaosAnimationRuntime.resolve(first, this.factory);
        GeoAnimatable secondAnimated = ChaosAnimationRuntime.resolve(second, this.factory);
        assertSame(firstAnimated, ChaosAnimationRuntime.resolve(first, this.factory));
        assertNotSame(firstAnimated, secondAnimated);
        assertSame(first, ((ChaosAnimated<?>) firstAnimated).owner());
        AnimatableManager<?> firstManager = firstAnimated.getAnimatableInstanceCache().getManager();
        assertSame(firstManager, firstAnimated.getAnimatableInstanceCache().getManager());
        assertNotSame(firstManager, secondAnimated.getAnimatableInstanceCache().getManager());
        assertEquals(2, this.registrations.get());
    }

    @Test
    void unloadDropsControllers() {
        Owner owner = new Owner();
        GeoAnimatable before = ChaosAnimationRuntime.resolve(owner, this.factory);
        ChaosAnimationRuntime.release(owner);
        assertNull(owner.chaoslib$animated());
        assertNotSame(before, ChaosAnimationRuntime.resolve(owner, this.factory));
    }

    private static class Owner implements ChaosAnimatedHolder {
        private @Nullable ChaosAnimated<?> animated;

        @Override
        public @Nullable ChaosAnimated<?> chaoslib$animated() {
            return this.animated;
        }

        @Override
        public void chaoslib$setAnimated(@Nullable ChaosAnimated<?> animated) {
            this.animated = animated;
        }
    }

    private static final class OwnAnimatable extends Owner implements GeoAnimatable {
        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        }
    }
}
