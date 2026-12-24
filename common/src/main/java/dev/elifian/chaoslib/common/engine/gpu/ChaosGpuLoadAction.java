package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

/** What an attachment holds when a render pass begins; {@code DONT_CARE} leaves its contents undefined. */
@ChaosApi.Since("3.1.0")
public enum ChaosGpuLoadAction {
    LOAD,
    CLEAR,
    DONT_CARE
}
