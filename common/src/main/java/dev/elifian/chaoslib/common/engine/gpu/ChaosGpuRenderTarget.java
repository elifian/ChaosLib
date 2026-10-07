package dev.elifian.chaoslib.common.engine.gpu;

public interface ChaosGpuRenderTarget extends ChaosGpuResource {
    int width();

    int height();

    int colorAttachmentCount();

    ChaosGpuTexture colorAttachment(int index);

    ChaosGpuTexture depthAttachment();
}
