package dev.elifian.chaoslib.common.engine.gpu;

public record ChaosGpuBlend(Factor srcRgb, Factor dstRgb, Factor srcAlpha, Factor dstAlpha) {
    public enum Factor {
        ZERO,
        ONE,
        SRC_COLOR,
        ONE_MINUS_SRC_COLOR,
        DST_COLOR,
        ONE_MINUS_DST_COLOR,
        SRC_ALPHA,
        ONE_MINUS_SRC_ALPHA,
        DST_ALPHA,
        ONE_MINUS_DST_ALPHA,
        SRC_ALPHA_SATURATE
    }

    public static final ChaosGpuBlend OFF = new ChaosGpuBlend(null, null, null, null);
    public static final ChaosGpuBlend ALPHA = new ChaosGpuBlend(Factor.SRC_ALPHA, Factor.ONE_MINUS_SRC_ALPHA,
            Factor.ONE, Factor.ONE_MINUS_SRC_ALPHA);
    public static final ChaosGpuBlend ADDITIVE = new ChaosGpuBlend(Factor.ONE, Factor.ONE, Factor.ONE, Factor.ONE);

    public boolean enabled() {
        return this.srcRgb != null;
    }
}
