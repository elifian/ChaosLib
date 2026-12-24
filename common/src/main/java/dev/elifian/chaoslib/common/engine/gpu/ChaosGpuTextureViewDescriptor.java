package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Range of a texture seen through a view, with the view's own shape. The view keeps the texture's format; a 2D view of
 * one array layer or cube face takes {@code layerCount == 1}. The view does not own the texture and must be closed before it.
 */
@ChaosApi.Since("3.1.0")
public record ChaosGpuTextureViewDescriptor(ChaosGpuTextureType type, int baseLevel, int levelCount, int baseLayer, int layerCount) {
    public ChaosGpuTextureViewDescriptor {
        if (baseLevel < 0 || levelCount < 1 || baseLayer < 0 || layerCount < 1) {
            throw new IllegalArgumentException("Invalid texture view range: levels " + baseLevel + "+" + levelCount + ", layers " + baseLayer + "+" + layerCount);
        }
        if (type == ChaosGpuTextureType.TEXTURE_CUBE && layerCount != 6) throw new IllegalArgumentException("A cube view needs six layers");
        if ((type == ChaosGpuTextureType.TEXTURE_2D || type == ChaosGpuTextureType.TEXTURE_1D || type == ChaosGpuTextureType.TEXTURE_3D) && layerCount != 1) {
            throw new IllegalArgumentException("A " + type + " view covers one layer");
        }
    }

    public static ChaosGpuTextureViewDescriptor level(ChaosGpuTextureType type, int level) {
        return new ChaosGpuTextureViewDescriptor(type, level, 1, 0, type == ChaosGpuTextureType.TEXTURE_CUBE ? 6 : 1);
    }

    public static ChaosGpuTextureViewDescriptor layer(int layer, int baseLevel, int levelCount) {
        return new ChaosGpuTextureViewDescriptor(ChaosGpuTextureType.TEXTURE_2D, baseLevel, levelCount, layer, 1);
    }

    /** Whether the view covers every level and layer of a texture with that shape, so no real view is needed. */
    public boolean coversWhole(ChaosGpuTextureType textureType, int levels, int layers) {
        return this.type == textureType && this.baseLevel == 0 && this.levelCount == levels && this.baseLayer == 0 && this.layerCount == layers;
    }
}
