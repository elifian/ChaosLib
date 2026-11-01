package dev.elifian.chaoslib.common.engine.gpu;

import java.nio.FloatBuffer;
import org.joml.Matrix4fc;

public interface ChaosGpuPass extends AutoCloseable {
    void setPipeline(ChaosGpuPipeline pipeline);

    default void restorePipeline() {
    }

    void bind(ChaosGpuBindings bindings);

    void uniformInt(int slot, int value);

    void uniformInt2(int slot, int x, int y);

    void uniformInt3(int slot, int x, int y, int z);

    void uniformFloat(int slot, float value);

    void uniformFloat2(int slot, float x, float y);

    void uniformFloat3(int slot, float x, float y, float z);

    void uniformFloat4(int slot, float x, float y, float z, float w);

    void uniformFloat4Array(int slot, FloatBuffer values);

    void uniformMatrix4(int slot, Matrix4fc matrix);

    void uniformMatrix4(int slot, FloatBuffer matrix);

    default void uniformBlock(String name, int binding, ChaosGpuBuffer buffer) {
        uniformBlock(name, binding, buffer, 0L, 0L);
    }

    void uniformBlock(String name, int binding, ChaosGpuBuffer buffer, long offset, long size);

    void barrier(int barriers);

    @Override
    void close();
}
