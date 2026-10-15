package dev.elifian.chaoslib.common.engine.gpu;

import java.util.Arrays;

public final class ChaosGpuBindings {
    public enum Kind {
        STORAGE,
        UNIFORM,
        TEXTURE_BUFFER,
        TEXTURE_1D,
        TEXTURE_2D,
        TEXTURE_3D,
        IMAGE,
        FEEDBACK
    }

    private Kind[] kinds = new Kind[8];
    private int[] slots = new int[8];
    private ChaosGpuResource[] resources = new ChaosGpuResource[8];
    private int[] levels = new int[8];
    private boolean[] writes = new boolean[8];
    private ChaosGpuTextureFormat[] formats = new ChaosGpuTextureFormat[8];
    private int size;

    public ChaosGpuBindings clear() {
        Arrays.fill(this.resources, 0, this.size, null);
        this.size = 0;
        return this;
    }

    public ChaosGpuBindings storage(int binding, ChaosGpuBuffer buffer) {
        return add(Kind.STORAGE, binding, buffer, 0, false, null);
    }

    public ChaosGpuBindings uniform(int binding, ChaosGpuBuffer buffer) {
        return add(Kind.UNIFORM, binding, buffer, 0, false, null);
    }

    public ChaosGpuBindings textureBuffer(int unit, ChaosGpuTexture texture) {
        return add(Kind.TEXTURE_BUFFER, unit, texture, 0, false, null);
    }

    public ChaosGpuBindings texture1D(int unit, ChaosGpuTexture texture) {
        return add(Kind.TEXTURE_1D, unit, texture, 0, false, null);
    }

    public ChaosGpuBindings texture2D(int unit, ChaosGpuTexture texture) {
        return add(Kind.TEXTURE_2D, unit, texture, 0, false, null);
    }

    public ChaosGpuBindings texture3D(int unit, ChaosGpuTexture texture) {
        return add(Kind.TEXTURE_3D, unit, texture, 0, false, null);
    }

    public ChaosGpuBindings image(int unit, ChaosGpuTexture texture, int level, boolean write,
            ChaosGpuTextureFormat format) {
        return add(Kind.IMAGE, unit, texture, level, write, format);
    }

    public ChaosGpuBindings feedback(int index, ChaosGpuBuffer buffer) {
        return add(Kind.FEEDBACK, index, buffer, 0, false, null);
    }

    public int size() {
        return this.size;
    }

    public Kind kind(int index) {
        return this.kinds[index];
    }

    public int slot(int index) {
        return this.slots[index];
    }

    public ChaosGpuResource resource(int index) {
        return this.resources[index];
    }

    public int level(int index) {
        return this.levels[index];
    }

    public boolean write(int index) {
        return this.writes[index];
    }

    public ChaosGpuTextureFormat format(int index) {
        return this.formats[index];
    }

    private ChaosGpuBindings add(Kind kind, int slot, ChaosGpuResource resource, int level, boolean write,
                                 ChaosGpuTextureFormat format) {
        if (this.size == this.kinds.length) {
            int capacity = this.size * 2;
            this.kinds = Arrays.copyOf(this.kinds, capacity);
            this.slots = Arrays.copyOf(this.slots, capacity);
            this.resources = Arrays.copyOf(this.resources, capacity);
            this.levels = Arrays.copyOf(this.levels, capacity);
            this.writes = Arrays.copyOf(this.writes, capacity);
            this.formats = Arrays.copyOf(this.formats, capacity);
        }
        int index = this.size++;
        this.kinds[index] = kind;
        this.slots[index] = slot;
        this.resources[index] = resource;
        this.levels[index] = level;
        this.writes[index] = write;
        this.formats[index] = format;
        return this;
    }
}
