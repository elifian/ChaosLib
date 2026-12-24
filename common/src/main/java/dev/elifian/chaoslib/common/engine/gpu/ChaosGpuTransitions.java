package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;
import java.util.Arrays;

/**
 * Resource transitions declared together through {@link ChaosGpuExecutor#transition(ChaosGpuTransitions)}. The list
 * keeps its storage across {@link #clear()}, so one held by its caller costs no allocation per frame.
 */
@ChaosApi.Since("3.1.0")
public final class ChaosGpuTransitions {
    private ChaosGpuResource[] resources = new ChaosGpuResource[8];
    private ChaosGpuAccess[] sources = new ChaosGpuAccess[8];
    private ChaosGpuAccess[] targets = new ChaosGpuAccess[8];
    private int size;

    /** Adds the transition of {@code resource}, last used as {@code from}, to its next use {@code to}. */
    public ChaosGpuTransitions add(ChaosGpuResource resource, ChaosGpuAccess from, ChaosGpuAccess to) {
        if (this.size == this.resources.length) {
            int capacity = this.size * 2;
            this.resources = Arrays.copyOf(this.resources, capacity);
            this.sources = Arrays.copyOf(this.sources, capacity);
            this.targets = Arrays.copyOf(this.targets, capacity);
        }
        this.resources[this.size] = resource;
        this.sources[this.size] = from;
        this.targets[this.size] = to;
        this.size++;
        return this;
    }

    public ChaosGpuTransitions clear() {
        Arrays.fill(this.resources, 0, this.size, null);
        this.size = 0;
        return this;
    }

    public int size() {
        return this.size;
    }

    public ChaosGpuResource resource(int index) {
        return this.resources[index];
    }

    public ChaosGpuAccess from(int index) {
        return this.sources[index];
    }

    public ChaosGpuAccess to(int index) {
        return this.targets[index];
    }
}
