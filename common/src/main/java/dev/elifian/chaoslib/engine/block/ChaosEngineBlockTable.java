package dev.elifian.chaoslib.engine.block;

import dev.elifian.chaoslib.engine.ChaosEngineGl;
import dev.elifian.chaoslib.engine.ChaosEngineInstanceStorage;
import dev.elifian.chaoslib.platform.ClientOnly;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

@ClientOnly
public final class ChaosEngineBlockTable implements ChaosEngineInstanceStorage {
    public static final int RECORD_BYTES = 96;

    public static final int FLAG_ACTIVE = 1;

    public static final int FLAG_ANIM_TRIGGERED = 1 << 9;

    public static final int FLAG_ANIM_TARGET_OPEN = 1 << 10;

    private static final int NO_SLOT = -1;

    private final int bufferId;
    private ByteBuffer mirror;
    private int capacity;
    private int highWater;
    private int[] freeSlots;
    private int freeCount;
    private int dirtyMinSlot = NO_SLOT;
    private int dirtyMaxSlot = NO_SLOT;

    public ChaosEngineBlockTable(int initialCapacity) {
        this.capacity = Math.max(256, initialCapacity);
        this.mirror = MemoryUtil.memAlloc(this.capacity * RECORD_BYTES).order(ByteOrder.nativeOrder());
        MemoryUtil.memSet(this.mirror, 0);
        this.freeSlots = new int[64];
        this.bufferId = ChaosEngineGl.createStorageBuffer(
                (long) this.capacity * RECORD_BYTES, ChaosEngineGl.BufferUsage.DYNAMIC);
    }

    @Override
    public int getBufferId() {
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

        int base = slot * RECORD_BYTES;
        for (int offset = 0; offset < RECORD_BYTES; offset += Integer.BYTES) {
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
            float scale,
            float effectX,
            float effectY,
            float effectZ,
            float effectW
    ) {
        int base = slot * RECORD_BYTES;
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
        buffer.putFloat(base + 76, scale);
        buffer.putFloat(base + 80, effectX);
        buffer.putFloat(base + 84, effectY);
        buffer.putFloat(base + 88, effectZ);
        buffer.putFloat(base + 92, effectW);
        markDirty(slot);
    }

    public void retrigger(int slot, float nowSeconds, boolean targetOpen) {
        if (slot < 0 || slot >= this.highWater) {
            return;
        }

        int base = slot * RECORD_BYTES;
        int flags = this.mirror.getInt(base + 56);
        if ((flags & FLAG_ACTIVE) == 0 || (flags & FLAG_ANIM_TRIGGERED) == 0) {
            return;
        }

        float triggerTime = this.mirror.getFloat(base + 44);
        float speed = this.mirror.getFloat(base + 60);
        float startCycle = this.mirror.getFloat(base + 72);
        float previousTarget = (flags & FLAG_ANIM_TARGET_OPEN) != 0 ? 1.0f : 0.0f;
        float currentCycle = interpolateTriggeredCycle(
                startCycle, previousTarget, triggerTime, nowSeconds, speed);

        if (targetOpen) {
            flags |= FLAG_ANIM_TARGET_OPEN;
        } else {
            flags &= ~FLAG_ANIM_TARGET_OPEN;
        }
        this.mirror.putFloat(base + 44, nowSeconds);
        this.mirror.putInt(base + 56, flags);
        this.mirror.putFloat(base + 72, currentCycle);
        markDirty(slot);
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

    @Override
    public void writePackedLight(int slot, int packedLight) {
        this.mirror.putInt(slot * RECORD_BYTES + 52, packedLight);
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

        int offset = firstSlot * RECORD_BYTES;
        int length = (lastSlot - firstSlot + 1) * RECORD_BYTES;
        ByteBuffer slice = this.mirror.duplicate().order(ByteOrder.nativeOrder());
        slice.position(offset).limit(offset + length);
        ChaosEngineGl.uploadStorageRange(this.bufferId, offset, slice);
        return true;
    }

    private void grow(int requiredCapacity) {
        int newCapacity = Math.max(requiredCapacity, this.capacity + (this.capacity >> 1) + 256);
        ByteBuffer grown = MemoryUtil.memAlloc(newCapacity * RECORD_BYTES).order(ByteOrder.nativeOrder());
        MemoryUtil.memSet(grown, 0);
        ByteBuffer source = this.mirror.duplicate().order(ByteOrder.nativeOrder());
        source.position(0).limit(this.highWater * RECORD_BYTES);
        grown.put(source);
        grown.clear();
        MemoryUtil.memFree(this.mirror);
        this.mirror = grown;

        ChaosEngineGl.growStorageBuffer(
                this.bufferId,
                (long) newCapacity * RECORD_BYTES,
                (long) this.highWater * RECORD_BYTES,
                ChaosEngineGl.BufferUsage.DYNAMIC);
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
        ChaosEngineGl.deleteBuffer(this.bufferId);
        if (this.mirror != null) {
            MemoryUtil.memFree(this.mirror);
            this.mirror = null;
        }
        this.capacity = 0;
        this.highWater = 0;
        this.freeCount = 0;
    }
}
