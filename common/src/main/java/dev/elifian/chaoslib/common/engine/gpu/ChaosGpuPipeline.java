package dev.elifian.chaoslib.common.engine.gpu;

import java.util.List;

public interface ChaosGpuPipeline extends ChaosGpuResource {
    boolean isCompute();

    int uniform(String name);

    List<String> uniformNames();
}
