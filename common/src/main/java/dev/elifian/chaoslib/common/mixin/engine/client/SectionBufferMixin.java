//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.engine.client;

import com.mojang.blaze3d.vertex.VertexBuffer;
import dev.elifian.chaoslib.common.engine.ChaosSectionTransforms;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//#if MC >= 1.21.1
//$$ import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
//#else
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
//#endif

//#if MC >= 1.21.1
//$$ @Mixin(SectionRenderDispatcher.RenderSection.class)
//#else
@Mixin(ChunkRenderDispatcher.RenderChunk.class)
//#endif
abstract class SectionBufferMixin {
    @Shadow
    public abstract BlockPos getOrigin();

    @Inject(method = "getBuffer", at = @At("RETURN"))
    private void chaoslib$trackSectionBuffer(RenderType renderType, CallbackInfoReturnable<VertexBuffer> info) {
        ChaosSectionTransforms.INSTANCE.onSectionBuffer(info.getReturnValue(), getOrigin());
    }
}
