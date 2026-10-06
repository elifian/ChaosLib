package dev.elifian.chaoslib.common.api.multipart;

import net.minecraft.world.entity.Entity;

/**
 * Headless pose evaluator used by the logical server. Implementations must not reference renderers,
 * client worlds or GPU state.
 */
@FunctionalInterface
public interface GeoMultipartPoseProvider<T extends Entity & GeoMultipartEntity> {
    void writePoses(T owner, GeoMultipartPositionWriter<T> writer, long gameTime);
}
