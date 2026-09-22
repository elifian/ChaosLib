package dev.elifian.chaoslib.mixin.engine.client;

import dev.elifian.chaoslib.engine.hook.LevelRendererHooks;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Feeds Minecraft's own section invalidation into the retained engine index.
 *
 * <p>This is the entire world-change hook the engine needs: block edits, chunk loads and relights all funnel
 * through {@code setSectionDirty}, so retained blocks stay in sync without a block entity, a ticker or a
 * per-block listener.
 */
@Mixin(LevelRenderer.class)
abstract class LevelRendererSectionMixin {
    @Inject(method = "setSectionDirty(IIIZ)V", at = @At("HEAD"))
    private void chaoslib$markEngineSectionDirty(int sectionX, int sectionY, int sectionZ,
            boolean reRenderOnMainThread, CallbackInfo info) {
        LevelRendererHooks.markEngineSectionDirty(sectionX, sectionY, sectionZ);
    }

    @Inject(method = "allChanged", at = @At("RETURN"))
    private void chaoslib$invalidateEngine(CallbackInfo info) {
        LevelRendererHooks.invalidateEngine();
    }
}
