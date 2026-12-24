package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

/** Whether an attachment keeps what the render pass wrote; {@code DONT_CARE} lets the driver discard it at the end. */
@ChaosApi.Since("3.1.0")
public enum ChaosGpuStoreAction {
    STORE,
    DONT_CARE
}
