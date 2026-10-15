package dev.elifian.chaoslib.neoforge;

import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageDispatcher;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageListener;
import dev.elifian.chaoslib.common.platform.services.RenderEventHelper;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

public final class NeoForgeRenderEventHelper implements RenderEventHelper {
    private static boolean hooked;

    @Override
    public void registerWorldRenderStageListener(ChaosWorldRenderStageListener listener) {
        ChaosWorldRenderStageDispatcher.addListener(listener);
        hook();
    }

    private static void hook() {
        if (hooked) {
            return;
        }

        hooked = true;
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, event -> {
            ChaosWorldRenderStage stage = translate(event.getStage());
            if (stage == null) {
                return;
            }

            ChaosWorldRenderStageDispatcher.dispatch(
                    stage,
                    event.getProjectionMatrix(),
                    event.getModelViewMatrix(),
                    event.getPoseStack(),
                    event.getCamera(),
                    event.getFrustum(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false)
            );
        });
    }

    @Nullable
    private static ChaosWorldRenderStage translate(RenderLevelStageEvent.Stage stage) {
        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) {
            return ChaosWorldRenderStage.AFTER_SKY;
        }
        if (stage == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return ChaosWorldRenderStage.AFTER_ENTITIES;
        }
        if (stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            return ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES;
        }
        if (stage == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return ChaosWorldRenderStage.AFTER_LEVEL;
        }

        return null;
    }
}
