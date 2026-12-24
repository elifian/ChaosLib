//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResource;

abstract class ChaosGlResource implements ChaosGpuResource {
    final ChaosGlExecutor owner;
    final String label;
    final boolean owned;
    int id;
    private boolean closed;

    ChaosGlResource(ChaosGlExecutor owner, String label, int id, boolean owned) {
        this.owner = owner;
        this.label = label;
        this.id = id;
        this.owned = owned;
    }

    @Override
    public String label() {
        return this.label;
    }

    @Override
    public boolean isClosed() {
        return this.closed;
    }

    @Override
    public void close() {
        if (this.closed) return;
        this.closed = true;
        onClose();
        if (this.owned && this.id != 0) delete();
        this.id = 0;
    }

    void onClose() {
    }

    /** Frees the GL object; a resource whose object others share overrides this. */
    void delete() {
        this.owner.deletions.enqueue(kind(), this.id);
    }

    abstract ChaosGlDeletionQueue.Kind kind();

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[" + this.label + " #" + this.id + "]";
    }
}
