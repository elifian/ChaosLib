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

    public static final int STATE_COUNT = 32;
    private static final ChaosGpuSampler[] STATES = createStates();

    public static final ChaosGpuSampler NEAREST_CLAMP = of(Filter.NEAREST, Filter.NEAREST, Wrap.CLAMP_TO_EDGE, false, false);
    public static final ChaosGpuSampler LINEAR_CLAMP = of(Filter.LINEAR, Filter.LINEAR, Wrap.CLAMP_TO_EDGE, false, false);
    public static final ChaosGpuSampler LINEAR_REPEAT = of(Filter.LINEAR, Filter.LINEAR, Wrap.REPEAT, false, false);
    public static final ChaosGpuSampler NEAREST_REPEAT = of(Filter.NEAREST, Filter.NEAREST, Wrap.REPEAT, false, false);

    public static ChaosGpuSampler of(Filter minFilter, Filter magFilter, Wrap wrap, boolean mipmap, boolean compareLessEqual) {
        return STATES[index(minFilter, magFilter, wrap, mipmap, compareLessEqual)];
    }

    public ChaosGpuSampler withMipmap(boolean mipmap) {
        return of(this.minFilter, this.magFilter, this.wrap, mipmap, this.compareLessEqual);
    }

    public ChaosGpuSampler withCompare(boolean compareLessEqual) {
        return of(this.minFilter, this.magFilter, this.wrap, this.mipmap, compareLessEqual);
    }

    public int index() {
        return index(this.minFilter, this.magFilter, this.wrap, this.mipmap, this.compareLessEqual);
    }

    private static int index(Filter minFilter, Filter magFilter, Wrap wrap, boolean mipmap, boolean compareLessEqual) {
        return minFilter.ordinal() | magFilter.ordinal() << 1 | wrap.ordinal() << 2 | (mipmap ? 1 << 3 : 0) | (compareLessEqual ? 1 << 4 : 0);
    }

    private static ChaosGpuSampler[] createStates() {
        Filter[] filters = Filter.values();
        Wrap[] wraps = Wrap.values();
        ChaosGpuSampler[] states = new ChaosGpuSampler[STATE_COUNT];
        for (int index = 0; index < STATE_COUNT; index++) {
            states[index] = new ChaosGpuSampler(filters[index & 1], filters[index >> 1 & 1], wraps[index >> 2 & 1], (index & 1 << 3) != 0, (index & 1 << 4) != 0);
        }
        return states;
    }
}
