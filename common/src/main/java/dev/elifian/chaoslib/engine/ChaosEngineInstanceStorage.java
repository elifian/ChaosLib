package dev.elifian.chaoslib.engine;

import dev.elifian.chaoslib.platform.ClientOnly;

@ClientOnly
public interface ChaosEngineInstanceStorage extends AutoCloseable {
    int getBufferId();

    int getScanCount();

    int allocate();

    void free(int slot);

    void writePackedLight(int slot, int packedLight);

    boolean flush();

    void clear();

    @Override
    void close();
}
