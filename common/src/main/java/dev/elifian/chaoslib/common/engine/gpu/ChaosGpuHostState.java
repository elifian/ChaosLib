package dev.elifian.chaoslib.common.engine.gpu;

public final class ChaosGpuHostState {
    public static final int PIPELINE = 1;
    public static final int VERTEX_INPUT = 1 << 1;
    public static final int TEXTURE_UNIT = 1 << 2;
    public static final int FRAMEBUFFER = 1 << 3;
    public static final int ALL = PIPELINE | VERTEX_INPUT | TEXTURE_UNIT | FRAMEBUFFER;

    private int parts;
    private final int[] values = new int[4];

    public int parts() {
        return this.parts;
    }

    public void parts(int parts) {
        this.parts = parts;
    }

    public int value(int index) {
        return this.values[index];
    }

    public void value(int index, int value) {
        this.values[index] = value;
    }
}
