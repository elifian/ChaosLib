package dev.elifian.chaoslib.common.engine.entity;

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
public final class ChaosEngineEntityTable implements ChaosEngineInstanceStorage {

    private static final int NO_SLOT = -1;

    private final ChaosGpuBuffer bufferId;
    private ByteBuffer mirror;
    private int capacity;
    private int highWater;
    private int[] freeSlots;
    private int freeCount;
    private int dirtyMinSlot = NO_SLOT;
    private int dirtyMaxSlot = NO_SLOT;

    public ChaosEngineEntityTable(int initialCapacity) {
        this.capacity = Math.max(256, initialCapacity);
        this.mirror = MemoryUtil.memAlloc(this.capacity * ChaosGpuLayout.ENTITY_RECORD_BYTES).order(ByteOrder.nativeOrder());
        MemoryUtil.memSet(this.mirror, 0);
        this.freeSlots = new int[64];
        this.bufferId = ChaosGpu.executor().createBuffer(
                "ChaosEngineEntityTable", (long) this.capacity * ChaosGpuLayout.ENTITY_RECORD_BYTES, ChaosGpuBufferUsage.DYNAMIC);
    }

    public ChaosGpuBuffer getBufferId() {
        return this.bufferId;
    }

    public int getScanCount() {
        return this.highWater;
    }

    public int getCapacity() {
        return this.capacity;
    }

    public int allocate() {
        if (this.freeCount > 0) {
            return this.freeSlots[--this.freeCount];
        }

        if (this.highWater == this.capacity) {
            grow(this.capacity + (this.capacity >> 1) + 256);
        }

        return this.highWater++;
    }

    public void free(int slot) {
        if (slot < 0 || slot >= this.highWater) {
            return;
        }

        int base = slot * ChaosGpuLayout.ENTITY_RECORD_BYTES;
        for (int offset = 0; offset < ChaosGpuLayout.ENTITY_RECORD_BYTES; offset += Integer.BYTES) {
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
            float offsetX,
            float offsetY,
            float offsetZ,
            float yaw,
            float pitch,
            int drawSlot,
            int poseBase,
            int bucketCount,
            int boneCount,
            int tint,
            int packedLight,
            float phase,
            float animSpeed,
            float radius
    ) {
        int base = slot * ChaosGpuLayout.ENTITY_RECORD_BYTES;
        ByteBuffer buffer = this.mirror;
        buffer.putInt(base, blockX);
        buffer.putInt(base + 4, blockY);
        buffer.putInt(base + 8, blockZ);
        buffer.putInt(base + 12, drawSlot);
        buffer.putFloat(base + 16, offsetX);
        buffer.putFloat(base + 20, offsetY);
        buffer.putFloat(base + 24, offsetZ);
        buffer.putFloat(base + 28, yaw);
        buffer.putInt(base + 32, blockX);
        buffer.putInt(base + 36, blockY);
        buffer.putInt(base + 40, blockZ);
        buffer.putInt(base + 44, ChaosGpuLayout.ENTITY_FLAG_ACTIVE);
        buffer.putFloat(base + 48, offsetX);
        buffer.putFloat(base + 52, offsetY);
        buffer.putFloat(base + 56, offsetZ);
        buffer.putFloat(base + 60, yaw);
        buffer.putInt(base + 64, poseBase);
        buffer.putInt(base + 68, bucketCount);
        buffer.putInt(base + 72, boneCount);
        buffer.putInt(base + 76, tint);
        buffer.putInt(base + 80, packedLight);
        buffer.putFloat(base + 84, phase);
        buffer.putFloat(base + 88, animSpeed);
        buffer.putFloat(base + 92, radius);
        buffer.putFloat(base + 96, pitch);
        buffer.putFloat(base + 100, pitch);
        buffer.putInt(base + 112, 0);
        buffer.putFloat(base + 128, 0.0f);
        buffer.putFloat(base + 132, 0.0f);
        buffer.putFloat(base + 136, 0.0f);
        buffer.putFloat(base + 140, 0.0f);
        buffer.putFloat(base + 116, 0.0f);
        buffer.putFloat(base + 120, 0.0f);
        markDirty(slot);
    }

    public void tick(
            int slot,
            int blockX,
            int blockY,
            int blockZ,
            float offsetX,
            float offsetY,
            float offsetZ,
            float yaw,
            float pitch
    ) {
        int base = slot * ChaosGpuLayout.ENTITY_RECORD_BYTES;
        ByteBuffer buffer = this.mirror;
        buffer.putInt(base, buffer.getInt(base + 32));
        buffer.putInt(base + 4, buffer.getInt(base + 36));
        buffer.putInt(base + 8, buffer.getInt(base + 40));
        buffer.putFloat(base + 16, buffer.getFloat(base + 48));
        buffer.putFloat(base + 20, buffer.getFloat(base + 52));
        buffer.putFloat(base + 24, buffer.getFloat(base + 56));
        buffer.putFloat(base + 28, buffer.getFloat(base + 60));
        buffer.putInt(base + 32, blockX);
        buffer.putInt(base + 36, blockY);
        buffer.putInt(base + 40, blockZ);
        buffer.putFloat(base + 48, offsetX);
        buffer.putFloat(base + 52, offsetY);
        buffer.putFloat(base + 56, offsetZ);
        buffer.putFloat(base + 60, yaw);
        buffer.putFloat(base + 96, buffer.getFloat(base + 100));
        buffer.putFloat(base + 100, pitch);
        markDirty(slot);
    }

    public void writePackedLight(int slot, int packedLight) {
        this.mirror.putInt(slot * ChaosGpuLayout.ENTITY_RECORD_BYTES + 80, packedLight);
        markDirty(slot);
    }

    public void writeAnimationPhase(int slot, float phase, float animSpeed) {
        int base = slot * ChaosGpuLayout.ENTITY_RECORD_BYTES;
        this.mirror.putFloat(base + 84, phase);
        this.mirror.putFloat(base + 88, animSpeed);
        markDirty(slot);
    }

    public void writePoseSlot(int slot, int poseBase, int bucketCount, int boneCount) {
        int base = slot * ChaosGpuLayout.ENTITY_RECORD_BYTES;
        this.mirror.putInt(base + 64, poseBase);
        this.mirror.putInt(base + 68, bucketCount);
        this.mirror.putInt(base + 72, boneCount);
        markDirty(slot);
    }
    public void writeEffects(
            int slot, int damageTint, float deathRoll, float deathStartSeconds, float transparency) {
        int base = slot * ChaosGpuLayout.ENTITY_RECORD_BYTES;
        ByteBuffer buffer = this.mirror;
        float storedRoll = buffer.getFloat(base + 120);
        float deathStart = deathRoll == 0.0f ? 0.0f
                : storedRoll == 0.0f ? deathStartSeconds : buffer.getFloat(base + 116);
        if (buffer.getInt(base + 112) == damageTint
                && buffer.getFloat(base + 116) == deathStart
                && storedRoll == deathRoll
                && buffer.getFloat(base + 124) == transparency) {
            return;
        }
        buffer.putInt(base + 112, damageTint);
        buffer.putFloat(base + 116, deathStart);
        buffer.putFloat(base + 120, deathRoll);
        buffer.putFloat(base + 124, transparency);
        markDirty(slot);
    }

    public void writeEffectParams(int slot, float x, float y, float z, float w) {
        int base = slot * ChaosGpuLayout.ENTITY_RECORD_BYTES;
        ByteBuffer buffer = this.mirror;
        if (buffer.getFloat(base + 128) == x && buffer.getFloat(base + 132) == y
                && buffer.getFloat(base + 136) == z && buffer.getFloat(base + 140) == w) {
            return;
        }
        buffer.putFloat(base + 128, x);
        buffer.putFloat(base + 132, y);
        buffer.putFloat(base + 136, z);
        buffer.putFloat(base + 140, w);
        markDirty(slot);
    }

    public float interpolatedPitch(int slot, float partialTick) {
        int base = slot * ChaosGpuLayout.ENTITY_RECORD_BYTES;
        float previous = this.mirror.getFloat(base + 96);
        return previous + (this.mirror.getFloat(base + 100) - previous) * partialTick;
    }

    private void markDirty(int slot) {
        if (this.dirtyMinSlot == NO_SLOT || slot < this.dirtyMinSlot) {
            this.dirtyMinSlot = slot;
        }
        if (slot > this.dirtyMaxSlot) {
            this.dirtyMaxSlot = slot;
        }
    }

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

        int offset = firstSlot * ChaosGpuLayout.ENTITY_RECORD_BYTES;
        int length = (lastSlot - firstSlot + 1) * ChaosGpuLayout.ENTITY_RECORD_BYTES;
        ByteBuffer slice = this.mirror.duplicate().order(ByteOrder.nativeOrder());
        slice.position(offset).limit(offset + length);
        ChaosGpu.executor().writeBuffer(this.bufferId, offset, slice);
        return true;
    }

    private void grow(int requiredCapacity) {
        int newCapacity = Math.max(requiredCapacity, this.capacity + (this.capacity >> 1) + 256);
        ByteBuffer grown = MemoryUtil.memAlloc(newCapacity * ChaosGpuLayout.ENTITY_RECORD_BYTES).order(ByteOrder.nativeOrder());
        MemoryUtil.memSet(grown, 0);
        ByteBuffer source = this.mirror.duplicate().order(ByteOrder.nativeOrder());
        source.position(0).limit(this.highWater * ChaosGpuLayout.ENTITY_RECORD_BYTES);
        grown.put(source);
        grown.clear();
        MemoryUtil.memFree(this.mirror);
        this.mirror = grown;

        ChaosGpu.executor().resizeBuffer(
                this.bufferId,
                (long) newCapacity * ChaosGpuLayout.ENTITY_RECORD_BYTES,
                (long) this.highWater * ChaosGpuLayout.ENTITY_RECORD_BYTES);
        this.capacity = newCapacity;
    }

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
