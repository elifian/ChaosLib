package dev.elifian.chaoslib.forge;

import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageDispatcher;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageListener;
import dev.elifian.chaoslib.common.platform.services.RenderEventHelper;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import org.jetbrains.annotations.Nullable;

public final class ForgeRenderEventHelper implements RenderEventHelper {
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
        MinecraftForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> {
            ChaosWorldRenderStage stage = translate(event.getStage());
            if (stage == null) {
                return;
            }

            ChaosWorldRenderStageDispatcher.dispatch(
                    stage,
                    event.getProjectionMatrix(),
                    event.getPoseStack().last().pose(),
                    event.getPoseStack(),
                    event.getCamera(),
                    event.getFrustum(),
                    event.getPartialTick()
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
