package dev.elifian.chaoslib.neoforge;

//#if MC < 26.3
//$$ import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;
//#endif
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageDispatcher;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageListener;
import dev.elifian.chaoslib.common.platform.services.RenderEventHelper;
//#if MC < 26.3
//$$ import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
//$$ import net.neoforged.neoforge.common.NeoForge;
//$$ import org.jetbrains.annotations.Nullable;
//#endif

public final class NeoForgeRenderEventHelper implements RenderEventHelper {
//#if MC < 26.3
    //$$ private static boolean hooked;
//$$
//#endif
    @Override
    public void registerWorldRenderStageListener(ChaosWorldRenderStageListener listener) {
        ChaosWorldRenderStageDispatcher.addListener(listener);
//#if MC < 26.3
        //$$ hook();
//#endif
    }
//#if MC < 26.3
//$$
    //$$ private static void hook() {
        //$$ if (hooked) return;
//$$
        //$$ hooked = true;
        //$$ NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, event -> {
            //$$ ChaosWorldRenderStage stage = translate(event.getStage());
            //$$ if (stage == null) return;
//$$
            //$$ ChaosWorldRenderStageDispatcher.dispatch(stage, event.getProjectionMatrix(), event.getModelViewMatrix(), event.getPoseStack(), event.getCamera(), event.getFrustum(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        //$$ });
    //$$ }
//$$
    //$$ @Nullable
    //$$ private static ChaosWorldRenderStage translate(RenderLevelStageEvent.Stage stage) {
        //$$ if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) return ChaosWorldRenderStage.AFTER_SKY;
        //$$ if (stage == RenderLevelStageEvent.Stage.AFTER_ENTITIES) return ChaosWorldRenderStage.AFTER_ENTITIES;
        //$$ if (stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            //$$ return ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES;
        //$$ }
        //$$ if (stage == RenderLevelStageEvent.Stage.AFTER_LEVEL) return ChaosWorldRenderStage.AFTER_LEVEL;
//$$
        //$$ return null;
    //$$ }
//#endif
}
