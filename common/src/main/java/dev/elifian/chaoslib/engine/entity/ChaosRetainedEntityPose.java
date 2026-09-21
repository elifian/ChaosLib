package dev.elifian.chaoslib.engine.entity;

import dev.elifian.chaoslib.api.animation.RawAnimation;
import dev.elifian.chaoslib.engine.render.ChaosRenderPose;

/**
 * Compatibility specialization for entity poses. The pose contains animation identity only; model,
 * texture, materials, bounds and passes belong to the registered population renderer.
 */
public interface ChaosRetainedEntityPose extends ChaosRenderPose {
    /** The controller animation used by gameplay and multipart hitboxes. */
    RawAnimation clip();

    @Override
    default RawAnimation animation() {
        return clip();
    }
}
