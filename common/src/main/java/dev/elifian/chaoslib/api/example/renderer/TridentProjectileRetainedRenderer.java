package dev.elifian.chaoslib.api.example.renderer;

import dev.elifian.chaoslib.api.example.entity.TridentProjectileExample;
import dev.elifian.chaoslib.api.example.model.TridentProjectileModelExample;
import dev.elifian.chaoslib.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.engine.render.ChaosRenderPose;
import dev.elifian.chaoslib.engine.render.ChaosStatefulRetainedEntityRenderer;
import dev.elifian.chaoslib.engine.render.SimpleChaosRenderPose;

/**
 * Fixed-pose retained renderer for the projectile.
 */
public final class TridentProjectileRetainedRenderer
        extends ChaosStatefulRetainedEntityRenderer<TridentProjectileExample, Boolean> {
    private static final ChaosRenderPose FIXED = new SimpleChaosRenderPose(null, null);

    @Override
    protected ChaosRetainedModel model() {
        return TridentProjectileModelExample.INSTANCE;
    }

    @Override
    protected Boolean state(TridentProjectileExample entity) {
        return Boolean.TRUE;
    }

    @Override
    protected ChaosRenderPose pose(Boolean ignored) {
        return FIXED;
    }
}
