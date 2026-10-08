package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPass;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumVisibility;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.multiplayer.ClientLevel;
import org.lwjgl.system.MemoryUtil;

import java.nio.IntBuffer;

@ClientOnly
public final class ChaosEngineSectionVisibility implements AutoCloseable {
    private static final double SODIUM_PADDING_INSET = 0.5 + 1.0e-3;

    private final ChaosGpuBindings bindings = new ChaosGpuBindings();
    private ChaosGpuBuffer bufferId;
    private int capacityWords;
    private IntBuffer hidden;
    private IntBuffer evaluated;
    private int usedWords;
    private boolean active;
    private int originX;
    private int originY;
    private int originZ;
    private int sizeX;
    private int sizeY;
    private int sizeZ;

    public ChaosEngineSectionVisibility() {
        this.capacityWords = 1;
        this.bufferId = ChaosGpu.executor().createBuffer("ChaosEngineSectionVisibility", Integer.BYTES,
                ChaosGpuBufferUsage.DYNAMIC);
        this.hidden = MemoryUtil.memAllocInt(1);
        this.evaluated = MemoryUtil.memAllocInt(1);
    }

    public boolean begin(double cameraX, double cameraZ, ClientLevel level, float maxDistanceBlocks) {
        this.active = level != null && ChaosSodiumVisibility.isAvailable();
        if (!this.active) {
            return false;
        }
        int radius = (int) Math.ceil(maxDistanceBlocks / 16.0f) + 1;
        this.sizeX = radius * 2 + 1;
        this.sizeZ = this.sizeX;
        this.sizeY = level.getSectionsCount();
        this.originX = (((int) Math.floor(cameraX)) >> 4) - radius;
        this.originY = level.getMinSection();
        this.originZ = (((int) Math.floor(cameraZ)) >> 4) - radius;
        this.usedWords = (this.sizeX * this.sizeY * this.sizeZ + 31) >>> 5;
        ensureCapacity(this.usedWords);
        MemoryUtil.memSet(this.hidden, 0);
        MemoryUtil.memSet(this.evaluated, 0);
        return true;
    }

    public void markSection(int sectionX, int sectionY, int sectionZ) {
        int bit = bitIndex(sectionX, sectionY, sectionZ);
        if (bit < 0 || isSet(this.evaluated, bit)) {
            return;
        }
        double minX = sectionX * 16.0;
        double minY = sectionY * 16.0;
        double minZ = sectionZ * 16.0;
        double inset = SODIUM_PADDING_INSET;
        boolean visible = ChaosSodiumVisibility.isBoxVisible(minX + inset, minY + inset, minZ + inset,
                minX + 16.0 - inset, minY + 16.0 - inset, minZ + 16.0 - inset);
        record(bit, visible);
    }

    public void markSphere(double x, double y, double z, double radius) {
        int bit = bitIndex(((int) Math.floor(x)) >> 4, ((int) Math.floor(y)) >> 4, ((int) Math.floor(z)) >> 4);
        if (bit < 0 || (isSet(this.evaluated, bit) && !isSet(this.hidden, bit))) {
            return;
        }
        boolean visible = ChaosSodiumVisibility.isBoxVisible(
                x - radius, y - radius, z - radius, x + radius, y + radius, z + radius);
        if (visible) {
            clear(this.hidden, bit);
            set(this.evaluated, bit);
        } else if (!isSet(this.evaluated, bit)) {
            record(bit, false);
        }
    }

    void deactivate() {
        this.active = false;
    }

    void apply(ChaosGpuPass pass, int binding, int enabledLocation, int originLocation, int sizeLocation) {
        pass.uniformInt(enabledLocation, this.active ? 1 : 0);
        if (this.active) {
            this.hidden.clear().limit(this.usedWords);
            ChaosGpu.executor().writeBuffer(this.bufferId, 0L, this.hidden);
            this.hidden.clear();
            pass.uniformInt3(originLocation, this.originX, this.originY, this.originZ);
            pass.uniformInt3(sizeLocation, this.sizeX, this.sizeY, this.sizeZ);
        }
        pass.bind(this.bindings.clear().storage(binding, this.bufferId));
    }

    private void record(int bit, boolean visible) {
        set(this.evaluated, bit);
        if (!visible) {
            set(this.hidden, bit);
        }
    }

    private int bitIndex(int sectionX, int sectionY, int sectionZ) {
        int x = sectionX - this.originX;
        int y = sectionY - this.originY;
        int z = sectionZ - this.originZ;
        if (!this.active || x < 0 || y < 0 || z < 0 || x >= this.sizeX || y >= this.sizeY || z >= this.sizeZ) {
            return -1;
        }
        return (y * this.sizeZ + z) * this.sizeX + x;
    }

    private void ensureCapacity(int words) {
        if (words <= this.capacityWords) {
            this.hidden.clear().limit(words);
            this.evaluated.clear().limit(words);
            return;
        }
        int capacity = Math.max(words, this.capacityWords * 2);
        MemoryUtil.memFree(this.hidden);
        MemoryUtil.memFree(this.evaluated);
        this.hidden = MemoryUtil.memAllocInt(capacity);
        this.evaluated = MemoryUtil.memAllocInt(capacity);
        this.hidden.limit(words);
        this.evaluated.limit(words);
        ChaosGpu.executor().resizeBuffer(this.bufferId, (long) capacity * Integer.BYTES, 0L);
        this.capacityWords = capacity;
    }

    private static boolean isSet(IntBuffer bits, int bit) {
        return (bits.get(bit >>> 5) & (1 << (bit & 31))) != 0;
    }

    private static void set(IntBuffer bits, int bit) {
        bits.put(bit >>> 5, bits.get(bit >>> 5) | (1 << (bit & 31)));
    }

    private static void clear(IntBuffer bits, int bit) {
        bits.put(bit >>> 5, bits.get(bit >>> 5) & ~(1 << (bit & 31)));
    }

    @Override
    public void close() {
        this.bufferId.close();
        this.bufferId = null;
        MemoryUtil.memFree(this.hidden);
        MemoryUtil.memFree(this.evaluated);
    }
}
