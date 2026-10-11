package dev.elifian.chaoslib.common.api.example.renderer;

import dev.elifian.chaoslib.common.api.example.entity.TridentProjectileExample;
import dev.elifian.chaoslib.common.api.example.model.TridentProjectileModelExample;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.common.engine.render.ChaosRenderPose;
import dev.elifian.chaoslib.common.engine.render.ChaosStatefulRetainedEntityRenderer;
import dev.elifian.chaoslib.common.engine.render.SimpleChaosRenderPose;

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
