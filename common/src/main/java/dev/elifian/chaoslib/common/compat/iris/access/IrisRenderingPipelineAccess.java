//#file-if MC < 26.3
package dev.elifian.chaoslib.common.compat.iris.access;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.irisshaders.iris.gl.blending.AlphaTest;
import net.irisshaders.iris.gl.state.FogMode;
import net.irisshaders.iris.shaderpack.loading.ProgramId;
import net.irisshaders.iris.shaderpack.programs.ProgramSet;
import net.irisshaders.iris.shaderpack.programs.ProgramSource;
import net.minecraft.client.renderer.ShaderInstance;

import java.io.IOException;

@Deprecated
public interface IrisRenderingPipelineAccess {
    ProgramSet chaoslib$getProgramSet();

    void chaoslib$bindDefaultFramebuffer();

    void chaoslib$restoreFramebuffer();

//#if MC >= 1.21.1
    //$$ ShaderInstance chaoslib$createShader(String name, ProgramSource source, ProgramId programId, AlphaTest fallbackAlpha, VertexFormat vertexFormat, FogMode fogMode, boolean isIntensity, boolean isFullbright, boolean isGlint, boolean isText, boolean isIeCompat) throws IOException;
//$$
    //$$ ShaderInstance chaoslib$createShadowShader(String name, ProgramSource source, ProgramId programId, AlphaTest fallbackAlpha, VertexFormat vertexFormat, boolean isIntensity, boolean isFullbright, boolean isText, boolean isIeCompat) throws IOException;
//#else
    ShaderInstance chaoslib$createShader(String name, ProgramSource source, ProgramId programId, AlphaTest fallbackAlpha, VertexFormat vertexFormat, FogMode fogMode, boolean isIntensity, boolean isFullbright, boolean isGlint, boolean isText) throws IOException;

    ShaderInstance chaoslib$createShadowShader(String name, ProgramSource source, ProgramId programId, AlphaTest fallbackAlpha, VertexFormat vertexFormat, boolean isIntensity, boolean isFullbright, boolean isText) throws IOException;
//#endif
}
