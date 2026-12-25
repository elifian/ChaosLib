package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import org.jetbrains.annotations.Nullable;

/**
 * Mixed into every block entity: the residual of the engine's live instance of it, null without one, so its usual
 * renderer learns in one field read what the engine already draws. Render thread only.
 */
public interface ChaosBlockEntityLiveVisual {
    ChaosBlockEntityVisual.@Nullable Residual chaoslib$liveResidual();

    void chaoslib$setLiveResidual(ChaosBlockEntityVisual.@Nullable Residual residual);
}
