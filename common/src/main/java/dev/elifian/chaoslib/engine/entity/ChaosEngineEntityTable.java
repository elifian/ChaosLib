package dev.elifian.chaoslib.engine.entity;

import dev.elifian.chaoslib.engine.ChaosEngineGl;
import dev.elifian.chaoslib.engine.ChaosEngineInstanceStorage;
import dev.elifian.chaoslib.platform.ClientOnly;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * The retained entity instance table: one persistent GPU record per registered entity, mutated only on the
 * client tick that actually moves it.
 *
 * <p>Every record carries both the previous and current tick's position/yaw/pitch, so the vertex shader can
 * interpolate the partial tick itself instead of Java recomputing and re-uploading a matrix every frame.
 * A moving entity therefore costs one small write per client tick (20/s), not one per render frame, and a
 * stationary one costs nothing once written.
 */
@ClientOnly
public final class ChaosEngineEntityTable implements ChaosEngineInstanceStorage {
    /** Size of one instance record in bytes; must match {@code ChaosEngineEntityInstance} in the shaders. */
    public static final int RECORD_BYTES = 144;

    /** Instance is live and eligible for culling. */
    public static final int FLAG_ACTIVE = 1;

    private static final int NO_SLOT = -1;

    private final int bufferId;
    private ByteBuffer mirror;
    private int capacity;
    private int highWater;
    private int[] freeSlots;
    private int freeCount;
    private int dirtyMinSlot = NO_SLOT;
    private int dirtyMaxSlot = NO_SLOT;

    public ChaosEngineEntityTable(int initialCapacity) {
        this.capacity = Math.max(256, initialCapacity);
        this.mirror = MemoryUtil.memAlloc(this.capacity * RECORD_BYTES).order(ByteOrder.nativeOrder());
        MemoryUtil.memSet(this.mirror, 0);
        this.freeSlots = new int[64];
        this.bufferId = ChaosEngineGl.createStorageBuffer(
                (long) this.capacity * RECORD_BYTES, ChaosEngineGl.BufferUsage.DYNAMIC);
    }

    /** Returns the shader storage buffer holding the instance records. */
    public int getBufferId() {
        return this.bufferId;
    }

    /** Returns the number of record slots the culling pass must scan. */
    public int getScanCount() {
        return this.highWater;
    }

    /** Returns the currently allocated record capacity. */
    public int getCapacity() {
        return this.capacity;
    }

    /** Reserves a stable slot. The record is inactive until {@link #write} is called. */
    public int allocate() {
        if (this.freeCount > 0) {
            return this.freeSlots[--this.freeCount];
        }

        if (this.highWater == this.capacity) {
            grow(this.capacity + (this.capacity >> 1) + 256);
        }

        return this.highWater++;
    }

    /** Releases a slot, deactivating its record so the culling pass rejects it. */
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
     * Writes a complete instance record, seeding both previous and current tick fields with the same
     * position/yaw so the first rendered frame never interpolates from stale storage.
     */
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
        int base = slot * RECORD_BYTES;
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
        buffer.putInt(base + 44, FLAG_ACTIVE);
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

    /** Advances one tick, preserving the previous position/yaw/pitch for shader interpolation. */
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
        int base = slot * RECORD_BYTES;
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


    /** Updates only the lightmap of a live record, used when the section around the entity relights. */
    public void writePackedLight(int slot, int packedLight) {
        this.mirror.putInt(slot * RECORD_BYTES + 80, packedLight);
        markDirty(slot);
    }

    /**
     * Updates only the GPU animation-clock anchor and speed of a live record, without touching position,
     * yaw, pitch or light. Used to re-anchor a multipart entity's mesh phase to its tick-clocked hitbox
     * controller every tick, instead of only once at registration, so the two never drift apart.
     */
    public void writeAnimationPhase(int slot, float phase, float animSpeed) {
        int base = slot * RECORD_BYTES;
        this.mirror.putFloat(base + 84, phase);
        this.mirror.putFloat(base + 88, animSpeed);
        markDirty(slot);
    }

    /**
     * Updates only the pose-bank pointer of a live record - {@code poseBase}, {@code bucketCount} and
     * {@code boneCount} - without touching position, light or animation clock. Used to repoint a
     * transitioning instance between its transient blend slot and the permanent pose bank as a clip
     * cross-fade starts and finishes.
     */
    public void writePoseSlot(int slot, int poseBase, int bucketCount, int boneCount) {
        int base = slot * RECORD_BYTES;
        this.mirror.putInt(base + 64, poseBase);
        this.mirror.putInt(base + 68, bucketCount);
        this.mirror.putInt(base + 72, boneCount);
        markDirty(slot);
    }
    /**
     * Updates the hurt/death effects of a live record, uploading only when something changed. The death
     * start is latched on the first dying write and kept until the roll returns to zero, so the shader's
     * tip-over animation never restarts mid-fall.
     *
     * @param damageTint      ARGB colour mixed over the model, alpha = strength; {@code 0} for none
     * @param deathRoll       radians the body tips over while dying; {@code 0} while alive
     * @param deathStartSeconds engine time the death began, used only when the record was not dying yet
     * @param transparency    {@code 1 - opacity}; stored inverted so a zeroed record is opaque
     */
    public void writeEffects(
            int slot, int damageTint, float deathRoll, float deathStartSeconds, float transparency) {
        int base = slot * RECORD_BYTES;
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

    /** Writes the four {@code ChaosShaderEffect} parameters of a live instance. */
    public void writeEffectParams(int slot, float x, float y, float z, float w) {
        int base = slot * RECORD_BYTES;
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

    /** Root pitch in radians, interpolated between the last two ticks exactly as {@code entity_draw.vsh} does. */
    public float interpolatedPitch(int slot, float partialTick) {
        int base = slot * RECORD_BYTES;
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

    /** Uploads the coalesced dirty span. Returns {@code true} when an upload happened. */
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

    /** Drops every allocation without releasing GPU storage. */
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
