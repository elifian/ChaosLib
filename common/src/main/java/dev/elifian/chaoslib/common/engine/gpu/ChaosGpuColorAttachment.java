package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * One color attachment of a render pass: a mip level and an array layer (cube face, or 3D slice) of a texture.
 * The clear color is used only with {@link ChaosGpuLoadAction#CLEAR}.
 */
@ChaosApi.Since("3.1.0")
public record ChaosGpuColorAttachment(ChaosGpuTexture texture, int level, int layer, ChaosGpuLoadAction load, ChaosGpuStoreAction store, float red, float green, float blue, float alpha) {
    public ChaosGpuColorAttachment {
        if (level < 0 || layer < 0) throw new IllegalArgumentException("Attachment level and layer must not be negative");
    }

    public static ChaosGpuColorAttachment load(ChaosGpuTexture texture) {
        return new ChaosGpuColorAttachment(texture, 0, 0, ChaosGpuLoadAction.LOAD, ChaosGpuStoreAction.STORE, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    public static ChaosGpuColorAttachment clear(ChaosGpuTexture texture, float red, float green, float blue, float alpha) {
        return new ChaosGpuColorAttachment(texture, 0, 0, ChaosGpuLoadAction.CLEAR, ChaosGpuStoreAction.STORE, red, green, blue, alpha);
    }

    public static ChaosGpuColorAttachment overwrite(ChaosGpuTexture texture) {
        return new ChaosGpuColorAttachment(texture, 0, 0, ChaosGpuLoadAction.DONT_CARE, ChaosGpuStoreAction.STORE, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    public ChaosGpuColorAttachment at(int level, int layer) {
        return new ChaosGpuColorAttachment(this.texture, level, layer, this.load, this.store, this.red, this.green, this.blue, this.alpha);
    }

    public ChaosGpuColorAttachment discarded() {
        return new ChaosGpuColorAttachment(this.texture, this.level, this.layer, this.load, ChaosGpuStoreAction.DONT_CARE, this.red, this.green, this.blue, this.alpha);
    }
}
