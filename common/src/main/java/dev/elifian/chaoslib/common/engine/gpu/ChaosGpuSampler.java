package dev.elifian.chaoslib.common.engine.gpu;

public record ChaosGpuSampler(Filter minFilter, Filter magFilter, Wrap wrap, boolean mipmap, boolean compareLessEqual) {
    public enum Filter {
        NEAREST,
        LINEAR
    }

    public enum Wrap {
        CLAMP_TO_EDGE,
        REPEAT
    }

    public static final ChaosGpuSampler NEAREST_CLAMP = new ChaosGpuSampler(Filter.NEAREST, Filter.NEAREST, Wrap.CLAMP_TO_EDGE, false, false);
    public static final ChaosGpuSampler LINEAR_CLAMP = new ChaosGpuSampler(Filter.LINEAR, Filter.LINEAR, Wrap.CLAMP_TO_EDGE, false, false);
    public static final ChaosGpuSampler LINEAR_REPEAT = new ChaosGpuSampler(Filter.LINEAR, Filter.LINEAR, Wrap.REPEAT, false, false);
    public static final ChaosGpuSampler NEAREST_REPEAT = new ChaosGpuSampler(Filter.NEAREST, Filter.NEAREST, Wrap.REPEAT, false, false);
    public static final ChaosGpuSampler SHADOW_COMPARE = new ChaosGpuSampler(Filter.LINEAR, Filter.LINEAR, Wrap.CLAMP_TO_EDGE, false, true);

    public ChaosGpuSampler withCompare(boolean compare) {
        return new ChaosGpuSampler(this.minFilter, this.magFilter, this.wrap, this.mipmap, compare);
    }

    public ChaosGpuSampler withMipmap(boolean mipmap) {
        return new ChaosGpuSampler(this.minFilter, this.magFilter, this.wrap, mipmap, this.compareLessEqual);
    }
}
