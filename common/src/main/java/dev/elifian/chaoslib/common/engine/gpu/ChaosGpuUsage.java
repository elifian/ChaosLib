package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

/** How a pass uses a resource, as declared to {@link ChaosGpuExecutor#transition}. */
@ChaosApi.Since("3.1.0")
public enum ChaosGpuUsage {
    COLOR_ATTACHMENT(true, false),
    DEPTH_ATTACHMENT(true, false),
    SAMPLED(false, true),
    IMAGE_READ(false, true),
    IMAGE_WRITE(true, true),
    STORAGE_READ(false, true),
    STORAGE_WRITE(true, true),
    UNIFORM(false, true),
    VERTEX(false, false),
    INDEX(false, false),
    INDIRECT(false, false),
    TRANSFER_READ(false, false),
    TRANSFER_WRITE(true, false);

    private final boolean writes;
    private final boolean inShader;

    ChaosGpuUsage(boolean writes, boolean inShader) {
        this.writes = writes;
        this.inShader = inShader;
    }

    public boolean writes() {
        return this.writes;
    }

    /** Whether the access happens in shader stages, which {@link ChaosGpuAccess} then has to name. */
    public boolean inShader() {
        return this.inShader;
    }
}
