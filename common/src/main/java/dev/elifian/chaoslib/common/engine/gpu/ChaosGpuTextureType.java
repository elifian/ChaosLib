package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Shape of a texture or texture view. A cube has six layers in the order +X, -X, +Y, -Y, +Z, -Z.
 */
@ChaosApi.Since("3.1.0")
public enum ChaosGpuTextureType {
    TEXTURE_1D,
    TEXTURE_2D,
    TEXTURE_2D_ARRAY,
    TEXTURE_CUBE,
    TEXTURE_3D
}
