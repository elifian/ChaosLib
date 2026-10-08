package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBarrier;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuComputePass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuDepthTarget;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
final class ChaosEngineHiZ implements AutoCloseable {

    private static final String REDUCE_SHADER = "assets/chaoslib/shaders/internal/engine/hiz_reduce.comp";

    private final ChaosGpuPipeline program;
    private final int fromDepthUniform;
    private final int sourceSizeUniform;
    private final int depthSamplerUniform;
    private final ChaosGpuBindings bindings = new ChaosGpuBindings();
    private ChaosGpuTexture texture;
    private int width;
    private int height;
    private int levels;
    private int depthWidth;
    private int depthHeight;

    ChaosEngineHiZ() {
        this.program = ChaosGpu.executor().createPipeline(ChaosGpuPipelineDescriptor.compute(
                "ChaosEngineHiZ.reduce", ChaosGpuShaderSource.resource(REDUCE_SHADER)));
        this.fromDepthUniform = this.program.uniform("FromDepth");
        this.sourceSizeUniform = this.program.uniform("SourceSize");
        this.depthSamplerUniform = this.program.uniform("DepthSampler");
    }

    boolean build(ChaosGpuComputePass pass) {
        ChaosGpuDepthTarget depth = ChaosGpu.executor().currentDepthTarget();
        if (depth == null) {
            return false;
        }

        int sourceWidth = depth.width();
        int sourceHeight = depth.height();
        if (sourceWidth < 2 || sourceHeight < 2 || depth.compareEnabled()) {
            return false;
        }
        ensureTexture(sourceWidth, sourceHeight);

        pass.bind(this.bindings.clear().texture2D(ChaosGpuLayout.UNIT_ENGINE_HIZ, depth.texture()));
        pass.setPipeline(this.program);
        pass.uniformInt(this.depthSamplerUniform, ChaosGpuLayout.UNIT_ENGINE_HIZ);
        int levelWidth = sourceWidth;
        int levelHeight = sourceHeight;
        int targetWidth = this.width;
        int targetHeight = this.height;
        for (int level = 0; level < this.levels; level++) {
            pass.uniformInt(this.fromDepthUniform, level == 0 ? 1 : 0);
            pass.uniformInt2(this.sourceSizeUniform, levelWidth, levelHeight);
            pass.bind(this.bindings.clear()
                    .image(0, this.texture, Math.max(level - 1, 0), false, ChaosGpuTextureFormat.R32F)
                    .image(1, this.texture, level, true, ChaosGpuTextureFormat.R32F));
            pass.dispatch((targetWidth + ChaosGpuLayout.WORKGROUP_HIZ - 1) / ChaosGpuLayout.WORKGROUP_HIZ,
                    (targetHeight + ChaosGpuLayout.WORKGROUP_HIZ - 1) / ChaosGpuLayout.WORKGROUP_HIZ, 1);
            levelWidth = targetWidth;
            levelHeight = targetHeight;
            targetWidth = Math.max(targetWidth / 2, 1);
            targetHeight = Math.max(targetHeight / 2, 1);
            pass.barrier(ChaosGpuBarrier.SHADER_IMAGE_ACCESS | ChaosGpuBarrier.TEXTURE_FETCH);
        }
        pass.bind(this.bindings.clear()
                .image(0, null, 0, false, ChaosGpuTextureFormat.R32F)
                .image(1, null, 0, true, ChaosGpuTextureFormat.R32F)
                .texture2D(ChaosGpuLayout.UNIT_ENGINE_HIZ, this.texture));
        ChaosGpu.executor().checkErrors("ChaosEngineHiZ.build");
        return true;
    }

    int levels() {
        return this.levels;
    }

    float scaleX() {
        return this.depthWidth * 0.5f;
    }

    float scaleY() {
        return this.depthHeight * 0.5f;
    }

    private void ensureTexture(int sourceWidth, int sourceHeight) {
        if (this.texture != null && sourceWidth == this.depthWidth && sourceHeight == this.depthHeight) {
            return;
        }
        if (this.texture != null) {
            this.texture.close();
        }
        this.depthWidth = sourceWidth;
        this.depthHeight = sourceHeight;
        this.width = Integer.highestOneBit(Math.max(sourceWidth - 1, 1));
        this.height = Integer.highestOneBit(Math.max(sourceHeight - 1, 1));
        this.levels = 32 - Integer.numberOfLeadingZeros(Math.max(this.width, this.height));
        this.texture = ChaosGpu.executor().createTexture2D(
                "ChaosEngineHiZ.pyramid", ChaosGpuTextureFormat.R32F, this.width, this.height, this.levels);
    }

    @Override
    public void close() {
        if (this.texture != null) {
            this.texture.close();
            this.texture = null;
        }
        this.program.close();
    }
}
