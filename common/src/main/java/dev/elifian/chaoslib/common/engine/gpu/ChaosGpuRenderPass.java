package dev.elifian.chaoslib.common.engine.gpu;

public interface ChaosGpuRenderPass extends ChaosGpuPass {
    void setRenderState(ChaosGpuRenderState state);

    void setRenderTarget(ChaosGpuRenderTarget target);

    void retainRenderTarget();

    void setDrawBuffers(int[] attachments);

    void drawFullscreen();

    void retainVertexInput();

    void setVertexInput(ChaosGpuVertexInput input);

    void constantIntegerAttribute(int location, int x, int y);

    void constantIntegerAttribute(int location, int x, int y, int z);

    void disableAttribute(int location);

    void setIndirectBuffer(ChaosGpuBuffer buffer);

    void draw(ChaosGpuPrimitive primitive, int first, int count);

    void drawInstanced(ChaosGpuPrimitive primitive, int first, int count, int instances);

    void drawIndexedIndirect(long byteOffset);

    void multiDrawIndexedIndirect(long byteOffset, int drawCount, int stride);

    void rasterizerDiscard(boolean enabled);

    void beginFeedback(ChaosGpuPrimitive primitive);

    void endFeedback();
}
