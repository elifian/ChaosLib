package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.lwjgl.system.MemoryUtil;

@ClientOnly
public abstract class ChaosEngineSlotTable implements ChaosEngineInstanceStorage {
    private static final int MIN_CAPACITY = 256;

    private final int recordBytes;
    private final ChaosGpuBuffer bufferId;
    protected ByteBuffer mirror;
    // Upload view over the mirror, so a flush positions it instead of duplicating.
    private ByteBuffer uploadView;
    private final ChaosEngineDirtyRuns dirty;
    private final ChaosEngineDirtyRuns.Upload upload = this::upload;
    private int capacity;
    private int highWater;
    private int[] freeSlots = new int[64];
    private int freeCount;

    protected ChaosEngineSlotTable(String label, int recordBytes, int initialCapacity) {
        this.recordBytes = recordBytes;
        this.capacity = Math.max(MIN_CAPACITY, initialCapacity);
        this.mirror = MemoryUtil.memAlloc(this.capacity * recordBytes).order(ByteOrder.nativeOrder());
        MemoryUtil.memSet(this.mirror, 0);
        this.uploadView = this.mirror.duplicate().order(ByteOrder.nativeOrder());
        this.dirty = new ChaosEngineDirtyRuns(this.capacity);
        this.bufferId = ChaosGpu.executor().createBuffer(label, (long) this.capacity * recordBytes, ChaosGpuBufferUsage.DYNAMIC);
    }

    @Override
    public ChaosGpuBuffer getBufferId() {
        return this.bufferId;
    }

    @Override
    public int getScanCount() {
        return this.highWater;
    }

    protected final boolean isAllocated(int slot) {
        return slot >= 0 && slot < this.highWater;
    }

    protected final int recordOffset(int slot) {
        return slot * this.recordBytes;
    }

    @Override
    public int allocate() {
        if (this.freeCount > 0) return this.freeSlots[--this.freeCount];
        if (this.highWater == this.capacity) grow();
        return this.highWater++;
    }

    @Override
    public void free(int slot) {
        if (!isAllocated(slot)) return;
        int base = recordOffset(slot);
        for (int offset = 0; offset < this.recordBytes; offset += Integer.BYTES) this.mirror.putInt(base + offset, 0);
        markDirty(slot);
        if (this.freeCount == this.freeSlots.length) {
            int[] grown = new int[this.freeSlots.length * 2];
            System.arraycopy(this.freeSlots, 0, grown, 0, this.freeSlots.length);
            this.freeSlots = grown;
        }
        this.freeSlots[this.freeCount++] = slot;
    }

    protected final void markDirty(int slot) {
        this.dirty.mark(slot, 1);
    }

    @Override
    public boolean flush() {
        return this.dirty.flush(this.upload);
    }

    private void upload(int firstSlot, int endSlot) {
        this.uploadView.limit(recordOffset(endSlot)).position(recordOffset(firstSlot));
        ChaosGpu.executor().writeBuffer(this.bufferId, recordOffset(firstSlot), this.uploadView);
    }

    private void grow() {
        int newCapacity = this.capacity + (this.capacity >> 1) + MIN_CAPACITY;
        ByteBuffer grown = MemoryUtil.memAlloc(newCapacity * this.recordBytes).order(ByteOrder.nativeOrder());
        MemoryUtil.memSet(grown, 0);
        ByteBuffer source = this.mirror.duplicate().order(ByteOrder.nativeOrder());
        source.position(0).limit(this.highWater * this.recordBytes);
        grown.put(source);
        grown.clear();
        MemoryUtil.memFree(this.mirror);
        this.mirror = grown;
        this.uploadView = grown.duplicate().order(ByteOrder.nativeOrder());
        this.dirty.grow(newCapacity);
        ChaosGpu.executor().resizeBuffer(this.bufferId, (long) newCapacity * this.recordBytes, (long) this.highWater * this.recordBytes);
        this.capacity = newCapacity;
    }

    @Override
    public void clear() {
        MemoryUtil.memSet(this.mirror, 0);
        this.highWater = 0;
        this.freeCount = 0;
        this.dirty.clear();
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
