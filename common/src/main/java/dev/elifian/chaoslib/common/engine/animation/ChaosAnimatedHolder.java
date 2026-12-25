package dev.elifian.chaoslib.common.engine.animation;

import dev.elifian.chaoslib.common.api.animatable.ChaosAnimated;
import org.jetbrains.annotations.Nullable;

/**
 * Slot every Entity and BlockEntity gets by mixin for its {@link ChaosAnimated}. Written only by the thread that owns
 * the instance (its level's thread), so it needs no lock; the slot dies with the instance.
 */
public interface ChaosAnimatedHolder {
    @Nullable ChaosAnimated<?> chaoslib$animated();

    void chaoslib$setAnimated(@Nullable ChaosAnimated<?> animated);
}
