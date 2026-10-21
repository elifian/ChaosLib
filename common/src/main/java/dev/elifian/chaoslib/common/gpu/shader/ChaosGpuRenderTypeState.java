//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.gpu.shader;

import com.mojang.renderpearl.api.pipeline.BlendEquation;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBlend;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuCompare;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;

@ClientOnly
public final class ChaosGpuRenderTypeState {
    private static final Map<RenderType, ChaosGpuRenderState> STATES = Collections.synchronizedMap(new IdentityHashMap<>());

    private ChaosGpuRenderTypeState() {
    }

    public static ChaosGpuRenderState of(RenderType renderType) {
        return STATES.computeIfAbsent(renderType, ChaosGpuRenderTypeState::create);
    }

    private static ChaosGpuRenderState create(RenderType renderType) {
        RenderPipeline pipeline = renderType.pipeline();
        ChaosGpuRenderState state = ChaosGpuRenderState.create().cullMode(pipeline.isCull() ? ChaosGpuRenderState.CullMode.BACK : ChaosGpuRenderState.CullMode.NONE);
        DepthStencilState depth = pipeline.getDepthStencilState();
        if (depth == null) {
            state.depthTest(ChaosGpuCompare.ALWAYS).depthWrite(false);
        } else {
            state.depthTest(compare(depth.depthTest())).depthWrite(depth.writeDepth()).polygonOffset(depth.depthBiasScaleFactor(), depth.depthBiasConstant());
        }
        ColorTargetState color = pipeline.getColorTargetStates().get(0);
        if (color == null) return state.blend(ChaosGpuBlend.OFF);
        return state.blend(color.blendFunction().map(ChaosGpuRenderTypeState::blend).orElse(ChaosGpuBlend.OFF)).colorWrite(color.writeMask() != ColorTargetState.WRITE_NONE);
    }

    private static ChaosGpuBlend blend(BlendFunction function) {
        BlendEquation color = function.color();
        BlendEquation alpha = function.alpha();
        return new ChaosGpuBlend(factor(color.sourceFactor()), factor(color.destFactor()), factor(alpha.sourceFactor()), factor(alpha.destFactor()));
    }

    private static ChaosGpuBlend.Factor factor(BlendFactor factor) {
        return ChaosGpuBlend.Factor.valueOf(factor.name());
    }

    private static ChaosGpuCompare compare(CompareOp operation) {
        return switch (operation) {
            case ALWAYS_PASS -> ChaosGpuCompare.ALWAYS;
            case LESS_THAN -> ChaosGpuCompare.GREATER;
            case LESS_THAN_OR_EQUAL -> ChaosGpuCompare.GREATER_EQUAL;
            case EQUAL -> ChaosGpuCompare.EQUAL;
            case NOT_EQUAL -> ChaosGpuCompare.NOT_EQUAL;
            case GREATER_THAN_OR_EQUAL -> ChaosGpuCompare.LESS_EQUAL;
            case GREATER_THAN -> ChaosGpuCompare.LESS;
            case NEVER_PASS -> ChaosGpuCompare.NEVER;
        };
    }
}
