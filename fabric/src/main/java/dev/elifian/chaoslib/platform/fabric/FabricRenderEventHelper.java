package dev.elifian.chaoslib.platform.fabric;

import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStageDispatcher;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStageListener;
import dev.elifian.chaoslib.platform.services.RenderEventHelper;

/**
 * Fabric has no per-stage render event; the stages are cut into renderLevel by a mixin, which feeds
 * the shared dispatcher directly.
 */
public final class FabricRenderEventHelper implements RenderEventHelper {
    @Override
    public void registerWorldRenderStageListener(ChaosWorldRenderStageListener listener) {
        ChaosWorldRenderStageDispatcher.addListener(listener);
    }
}
