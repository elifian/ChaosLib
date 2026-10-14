package dev.elifian.chaoslib.common.mixin.render.client;

import com.mojang.blaze3d.platform.GlUtil;
import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkBackend;
import java.util.List;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DebugScreenOverlay.class)
abstract class DebugScreenOverlayMixin {
    @Inject(method = "getSystemInformation", at = @At("RETURN"))
    private void addGraphicsApi(CallbackInfoReturnable<List<String>> info) {
        List<String> lines = info.getReturnValue();
        int glVersion = lines.indexOf(GlUtil.getOpenGLVersion());
        lines.add(glVersion < 0 ? lines.size() : glVersion + 1, ChaosVkBackend.describe());
    }
}
