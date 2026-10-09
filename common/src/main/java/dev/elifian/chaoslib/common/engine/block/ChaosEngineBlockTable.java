package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.ChaosEngineInstanceStorage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

@ClientOnly
public final class ChaosEngineBlockTable implements ChaosEngineInstanceStorage {

    public static final int TARGET_MASK = 0xFFFF << ChaosGpuLayout.BLOCK_TARGET_SHIFT;

    private static final int NO_SLOT = -1;

    private final ChaosGpuBuffer bufferId;
    private ByteBuffer mirror;
    private int capacity;
    private int highWater;
    private int[] freeSlots;
    private int freeCount;
    private int dirtyMinSlot = NO_SLOT;
    private int dirtyMaxSlot = NO_SLOT;

    public ChaosEngineBlockTable(int initialCapacity) {
        this.capacity = Math.max(256, initialCapacity);
        this.mirror = MemoryUtil.memAlloc(this.capacity * ChaosGpuLayout.BLOCK_RECORD_BYTES).order(ByteOrder.nativeOrder());
        MemoryUtil.memSet(this.mirror, 0);
        this.freeSlots = new int[64];
        this.bufferId = ChaosGpu.executor().createBuffer(
                "ChaosEngineBlockTable", (long) this.capacity * ChaosGpuLayout.BLOCK_RECORD_BYTES, ChaosGpuBufferUsage.DYNAMIC);
    }

    @Override
    public ChaosGpuBuffer getBufferId() {
        return this.bufferId;
    }

    @Override
    public int getScanCount() {
        return this.highWater;
    }

    public int getCapacity() {
        return this.capacity;
    }

    @Override
    public int allocate() {
        if (this.freeCount > 0) {
            return this.freeSlots[--this.freeCount];
        }

        if (this.highWater == this.capacity) {
            grow(this.capacity + (this.capacity >> 1) + 256);
        }

        return this.highWater++;
    }

    @Override
    public void free(int slot) {
        if (slot < 0 || slot >= this.highWater) {
            return;
        }

        int base = slot * ChaosGpuLayout.BLOCK_RECORD_BYTES;
        for (int offset = 0; offset < ChaosGpuLayout.BLOCK_RECORD_BYTES; offset += Integer.BYTES) {
            this.mirror.putInt(base + offset, 0);
        }
        markDirty(slot);

        if (this.freeCount == this.freeSlots.length) {
            int[] grown = new int[this.freeSlots.length * 2];
            System.arraycopy(this.freeSlots, 0, grown, 0, this.freeSlots.length);
            this.freeSlots = grown;
        }
        this.freeSlots[this.freeCount++] = slot;
    }

    public void write(
            int slot,
            int blockX,
            int blockY,
            int blockZ,
            int drawSlot,
            float offsetX,
            float offsetY,
            float offsetZ,
            float radius,
            int poseBase,
            int bucketCount,
            int boneCount,
            float phase,
            float animSpeed,
            int tint,
            int packedLight,
            int flags,
            int faceLightWordA,
            int faceLightWordB,
            float startCycle,
            int scaleAndYaw,
            float effectX,
            float effectY,
            float effectZ,
            float effectW
    ) {
        int base = slot * ChaosGpuLayout.BLOCK_RECORD_BYTES;
        ByteBuffer buffer = this.mirror;
        buffer.putInt(base, blockX);
        buffer.putInt(base + 4, blockY);
        buffer.putInt(base + 8, blockZ);
        buffer.putInt(base + 12, drawSlot);
        buffer.putFloat(base + 16, offsetX);
        buffer.putFloat(base + 20, offsetY);
        buffer.putFloat(base + 24, offsetZ);
        buffer.putFloat(base + 28, radius);
        buffer.putInt(base + 32, poseBase);
        buffer.putInt(base + 36, bucketCount);
        buffer.putInt(base + 40, boneCount);
        buffer.putFloat(base + 44, phase);
        buffer.putInt(base + 48, tint);
        buffer.putInt(base + 52, packedLight);
        buffer.putInt(base + 56, flags);
        buffer.putFloat(base + 60, animSpeed);
        buffer.putInt(base + 64, faceLightWordA);
        buffer.putInt(base + 68, faceLightWordB);
        buffer.putFloat(base + 72, startCycle);
        buffer.putInt(base + 76, scaleAndYaw);
        buffer.putFloat(base + 80, effectX);
        buffer.putFloat(base + 84, effectY);
        buffer.putFloat(base + 88, effectZ);
        buffer.putFloat(base + 92, effectW);
        markDirty(slot);
    }

    public static int packScaleAndYaw(float scale, float yawDegrees) {
        float turns = yawDegrees / 360.0f;
        turns -= (float) Math.floor(turns);
        int yaw = Math.round(turns * 65536.0f) & 0xFFFF;
        return (yaw << 16) | toHalf(scale);
    }

    private static int toHalf(float value) {
        int bits = Float.floatToIntBits(value);
        int sign = (bits >>> 16) & 0x8000;
        int rounded = (bits & 0x7FFFFFFF) + 0x1000;
        if (rounded >= 0x47800000) {
            return sign | 0x7BFF;
        }
        if (rounded >= 0x38800000) {
            return sign | ((rounded - 0x38000000) >>> 13);
        }
        if (rounded < 0x33000000) {
            return sign;
        }
        int exponent = (bits & 0x7FFFFFFF) >>> 23;
        return sign | ((((bits & 0x7FFFFF) | 0x800000) + (0x800000 >>> (exponent - 102))) >>> (126 - exponent));
    }

    public void retrigger(int slot, float nowSeconds, float targetCycle) {
        if (slot < 0 || slot >= this.highWater) {
            return;
        }

        int base = slot * ChaosGpuLayout.BLOCK_RECORD_BYTES;
        int flags = this.mirror.getInt(base + 56);
        if ((flags & ChaosGpuLayout.BLOCK_FLAG_ACTIVE) == 0 || (flags & ChaosGpuLayout.BLOCK_FLAG_ANIM_TRIGGERED) == 0) {
            return;
        }

        float triggerTime = this.mirror.getFloat(base + 44);
        float speed = this.mirror.getFloat(base + 60);
        float startCycle = this.mirror.getFloat(base + 72);
        float previousTarget = unpackTarget(flags);
        float currentCycle = interpolateTriggeredCycle(
                startCycle, previousTarget, triggerTime, nowSeconds, speed);

        flags = (flags & ~TARGET_MASK) | packTarget(targetCycle);
        this.mirror.putFloat(base + 44, nowSeconds);
        this.mirror.putInt(base + 56, flags);
        this.mirror.putFloat(base + 72, currentCycle);
        markDirty(slot);
    }

    public static int packTarget(float cycle) {
        int quantized = Math.round(Math.max(0.0f, Math.min(1.0f, cycle)) * 65535.0f);
        return quantized << ChaosGpuLayout.BLOCK_TARGET_SHIFT;
    }

    public static float unpackTarget(int flags) {
        return (flags >>> ChaosGpuLayout.BLOCK_TARGET_SHIFT) / 65535.0f;
    }

    static float interpolateTriggeredCycle(
            float startCycle,
            float targetCycle,
            float triggerTime,
            float nowSeconds,
            float speed
    ) {
        float distance = Math.max(Math.abs(targetCycle - startCycle), 1.0e-4f);
        float progress = Math.max(0.0f, Math.min(1.0f, (nowSeconds - triggerTime) * speed / distance));
        return startCycle + (targetCycle - startCycle) * progress;
    }
    public float animationCycle(int slot, float nowSeconds) {
        int base = slot * ChaosGpuLayout.BLOCK_RECORD_BYTES;
        int flags = this.mirror.getInt(base + 56);
        float phase = this.mirror.getFloat(base + 44);
        float speed = this.mirror.getFloat(base + 60);
        if ((flags & ChaosGpuLayout.BLOCK_FLAG_ANIM_TRIGGERED) != 0) {
            float startCycle = this.mirror.getFloat(base + 72);
            float targetCycle = unpackTarget(flags);
            return interpolateTriggeredCycle(startCycle, targetCycle, phase, nowSeconds, speed);
        }
        float cycle = nowSeconds * speed + phase;
        return cycle - (float) Math.floor(cycle);
    }


    @Override
    public void writePackedLight(int slot, int packedLight) {
        this.mirror.putInt(slot * ChaosGpuLayout.BLOCK_RECORD_BYTES + 52, packedLight);
        markDirty(slot);
    }

    private void markDirty(int slot) {
        if (this.dirtyMinSlot == NO_SLOT || slot < this.dirtyMinSlot) {
            this.dirtyMinSlot = slot;
        }
        if (slot > this.dirtyMaxSlot) {
            this.dirtyMaxSlot = slot;
        }
    }

    @Override
    public boolean flush() {
        if (this.dirtyMinSlot == NO_SLOT) {
            return false;
        }

        int firstSlot = this.dirtyMinSlot;
        int lastSlot = Math.min(this.dirtyMaxSlot, this.capacity - 1);
        this.dirtyMinSlot = NO_SLOT;
        this.dirtyMaxSlot = NO_SLOT;
        if (lastSlot < firstSlot) {
            return false;
        }

        int offset = firstSlot * ChaosGpuLayout.BLOCK_RECORD_BYTES;
        int length = (lastSlot - firstSlot + 1) * ChaosGpuLayout.BLOCK_RECORD_BYTES;
        ByteBuffer slice = this.mirror.duplicate().order(ByteOrder.nativeOrder());
        slice.position(offset).limit(offset + length);
        ChaosGpu.executor().writeBuffer(this.bufferId, offset, slice);
        return true;
    }

    private void grow(int requiredCapacity) {
        int newCapacity = Math.max(requiredCapacity, this.capacity + (this.capacity >> 1) + 256);
        ByteBuffer grown = MemoryUtil.memAlloc(newCapacity * ChaosGpuLayout.BLOCK_RECORD_BYTES).order(ByteOrder.nativeOrder());
        MemoryUtil.memSet(grown, 0);
        ByteBuffer source = this.mirror.duplicate().order(ByteOrder.nativeOrder());
        source.position(0).limit(this.highWater * ChaosGpuLayout.BLOCK_RECORD_BYTES);
        grown.put(source);
        grown.clear();
        MemoryUtil.memFree(this.mirror);
        this.mirror = grown;

        ChaosGpu.executor().resizeBuffer(
                this.bufferId,
                (long) newCapacity * ChaosGpuLayout.BLOCK_RECORD_BYTES,
                (long) this.highWater * ChaosGpuLayout.BLOCK_RECORD_BYTES);
        this.capacity = newCapacity;
    }

    @Override
    public void clear() {
        MemoryUtil.memSet(this.mirror, 0);
        this.highWater = 0;
        this.freeCount = 0;
        this.dirtyMinSlot = NO_SLOT;
        this.dirtyMaxSlot = NO_SLOT;
    }

    @Override
    public void close() {
        this.bufferId.close();
        if (this.mirror != null) {
            MemoryUtil.memFree(this.mirror);
            this.mirror = null;
        }
        this.capacity = 0;
        this.highWater = 0;
        this.freeCount = 0;
    }
}
