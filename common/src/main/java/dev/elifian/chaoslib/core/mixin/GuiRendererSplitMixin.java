//#file-if MC >= 26.3
package dev.elifian.chaoslib.core.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.elifian.chaoslib.core.gui.ChaosGuiSplits;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.function.Supplier;

@Mixin(GuiRenderer.class)
abstract class GuiRendererSplitMixin {
    @Shadow @Final private List<?> draws;
    @Shadow private StagedVertexBuffer.Draw previousDraw;

    @Shadow
    protected abstract void executeDrawRange(Supplier<String> label, RenderTarget mainRenderTarget, GpuBufferSlice dynamicTransforms, int startIndex, int endIndex);

    @Inject(method = "prepare", at = @At("HEAD"))
    private void beginGuiSplitFrame(CallbackInfo info) {
        ChaosGuiSplits.beginFrame();
    }

    @Inject(method = "addElementToMesh", at = @At("HEAD"), cancellable = true)
    private void captureGuiSplit(GuiElementRenderState elementState, CallbackInfo info) {
        if (ChaosGuiSplits.captureSplit(elementState, this.draws.size())) {
            this.previousDraw = null;
            info.cancel();
        }
    }

    @Inject(method = "executeDrawRange", at = @At("HEAD"), cancellable = true)
    private void runGuiSplits(Supplier<String> label, RenderTarget mainRenderTarget, GpuBufferSlice dynamicTransforms, int startIndex, int endIndex, CallbackInfo info) {
        int split = ChaosGuiSplits.nextSplit(endIndex);
        if (split < 0) return;

        info.cancel();
        int cursor = startIndex;
        while (split >= 0) {
            int boundary = Math.max(split, cursor);
            if (boundary > cursor) this.executeDrawRange(label, mainRenderTarget, dynamicTransforms, cursor, boundary);
            cursor = boundary;
            ChaosGuiSplits.runSplits(split);
            split = ChaosGuiSplits.nextSplit(endIndex);
        }
        if (endIndex > cursor) this.executeDrawRange(label, mainRenderTarget, dynamicTransforms, cursor, endIndex);
    }

    @Inject(method = "draw", at = @At("RETURN"))
    private void runTrailingGuiSplits(CallbackInfo info) {
        ChaosGuiSplits.runRemainingSplits();
    }
}
