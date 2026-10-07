package dev.elifian.chaoslib.common.engine.gpu;

public enum ChaosGpuTextureFormat {
    R8(1, false, false),
    R8UI(1, true, false),
    R8I(1, true, false),
    R16(1, false, false),
    R16UI(1, true, false),
    R16F(1, false, false),
    R32F(1, false, false),
    R32UI(1, true, false),
    R32I(1, true, false),
    RG8(2, false, false),
    RG16(2, false, false),
    RG16F(2, false, false),
    RG32F(2, false, false),
    RGB8(3, false, false),
    RGB16(3, false, false),
    RGB16F(3, false, false),
    RGB32F(3, false, false),
    R11F_G11F_B10F(3, false, false),
    RGB10_A2(4, false, false),
    RGBA8(4, false, false),
    RGBA8_SNORM(4, false, false),
    RGBA8UI(4, true, false),
    RGBA16(4, false, false),
    RGBA16F(4, false, false),
    RGBA16UI(4, true, false),
    RGBA32F(4, false, false),
    RGBA32UI(4, true, false),
    RGBA32I(4, true, false),
    DEPTH24(1, false, true),
    DEPTH32F(1, false, true),
    DEPTH24_STENCIL8(1, false, true);

    private final int channels;
    private final boolean integer;
    private final boolean depth;

    ChaosGpuTextureFormat(int channels, boolean integer, boolean depth) {
        this.channels = channels;
        this.integer = integer;
        this.depth = depth;
    }

    public int channels() {
        return this.channels;
    }

    public boolean isInteger() {
        return this.integer;
    }

    public boolean isDepth() {
        return this.depth;
    }
}
