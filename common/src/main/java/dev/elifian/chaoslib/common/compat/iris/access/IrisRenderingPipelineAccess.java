package dev.elifian.chaoslib.common.compat.iris.access;

import net.irisshaders.iris.gl.blending.AlphaTest;
import net.irisshaders.iris.gl.state.FogMode;
import net.irisshaders.iris.shaderpack.loading.ProgramId;
import net.irisshaders.iris.shaderpack.programs.ProgramSet;
import net.irisshaders.iris.shaderpack.programs.ProgramSource;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.ShaderInstance;

import java.io.IOException;

//#if MC < 1.21.1
//$$ /** Mixin-provided access shared by Iris and Oculus. */
//#endif
@Deprecated
public interface IrisRenderingPipelineAccess {
    ProgramSet chaoslib$getProgramSet();

    void chaoslib$bindDefaultFramebuffer();

    void chaoslib$restoreFramebuffer();

    ShaderInstance chaoslib$createShader(
            String name,
            ProgramSource source,
            ProgramId programId,
            AlphaTest fallbackAlpha,
            VertexFormat vertexFormat,
            FogMode fogMode,
            boolean isIntensity,
            boolean isFullbright,
            boolean isGlint,
//#if MC >= 1.21.1
            boolean isText,
            boolean isIeCompat
//#else
            //$$ boolean isText
//#endif
    ) throws IOException;

    ShaderInstance chaoslib$createShadowShader(
            String name,
            ProgramSource source,
            ProgramId programId,
            AlphaTest fallbackAlpha,
            VertexFormat vertexFormat,
            boolean isIntensity,
            boolean isFullbright,
//#if MC >= 1.21.1
            boolean isText,
            boolean isIeCompat
//#else
            //$$ boolean isText
//#endif
    ) throws IOException;
}
