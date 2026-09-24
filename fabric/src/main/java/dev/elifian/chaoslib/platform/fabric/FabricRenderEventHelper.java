package dev.elifian.chaoslib.platform.fabric;

import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStageDispatcher;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStageListener;
import dev.elifian.chaoslib.platform.services.RenderEventHelper;

public final class FabricRenderEventHelper implements RenderEventHelper {
    @Override
    public void registerWorldRenderStageListener(ChaosWorldRenderStageListener listener) {
        ChaosWorldRenderStageDispatcher.addListener(listener);
    }
}
