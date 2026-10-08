package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.renderer.block.ChaosBlockEntityRenderFrameClock;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

@ClientOnly
public final class ChaosGpuStreamingTextureBuffer implements AutoCloseable {
    private static final int FRAMES_IN_FLIGHT = 3;
    private static final int MIN_REGION_UNITS = 1024;

    private final String label;
    private final ChaosGpuTextureBufferFormat[] formats;
    private final int[] unitBytes;
    private final ChaosGpuBuffer[] buffers;
    private final ChaosGpuTexture[] textures;

    private int regionUnits;
    private int region;
    private int head;
    private int frame;
    private ByteBuffer staging = MemoryUtil.memAlloc(1024);

    public ChaosGpuStreamingTextureBuffer(String label, ChaosGpuTextureBufferFormat format, int texelsPerUnit) {
        this(label, new ChaosGpuTextureBufferFormat[]{format}, new int[]{texelsPerUnit});
    }

    public ChaosGpuStreamingTextureBuffer(String label, ChaosGpuTextureBufferFormat[] formats, int[] texelsPerUnit) {
        this.label = label;
        this.formats = formats;
        this.unitBytes = new int[formats.length];
        for (int lane = 0; lane < formats.length; lane++) {
            this.unitBytes[lane] = texelBytes(formats[lane]) * texelsPerUnit[lane];
        }
        this.buffers = new ChaosGpuBuffer[formats.length];
        this.textures = new ChaosGpuTexture[formats.length];
    }

    public int allocate(int units) {
        int currentFrame = ChaosBlockEntityRenderFrameClock.frameId();
        if (currentFrame != this.frame) {
            this.frame = currentFrame;
            this.region = (this.region + 1) % FRAMES_IN_FLIGHT;
            this.head = 0;
        }
        long requiredUnits = (long) this.head + units;
        if (units < 0 || requiredUnits > Integer.MAX_VALUE / FRAMES_IN_FLIGHT) {
            return -1;
        }
        if ((this.buffers[0] == null || requiredUnits > this.regionUnits) && !grow((int) requiredUnits)) {
            return -1;
        }
        int offset = this.region * this.regionUnits + this.head;
        this.head += units;
        return offset;
    }

    public boolean write(int lane, int unitOffset, int[] data, int length, int addend) {
        if (length == 0) {
            return true;
        }
        IntBuffer buffer = this.staging(length * Integer.BYTES).asIntBuffer();
        if (addend == 0) {
            buffer.put(data, 0, length);
        } else {
            for (int i = 0; i < length; i++) {
                buffer.put(i, data[i] + addend);
            }
        }
        return upload(lane, unitOffset);
    }

    public boolean write(int lane, int unitOffset, float[] data, int length) {
        if (length == 0) {
            return true;
        }
        FloatBuffer buffer = this.staging(length * Float.BYTES).asFloatBuffer();
        buffer.put(data, 0, length);
        return upload(lane, unitOffset);
    }

    public ChaosGpuBuffer buffer(int lane) {
        return this.buffers[lane];
    }

    public ChaosGpuTexture texture(int lane) {
        return this.textures[lane];
    }

    @Override
    public void close() {
        for (int lane = 0; lane < this.buffers.length; lane++) {
            if (this.textures[lane] != null) {
                this.textures[lane].close();
                this.textures[lane] = null;
            }
            if (this.buffers[lane] != null) {
                this.buffers[lane].close();
                this.buffers[lane] = null;
            }
        }
        this.regionUnits = 0;
        this.head = 0;

        if (this.staging != null) {
            MemoryUtil.memFree(this.staging);
            this.staging = null;
        }
    }

    private boolean grow(int requiredUnits) {
        int units = Math.max(this.regionUnits, MIN_REGION_UNITS);
        while (units < requiredUnits) {
            units = (int) Math.min((long) units * 2, Integer.MAX_VALUE / FRAMES_IN_FLIGHT);
        }
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        for (int lane = 0; lane < this.buffers.length; lane++) {
            long bytes = (long) FRAMES_IN_FLIGHT * units * this.unitBytes[lane];
            if (this.buffers[lane] == null) {
                this.buffers[lane] = gpu.createBuffer(this.label, bytes, ChaosGpuBufferUsage.STREAM);
                this.textures[lane] = gpu.createTextureBuffer(this.label, this.buffers[lane], this.formats[lane]);
            } else if (!gpu.resizeBuffer(this.buffers[lane], bytes,
                    (long) FRAMES_IN_FLIGHT * this.regionUnits * this.unitBytes[lane])) {
                return false;
            }
        }
        if (gpu.failIfErrored("ChaosGpuStreamingTextureBuffer.grow." + this.label)) {
            return false;
        }
        this.regionUnits = units;
        return true;
    }

    private ByteBuffer staging(int byteSize) {
        if (this.staging.capacity() < byteSize) {
            MemoryUtil.memFree(this.staging);
            this.staging = MemoryUtil.memAlloc(byteSize);
        }

        this.staging.clear();
        this.staging.limit(byteSize);
        return this.staging;
    }

    private boolean upload(int lane, int unitOffset) {
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        gpu.writeBuffer(this.buffers[lane], (long) unitOffset * this.unitBytes[lane], this.staging);
        return !gpu.failIfErrored("ChaosGpuStreamingTextureBuffer.write." + this.label);
    }

    private static int texelBytes(ChaosGpuTextureBufferFormat format) {
        return switch (format) {
            case R8I -> 1;
            case R32I, R32F, RGBA8 -> 4;
            case RGBA32I, RGBA32F -> 16;
        };
    }
}
