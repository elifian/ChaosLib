package dev.elifian.chaoslib.common.engine.gpu;

public final class ChaosGpuBarrier {
    public static final int SHADER_STORAGE = 1 << 0;
    public static final int COMMAND = 1 << 1;
    public static final int VERTEX_ATTRIB = 1 << 2;
    public static final int TEXTURE_FETCH = 1 << 3;
    public static final int TEXTURE_UPDATE = 1 << 4;
    public static final int BUFFER_UPDATE = 1 << 5;
    public static final int SHADER_IMAGE_ACCESS = 1 << 6;
    public static final int TRANSFORM_FEEDBACK = 1 << 7;

    private ChaosGpuBarrier() {
    }
}
