package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * A declared use of a resource: the usage and, for shader usages, the shader stages that perform it as a mask of the
 * {@code *_STAGE} constants. Usages outside shaders take no stages.
 */
@ChaosApi.Since("3.1.0")
public record ChaosGpuAccess(ChaosGpuUsage usage, int shaderStages) {
    public static final int VERTEX_STAGE = 1;
    public static final int FRAGMENT_STAGE = 1 << 1;
    public static final int COMPUTE_STAGE = 1 << 2;
    public static final int GEOMETRY_STAGE = 1 << 3;
    public static final int TESSELLATION_STAGE = 1 << 4;
    private static final int ALL_STAGES = (1 << 5) - 1;

    public static final ChaosGpuAccess COLOR_ATTACHMENT = new ChaosGpuAccess(ChaosGpuUsage.COLOR_ATTACHMENT, 0);
    public static final ChaosGpuAccess DEPTH_ATTACHMENT = new ChaosGpuAccess(ChaosGpuUsage.DEPTH_ATTACHMENT, 0);
    public static final ChaosGpuAccess VERTEX = new ChaosGpuAccess(ChaosGpuUsage.VERTEX, 0);
    public static final ChaosGpuAccess INDEX = new ChaosGpuAccess(ChaosGpuUsage.INDEX, 0);
    public static final ChaosGpuAccess INDIRECT = new ChaosGpuAccess(ChaosGpuUsage.INDIRECT, 0);
    public static final ChaosGpuAccess TRANSFER_READ = new ChaosGpuAccess(ChaosGpuUsage.TRANSFER_READ, 0);
    public static final ChaosGpuAccess TRANSFER_WRITE = new ChaosGpuAccess(ChaosGpuUsage.TRANSFER_WRITE, 0);

    public ChaosGpuAccess {
        if (usage.inShader() == (shaderStages == 0) || (shaderStages & ~ALL_STAGES) != 0) {
            throw new IllegalArgumentException(usage + (usage.inShader() ? " needs shader stages" : " takes no shader stages") + ", got " + shaderStages);
        }
    }

    public static ChaosGpuAccess sampled(int shaderStages) {
        return new ChaosGpuAccess(ChaosGpuUsage.SAMPLED, shaderStages);
    }

    public static ChaosGpuAccess imageRead(int shaderStages) {
        return new ChaosGpuAccess(ChaosGpuUsage.IMAGE_READ, shaderStages);
    }

    public static ChaosGpuAccess imageWrite(int shaderStages) {
        return new ChaosGpuAccess(ChaosGpuUsage.IMAGE_WRITE, shaderStages);
    }

    public static ChaosGpuAccess storageRead(int shaderStages) {
        return new ChaosGpuAccess(ChaosGpuUsage.STORAGE_READ, shaderStages);
    }

    public static ChaosGpuAccess storageWrite(int shaderStages) {
        return new ChaosGpuAccess(ChaosGpuUsage.STORAGE_WRITE, shaderStages);
    }

    public static ChaosGpuAccess uniform(int shaderStages) {
        return new ChaosGpuAccess(ChaosGpuUsage.UNIFORM, shaderStages);
    }
}
