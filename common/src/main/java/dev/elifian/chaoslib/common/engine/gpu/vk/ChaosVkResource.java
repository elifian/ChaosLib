//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResource;

abstract class ChaosVkResource implements ChaosGpuResource {
    final ChaosVkExecutor owner;
    final String label;
    private boolean closed;
    boolean tracked = true;
    long writeStages;
    long writeAccess;
    long visibleStages;
    long visibleAccess;
    long readStages;

    ChaosVkResource(ChaosVkExecutor owner, String label) {
        this.owner = owner;
        this.label = label;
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
    }

    void resetSync() {
        this.writeStages = 0L;
        this.writeAccess = 0L;
        this.visibleStages = 0L;
        this.visibleAccess = 0L;
        this.readStages = 0L;
    }

    void use(long stages, long access, boolean write) {
        if (write && (access & ChaosVkDevice.ATTACHMENT_WRITES) == 0L) this.owner.markWritten();
        if (!this.tracked) {
            this.owner.useForeign(stages, access, write);
            return;
        }
        if (write) {
            boolean ordered = this.writeAccess == access && (access & ChaosVkDevice.ATTACHMENT_WRITES) != 0L;
            if (this.writeAccess != 0L && !ordered) {
                this.owner.requireBarrier(this.writeStages, this.writeAccess, stages, access);
            }
            if (this.readStages != 0L) this.owner.requireBarrier(this.readStages, 0L, stages, access);
            this.writeStages = ordered ? this.writeStages | stages : stages;
            this.writeAccess = access;
            this.visibleStages = 0L;
            this.visibleAccess = 0L;
            this.readStages = 0L;
            return;
        }
        if (this.writeAccess != 0L && ((this.visibleStages & stages) != stages || (this.visibleAccess & access) != access)) {
            this.visibleStages |= stages;
            this.visibleAccess |= access;
            this.owner.requireBarrier(this.writeStages, this.writeAccess, this.visibleStages, this.visibleAccess);
        }
        this.readStages |= stages;
    }

    abstract void onClose();

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[" + this.label + "]";
    }
}
