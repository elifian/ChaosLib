package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Depth attachment of a render pass. The clear depth is in the standard range where 1 is far; backends mirror it for
 * reversed-Z host depth.
 */
@ChaosApi.Since("3.1.0")
public record ChaosGpuDepthAttachment(ChaosGpuTexture texture, int level, int layer, ChaosGpuLoadAction load, ChaosGpuStoreAction store, float depth) {
    public ChaosGpuDepthAttachment {
        if (level < 0 || layer < 0) throw new IllegalArgumentException("Attachment level and layer must not be negative");
    }

    public static ChaosGpuDepthAttachment load(ChaosGpuTexture texture) {
        return new ChaosGpuDepthAttachment(texture, 0, 0, ChaosGpuLoadAction.LOAD, ChaosGpuStoreAction.STORE, 1.0F);
    }

    public static ChaosGpuDepthAttachment clear(ChaosGpuTexture texture, float depth) {
        return new ChaosGpuDepthAttachment(texture, 0, 0, ChaosGpuLoadAction.CLEAR, ChaosGpuStoreAction.STORE, depth);
    }

    public ChaosGpuDepthAttachment at(int level, int layer) {
        return new ChaosGpuDepthAttachment(this.texture, level, layer, this.load, this.store, this.depth);
    }

    public ChaosGpuDepthAttachment discarded() {
        return new ChaosGpuDepthAttachment(this.texture, this.level, this.layer, this.load, ChaosGpuStoreAction.DONT_CARE, this.depth);
    }
}
