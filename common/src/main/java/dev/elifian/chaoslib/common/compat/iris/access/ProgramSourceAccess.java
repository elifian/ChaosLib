//#file-if MC < 26.3
package dev.elifian.chaoslib.common.compat.iris.access;

import net.irisshaders.iris.gl.blending.BlendModeOverride;
import net.irisshaders.iris.shaderpack.properties.ShaderProperties;

@Deprecated
public interface ProgramSourceAccess {
    ShaderProperties chaoslib$getShaderProperties();

    BlendModeOverride chaoslib$getBlendModeOverride();
}
