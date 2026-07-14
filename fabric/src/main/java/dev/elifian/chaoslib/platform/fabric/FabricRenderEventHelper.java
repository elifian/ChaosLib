package dev.elifian.chaoslib.platform.fabric;

import dev.elifian.chaoslib.platform.render.ChaosWorldRenderContext;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStage;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStageListener;
import dev.elifian.chaoslib.platform.services.RenderEventHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * Fabric has no per-stage render event, so both ChaosLib stages are driven off
 * {@code WorldRenderEvents}: entities are done by BEFORE_BLOCK_OUTLINE, and block entities
 * by the time BEFORE_DEBUG_RENDER fires.
 */
public final class FabricRenderEventHelper implements RenderEventHelper {
    private static final List<ChaosWorldRenderStageListener> LISTENERS = new ArrayList<>();
    private static boolean hooked;

    @Override
    public void registerWorldRenderStageListener(ChaosWorldRenderStageListener listener) {
        LISTENERS.add(listener);
        hook();
    }

    private static void hook() {
        if (hooked) {
            return;
        }

        hooked = true;
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, hitResult) -> {
            dispatch(ChaosWorldRenderStage.AFTER_ENTITIES, context);
            return true;
        });
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(context ->
                dispatch(ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES, context));
    }

    private static void dispatch(ChaosWorldRenderStage stage, net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext context) {
        ChaosWorldRenderContext chaosContext = new ChaosWorldRenderContext(
                stage,
                context.projectionMatrix(),
                context.matrixStack(),
                context.camera(),
                context.frustum(),
                context.tickCounter().getGameTimeDeltaPartialTick(false)
        );

        for (ChaosWorldRenderStageListener listener : LISTENERS) {
            listener.onWorldRenderStage(chaosContext);
        }
    }
}
