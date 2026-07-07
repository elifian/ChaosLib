package dev.elifian.chaoslib.compat.oculus.access;

import net.irisshaders.iris.gl.blending.BlendModeOverride;
import net.irisshaders.iris.shaderpack.properties.ShaderProperties;

public interface ProgramSourceAccess {
    ShaderProperties getShaderProperties();

    BlendModeOverride getBlendModeOverride();
}
