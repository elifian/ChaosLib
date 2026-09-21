package dev.elifian.chaoslib.api.example.renderer;

import dev.elifian.chaoslib.api.animation.RawAnimation;
import dev.elifian.chaoslib.api.example.entity.AnimatedEntityExample;
import dev.elifian.chaoslib.api.example.model.AnimatedEntityModelExample;
import dev.elifian.chaoslib.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.engine.render.ChaosRenderPose;
import dev.elifian.chaoslib.engine.render.ChaosStatefulRetainedEntityRenderer;
import dev.elifian.chaoslib.engine.render.SimpleChaosRenderPose;

/**
 * Declarative retained renderer; entity logic supplies only its active flag.
 */
public final class AnimatedEntityRetainedRenderer
        extends ChaosStatefulRetainedEntityRenderer<AnimatedEntityExample, Boolean> {
    private static final ChaosRenderPose ACTIVE = pose("animation.example_animated_entity.active");
    private static final ChaosRenderPose IDLE = pose("animation.example_animated_entity.idle");

    @Override
    protected ChaosRetainedModel model() {
        return AnimatedEntityModelExample.INSTANCE;
    }

    @Override
    protected Boolean state(AnimatedEntityExample entity) {
        return entity.isActive();
    }

    @Override
    protected ChaosRenderPose pose(Boolean active) {
        return active ? ACTIVE : IDLE;
    }

    @Override
    protected boolean phaseByPosition() {
        return true;
    }

    private static ChaosRenderPose pose(String clip) {
        return new SimpleChaosRenderPose(RawAnimation.begin().thenLoop(clip), clip);
    }
}
