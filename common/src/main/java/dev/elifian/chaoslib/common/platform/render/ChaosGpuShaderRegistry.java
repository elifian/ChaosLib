//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.platform.render;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.platform.ClientOnly;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@ClientOnly
public final class ChaosGpuShaderRegistry implements ChaosShaderRegistry {
    private final List<ChaosGpuPipeline> pipelines = new ArrayList<>();
    private boolean releaseRegistered;

    @Override
    public void register(ChaosGpuPipelineDescriptor descriptor, Consumer<ChaosGpuPipeline> onLoaded) {
        ChaosGpuPipeline pipeline = ChaosGpu.executor().createPipeline(descriptor);
        this.pipelines.add(pipeline);
        onLoaded.accept(pipeline);
    }

    public void reload(List<Consumer<ChaosShaderRegistry>> callbacks) {
        if (!this.releaseRegistered) {
            ChaosGpu.onDeviceClose(this::close);
            this.releaseRegistered = true;
        }
        close();
        callbacks.forEach(callback -> callback.accept(this));
    }

    private void close() {
        this.pipelines.forEach(ChaosGpuPipeline::close);
        this.pipelines.clear();
    }
}
