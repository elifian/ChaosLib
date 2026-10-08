package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public interface ChaosEngineInstanceStorage extends AutoCloseable {
    ChaosGpuBuffer getBufferId();

    int getScanCount();

    int allocate();

    void free(int slot);

    void writePackedLight(int slot, int packedLight);

    boolean flush();

    void clear();

    @Override
    void close();
}
