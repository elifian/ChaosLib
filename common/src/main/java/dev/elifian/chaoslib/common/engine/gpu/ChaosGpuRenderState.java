package dev.elifian.chaoslib.common.engine.gpu;

import java.util.Arrays;

public final class ChaosGpuRenderState {
    public static final int DEPTH_WRITE = 1;
    public static final int COLOR_WRITE = 1 << 1;
    public static final int DEPTH_TEST_LEQUAL = 1 << 2;
    public static final int CULL = 1 << 3;
    public static final int POLYGON_OFFSET = 1 << 4;
    public static final int DEPTH_TEST = 1 << 5;
    public static final int BLEND = 1 << 6;
    public static final int CULL_MODE = 1 << 7;
    public static final int VIEWPORT = 1 << 8;
    public static final int SCISSOR = 1 << 9;
    public static final int COLOR_MASKS = 1 << 10;

    public static final int MAX_ATTACHMENTS = 16;

    public enum CullMode {
        NONE,
        BACK,
        FRONT
    }

    private int mask;
    private boolean depthWrite;
    private boolean colorWrite;
    private float offsetFactor;
    private float offsetUnits;
    private ChaosGpuCompare depthCompare = ChaosGpuCompare.LESS_EQUAL;
    private ChaosGpuBlend blend = ChaosGpuBlend.OFF;
    private ChaosGpuBlend[] attachmentBlends;
    private CullMode cullMode = CullMode.BACK;
    private int viewportX;
    private int viewportY;
    private int viewportWidth;
    private int viewportHeight;
    private int scissorX;
    private int scissorY;
    private int scissorWidth;
    private int scissorHeight;
    private boolean scissorEnabled;
    private int[] colorMasks;

    public static ChaosGpuRenderState create() {
        return new ChaosGpuRenderState();
    }

    public ChaosGpuRenderState depthWrite(boolean enabled) {
        this.mask |= DEPTH_WRITE;
        this.depthWrite = enabled;
        return this;
    }

    public ChaosGpuRenderState colorWrite(boolean enabled) {
        this.mask |= COLOR_WRITE;
        this.colorWrite = enabled;
        return this;
    }

    public ChaosGpuRenderState depthTestLessEqual() {
        this.mask |= DEPTH_TEST_LEQUAL;
        return this;
    }

    public ChaosGpuRenderState depthTest(ChaosGpuCompare compare) {
        this.mask |= DEPTH_TEST;
        this.depthCompare = compare;
        return this;
    }

    public ChaosGpuRenderState cull() {
        this.mask |= CULL;
        return this;
    }

    public ChaosGpuRenderState cullMode(CullMode mode) {
        this.mask |= CULL_MODE;
        this.cullMode = mode;
        return this;
    }

    public ChaosGpuRenderState polygonOffset(float factor, float units) {
        this.mask |= POLYGON_OFFSET;
        this.offsetFactor = factor;
        this.offsetUnits = units;
        return this;
    }

    public ChaosGpuRenderState blend(ChaosGpuBlend blend) {
        this.mask |= BLEND;
        this.blend = blend;
        return this;
    }

    public ChaosGpuRenderState blend(int attachment, ChaosGpuBlend blend) {
        this.mask |= BLEND;
        if (this.attachmentBlends == null) {
            this.attachmentBlends = new ChaosGpuBlend[MAX_ATTACHMENTS];
        }
        this.attachmentBlends[attachment] = blend;
        return this;
    }

    public ChaosGpuRenderState viewport(int x, int y, int width, int height) {
        this.mask |= VIEWPORT;
        this.viewportX = x;
        this.viewportY = y;
        this.viewportWidth = width;
        this.viewportHeight = height;
        return this;
    }

    public ChaosGpuRenderState scissor(int x, int y, int width, int height) {
        this.mask |= SCISSOR;
        this.scissorEnabled = true;
        this.scissorX = x;
        this.scissorY = y;
        this.scissorWidth = width;
        this.scissorHeight = height;
        return this;
    }

    public ChaosGpuRenderState noScissor() {
        this.mask |= SCISSOR;
        this.scissorEnabled = false;
        return this;
    }

    public ChaosGpuRenderState colorMask(int attachment, int channels) {
        this.mask |= COLOR_MASKS;
        if (this.colorMasks == null) {
            this.colorMasks = new int[MAX_ATTACHMENTS];
            Arrays.fill(this.colorMasks, 15);
        }
        this.colorMasks[attachment] = channels;
        return this;
    }

    public boolean has(int field) {
        return (this.mask & field) != 0;
    }

    public boolean depthWriteEnabled() {
        return this.depthWrite;
    }

    public boolean colorWriteEnabled() {
        return this.colorWrite;
    }

    public float offsetFactor() {
        return this.offsetFactor;
    }

    public float offsetUnits() {
        return this.offsetUnits;
    }

    public ChaosGpuCompare depthCompare() {
        return this.depthCompare;
    }

    public ChaosGpuBlend blend() {
        return this.blend;
    }

    public ChaosGpuBlend blend(int attachment) {
        ChaosGpuBlend override = this.attachmentBlends == null ? null : this.attachmentBlends[attachment];
        return override == null ? this.blend : override;
    }

    public boolean hasAttachmentBlends() {
        return this.attachmentBlends != null;
    }

    public CullMode cullMode() {
        return this.cullMode;
    }

    public int viewportX() {
        return this.viewportX;
    }

    public int viewportY() {
        return this.viewportY;
    }

    public int viewportWidth() {
        return this.viewportWidth;
    }

    public int viewportHeight() {
        return this.viewportHeight;
    }

    public boolean scissorEnabled() {
        return this.scissorEnabled;
    }

    public int scissorX() {
        return this.scissorX;
    }

    public int scissorY() {
        return this.scissorY;
    }

    public int scissorWidth() {
        return this.scissorWidth;
    }

    public int scissorHeight() {
        return this.scissorHeight;
    }

    public int colorMask(int attachment) {
        return this.colorMasks == null ? 15 : this.colorMasks[attachment];
    }
}
