package dev.elifian.chaoslib.engine.render;

import dev.elifian.chaoslib.api.animation.RawAnimation;
import org.jetbrains.annotations.Nullable;

/** One logical animation decision shared by retained visuals and authoritative multipart hitboxes. */
public interface ChaosRenderPose {
    /** Controller animation used by gameplay/hitbox evaluation. */
    @Nullable
    RawAnimation animation();
    @Nullable
    String clipName();

    /** Playback multiplier; {@code 0} selects a fixed pose. */
    default float animationSpeed() {
        return 1.0f;
    }

    /**
     * Ticks to cross-fade the retained GPU mesh over when this pose's clip differs from the instance's
     * previous one, instead of jump-cutting. {@code 0} keeps the instant switch.
     */
    default int transitionTicks() {
        return 0;
    }
}
