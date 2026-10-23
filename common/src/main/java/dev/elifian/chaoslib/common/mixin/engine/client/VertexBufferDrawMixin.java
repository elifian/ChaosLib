//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.engine.client;

import com.mojang.blaze3d.vertex.VertexBuffer;
import dev.elifian.chaoslib.common.engine.ChaosSectionTransforms;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VertexBuffer.class)
abstract class VertexBufferDrawMixin {
    @Inject(method = "draw()V", at = @At("HEAD"))
    private void chaoslib$captureSectionTransform(CallbackInfo info) {
        ChaosSectionTransforms.INSTANCE.onDraw((VertexBuffer) (Object) this);
    }
}
