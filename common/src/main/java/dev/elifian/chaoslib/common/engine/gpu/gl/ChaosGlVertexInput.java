package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexAttribute;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInput;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInputDescriptor;

final class ChaosGlVertexInput extends ChaosGlResource implements ChaosGpuVertexInput {
    final ChaosGpuVertexInputDescriptor descriptor;

    ChaosGlVertexInput(ChaosGlExecutor owner, ChaosGpuVertexInputDescriptor descriptor, int id) {
        super(owner, descriptor.label(), id, true);
        this.descriptor = descriptor;
    }

    @Override
    void onClose() {
        for (ChaosGpuVertexAttribute attribute : this.descriptor.attributes()) {
            if (attribute.buffer() instanceof ChaosGlBuffer buffer) {
                buffer.dependents.remove(this);
            }
        }
        if (this.descriptor.indexBuffer() instanceof ChaosGlBuffer buffer) {
            buffer.dependents.remove(this);
        }
    }

    @Override
    ChaosGlDeletionQueue.Kind kind() {
        return ChaosGlDeletionQueue.Kind.VERTEX_ARRAY;
    }
}
