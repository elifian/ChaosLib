package dev.elifian.chaoslib.compat.oculus.access;

import net.irisshaders.iris.gl.blending.AlphaTest;
import net.irisshaders.iris.gl.state.FogMode;
import net.irisshaders.iris.shaderpack.loading.ProgramId;
import net.irisshaders.iris.shaderpack.programs.ProgramSet;
import net.irisshaders.iris.shaderpack.programs.ProgramSource;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormat;

import java.io.IOException;

public interface IrisRenderingPipelineAccess {
    ProgramSet getProgramSet();

    ShaderProgram invokeCreateShaderInternal(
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

    ShaderProgram invokeCreateShadowShaderInternal(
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
