package dev.elifian.chaoslib.common.mixin.render.block;

import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityVisuals;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#if MC >= 1.21.1
//$$ import net.minecraft.client.renderer.chunk.SectionCompiler;
//#endif

/** Block entities the engine draws whole never enter the section's renderer list, so a frame never visits them. */
//#if MC >= 1.21.1
//$$ @Mixin(SectionCompiler.class)
//#else
@Mixin(targets = "net.minecraft.client.renderer.chunk.ChunkRenderDispatcher$RenderChunk$RebuildTask")
//#endif
abstract class SectionCompilerMixin {
    // The results type is package-private on 1.20.1.
    @Inject(method = "handleBlockEntity", at = @At("HEAD"), cancellable = true)
    private void chaoslib$leaveEngineBlockEntities(@Coerce Object results, BlockEntity blockEntity, CallbackInfo info) {
        if (ChaosBlockEntityVisuals.replacesRenderer(blockEntity)) info.cancel();
    }
}
