//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.renderer.item;

import com.mojang.blaze3d.vertex.VertexConsumer;

final class ChaosItemReplayConsumerSink implements ChaosItemReplaySink {
    private static final ChaosItemReplayConsumerSink INSTANCE = new ChaosItemReplayConsumerSink();

    private VertexConsumer consumer;

    private ChaosItemReplayConsumerSink() {
    }

    static ChaosItemReplaySink open(VertexConsumer consumer) {
        INSTANCE.consumer = consumer;
        return INSTANCE;
    }

    @Override
    public void begin(int vertexCount) {
    }

    @Override
    public void vertex(float x, float y, float z, int argb, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        consumer.addVertex(x, y, z, argb, u, v, overlay, light, nx, ny, nz);
    }

    @Override
    public void end() {
        consumer = null;
    }
}
