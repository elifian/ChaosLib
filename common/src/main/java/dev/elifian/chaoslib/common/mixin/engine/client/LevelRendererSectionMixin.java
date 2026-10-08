package dev.elifian.chaoslib.common.mixin.engine.client;

import dev.elifian.chaoslib.common.engine.hook.LevelRendererHooks;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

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
