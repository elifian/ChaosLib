package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.entity.Entity;

/**
 * Headless pose evaluator used by the logical server. Implementations must not reference renderers,
 * client worlds or GPU state.
 */
@FunctionalInterface
@ChaosApi.Since("2.2.0")
public interface GeoMultipartPoseProvider<T extends Entity & GeoMultipartEntity> {
    void writePoses(T owner, GeoMultipartPositionWriter<T> writer, long gameTime);
}
