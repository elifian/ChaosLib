package dev.elifian.chaoslib.engine.block;

import dev.elifian.chaoslib.engine.ChaosEngineGl;
import dev.elifian.chaoslib.engine.ChaosEngineInstanceStorage;
import dev.elifian.chaoslib.platform.ClientOnly;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * The retained block instance table: one persistent GPU record per registered {@code ChaosRetainedBlock},
 * mutated only when the block itself changes.
 *
 * <p>Frames never rebuild this table. A stationary animated block is written once at section load and then
 * costs zero CPU work per frame; the culling pass and the vertex shader read the record directly.
 */
@ClientOnly
public final class ChaosEngineBlockTable implements ChaosEngineInstanceStorage {
    /** Size of one instance record in bytes; must match {@code ChaosEngineInstance} in the engine shaders. */
    public static final int RECORD_BYTES = 96;

    /** Instance is live and eligible for culling. */
    public static final int FLAG_ACTIVE = 1;

    /** Instance uses triggered (event-driven, non-looping) animation sampling instead of clock looping. */
    public static final int FLAG_ANIM_TRIGGERED = 1 << 9;

    /** Current trigger target is the "open" end of the clip (cycle 1.0) rather than the "closed" end. */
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

    /** Returns the currently allocated record capacity. */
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

    /**
     * Writes a complete instance record.
     *
     * @param blockX        integer world position, kept exact so the shader can rebase against the camera
     * @param offsetX       sub-block offset applied after the integer position
     * @param radius        bounding sphere radius used by the culling pass
     * @param poseBase      first matrix index of the model's baked pose buckets
     * @param bucketCount   number of baked phase buckets
     * @param boneCount     bones per bucket
     * @param phase         per-instance animation phase in seconds, or the initial trigger time when
     *                      {@link #FLAG_ANIM_TRIGGERED} is set in {@code flags}
     * @param animSpeed     animation playback multiplier
     * @param tint          packed RGBA8 tint
     * @param packedLight   vanilla packed lightmap coordinates, used as the flat fallback for
     *                      non-axis-aligned geometry
     * @param flags         {@link #FLAG_ACTIVE}, two bits of yaw steps at bit 1, the six-bit per-face
     *                      occlusion mask at bits 3-8, and optionally {@link #FLAG_ANIM_TRIGGERED} /
     *                      {@link #FLAG_ANIM_TARGET_OPEN}
     * @param faceLightWordA byte i (i=0..3) is the compact {@code (sky<<4)|block} light for face
     *                       [+X,-X,+Y,-Y]
     * @param faceLightWordB byte 0 is the compact light for face +Z, byte 1 for face -Z
     * @param startCycle    resting animation cycle in {@code [0, 1]} used while
     *                      {@link #FLAG_ANIM_TRIGGERED} is set; ignored otherwise
     */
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
            float startCycle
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
        buffer.putInt(base + 76, 0);
        buffer.putFloat(base + 80, 0.0f);
        buffer.putFloat(base + 84, 0.0f);
        buffer.putFloat(base + 88, 0.0f);
        buffer.putFloat(base + 92, 0.0f);
        markDirty(slot);
    }

    /**
     * Starts or reverses a triggered animation without reallocating the instance. The currently displayed
     * cycle is preserved, so reversing a lid midway through its motion does not snap to either endpoint.
     */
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
