package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Immutable description of a texture created by {@link ChaosGpuExecutor#createTexture(ChaosGpuTextureDescriptor)}.
 * {@code depthOrLayers} is the depth of a 3D texture, the layer count of a 2D array and 1 for every other type;
 * a cube is square and always has six layers.
 */
@ChaosApi.Since("3.1.0")
public record ChaosGpuTextureDescriptor(String label, ChaosGpuTextureType type, ChaosGpuTextureFormat format, int width, int height, int depthOrLayers, int levels) {
    public ChaosGpuTextureDescriptor {
        if (width < 1 || height < 1 || depthOrLayers < 1) {
            throw new IllegalArgumentException("Texture '" + label + "' needs a positive size, got " + width + "x" + height + "x" + depthOrLayers);
        }
        if (levels < 1 || levels > maxLevels(width, height, type == ChaosGpuTextureType.TEXTURE_3D ? depthOrLayers : 1)) {
            throw new IllegalArgumentException("Texture '" + label + "' cannot have " + levels + " mip levels at " + width + "x" + height);
        }
        switch (type) {
            case TEXTURE_1D -> {
                if (height != 1 || depthOrLayers != 1) throw new IllegalArgumentException("1D texture '" + label + "' must have height and depth 1");
            }
            case TEXTURE_2D -> {
                if (depthOrLayers != 1) throw new IllegalArgumentException("2D texture '" + label + "' must have depth 1");
            }
            case TEXTURE_CUBE -> {
                if (width != height || depthOrLayers != 6) throw new IllegalArgumentException("Cube texture '" + label + "' must be square with six layers");
            }
            case TEXTURE_2D_ARRAY, TEXTURE_3D -> {
            }
        }
    }

    public static ChaosGpuTextureDescriptor texture2D(String label, ChaosGpuTextureFormat format, int width, int height, int levels) {
        return new ChaosGpuTextureDescriptor(label, ChaosGpuTextureType.TEXTURE_2D, format, width, height, 1, levels);
    }

    public static ChaosGpuTextureDescriptor array2D(String label, ChaosGpuTextureFormat format, int width, int height, int layers, int levels) {
        return new ChaosGpuTextureDescriptor(label, ChaosGpuTextureType.TEXTURE_2D_ARRAY, format, width, height, layers, levels);
    }

    public static ChaosGpuTextureDescriptor cube(String label, ChaosGpuTextureFormat format, int size, int levels) {
        return new ChaosGpuTextureDescriptor(label, ChaosGpuTextureType.TEXTURE_CUBE, format, size, size, 6, levels);
    }

    public static ChaosGpuTextureDescriptor texture3D(String label, ChaosGpuTextureFormat format, int width, int height, int depth, int levels) {
        return new ChaosGpuTextureDescriptor(label, ChaosGpuTextureType.TEXTURE_3D, format, width, height, depth, levels);
    }

    /** Array layers of the image: 1 for a 3D texture, whose depth is not layered. */
    public int layers() {
        return this.type == ChaosGpuTextureType.TEXTURE_3D ? 1 : this.depthOrLayers;
    }

    public int depth() {
        return this.type == ChaosGpuTextureType.TEXTURE_3D ? this.depthOrLayers : 1;
    }

    public static int maxLevels(int width, int height, int depth) {
        return 32 - Integer.numberOfLeadingZeros(Math.max(width, Math.max(height, depth)));
    }

    /** Size of one mip level along an axis of {@code size} texels; never below 1. */
    public static int levelSize(int size, int level) {
        return Math.max(1, size >> level);
    }
}
