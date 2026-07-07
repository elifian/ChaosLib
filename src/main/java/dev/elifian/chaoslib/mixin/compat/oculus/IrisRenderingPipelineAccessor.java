package dev.elifian.chaoslib.mixin.compat.oculus;

import dev.elifian.chaoslib.compat.oculus.access.IrisRenderingPipelineAccess;
import net.irisshaders.iris.gl.blending.AlphaTest;
import net.irisshaders.iris.gl.state.FogMode;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.irisshaders.iris.shaderpack.loading.ProgramId;
import net.irisshaders.iris.shaderpack.programs.ProgramSet;
import net.irisshaders.iris.shaderpack.programs.ProgramSource;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;

@SuppressWarnings("AddedMixinMembersNamePattern")
@Mixin(value = IrisRenderingPipeline.class, remap = false)
public abstract class IrisRenderingPipelineAccessor implements IrisRenderingPipelineAccess {
    @Unique
    private ProgramSet programSet;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void captureProgramSet(ProgramSet programSet, CallbackInfo ci) {
        this.programSet = programSet;
    }

    @Override
    public ProgramSet getProgramSet() {
        return this.programSet;
    }

    @Invoker("createShader")
    @Override
    public abstract ShaderProgram invokeCreateShaderInternal(
            String name,
            ProgramSource source,
            ProgramId programId,
            AlphaTest fallbackAlpha,
            VertexFormat vertexFormat,
            FogMode fogMode,
            boolean isIntensity,
            boolean isFullbright,
            boolean isGlint,
            boolean isText
    ) throws IOException;

    @Invoker("createShadowShader")
    @Override
    public abstract ShaderProgram invokeCreateShadowShaderInternal(
            String name,
            ProgramSource source,
            ProgramId programId,
            AlphaTest fallbackAlpha,
            VertexFormat vertexFormat,
            boolean isIntensity,
            boolean isFullbright,
            boolean isText
    ) throws IOException;
}
