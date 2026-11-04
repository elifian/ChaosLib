package dev.elifian.chaoslib.common.mixin.engine.client;

import dev.elifian.chaoslib.common.engine.hook.LevelRendererHooks;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.extract.LevelExtractor;
//#else
import net.minecraft.client.renderer.LevelRenderer;
//#endif

//#if MC >= 26.3
//$$ @Mixin(LevelExtractor.class)
//#else
@Mixin(LevelRenderer.class)
//#endif
abstract class LevelRendererSectionMixin {
    @Inject(method = "setSectionDirty(IIIZ)V", at = @At("HEAD"))
    private void chaoslib$markEngineSectionDirty(int sectionX, int sectionY, int sectionZ, boolean reRenderOnMainThread, CallbackInfo info) {
        LevelRendererHooks.markEngineSectionDirty(sectionX, sectionY, sectionZ);
    }

    @Inject(method = "allChanged", at = @At("RETURN"))
    private void chaoslib$invalidateEngine(CallbackInfo info) {
        LevelRendererHooks.invalidateEngine();
    }

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void chaoslib$leaveLevel(@Nullable ClientLevel level, CallbackInfo info) {
        if (level == null) LevelRendererHooks.leaveLevel();
    }
}
