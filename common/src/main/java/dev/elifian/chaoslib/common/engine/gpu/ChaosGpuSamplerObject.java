package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Sampler bound to a texture unit with {@link ChaosGpuBindings#sampler(int, ChaosGpuSamplerObject)}; while bound it
 * overrides the sampler state of whatever texture sits on that unit.
 */
@ChaosApi.Since("3.1.0")
public interface ChaosGpuSamplerObject extends ChaosGpuResource {
    ChaosGpuSamplerDescriptor descriptor();
}
