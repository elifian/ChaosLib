package dev.elifian.chaoslib.common.engine.gpu;

public interface ChaosGpuResource extends AutoCloseable {
    String label();

    boolean isClosed();

    @Override
    void close();
}
