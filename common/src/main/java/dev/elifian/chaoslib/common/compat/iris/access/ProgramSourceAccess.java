package dev.elifian.chaoslib.common.compat.iris.access;

import net.irisshaders.iris.gl.blending.BlendModeOverride;
import net.irisshaders.iris.shaderpack.properties.ShaderProperties;

//#if MC < 1.21.1
//$$ /** Captures shader-pack properties required when cloning a program source. */
//#endif
@Deprecated
public interface ProgramSourceAccess {
    ShaderProperties chaoslib$getShaderProperties();

    BlendModeOverride chaoslib$getBlendModeOverride();
}
