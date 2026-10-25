//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import java.util.ArrayList;
import java.util.List;

final class ChaosGlBuffer extends ChaosGlResource implements ChaosGpuBuffer {
    final ChaosGpuBufferUsage usage;
    long size;
    final List<ChaosGlResource> dependents = new ArrayList<>(1);

    ChaosGlBuffer(ChaosGlExecutor owner, String label, int id, long size, ChaosGpuBufferUsage usage) {
        super(owner, label, id, true);
        this.size = size;
        this.usage = usage;
    }

    @Override
    public long size() {
        return this.size;
    }

    @Override
    public ChaosGpuBufferUsage usage() {
        return this.usage;
    }

    @Override
    void onClose() {
        this.dependents.clear();
    }

    @Override
    ChaosGlDeletionQueue.Kind kind() {
        return ChaosGlDeletionQueue.Kind.BUFFER;
    }
}
