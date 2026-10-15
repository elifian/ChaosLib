package dev.elifian.chaoslib.common.api.render;

import dev.elifian.chaoslib.common.api.ChaosApi;

import java.util.Objects;

/**
 * Which implementation draws retained blocks. Read once when the retained renderer starts (on first world
 * render), so set it during client initialisation. Client side only.
 */
@ChaosApi.Since("2.2.0")
public enum ChaosRetainedBackend {
    /** GPU-driven engine when the driver supports it (OpenGL 4.3 compute, SSBO, multi-draw indirect), else legacy. */
    AUTO,
    /** Always the legacy transform-feedback/CPU path, e.g. to compare output or work around a driver bug. */
    LEGACY;

    private static volatile ChaosRetainedBackend preferred = AUTO;

    public static ChaosRetainedBackend preferred() {
        return preferred;
    }

    public static void setPreferred(ChaosRetainedBackend backend) {
        preferred = Objects.requireNonNull(backend, "backend");
    }
}
