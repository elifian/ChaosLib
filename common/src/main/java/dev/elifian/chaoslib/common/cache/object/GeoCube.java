package dev.elifian.chaoslib.common.cache.object;


import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.joml.Vector3d;

@ClientOnly
public record GeoCube(GeoQuad[] quads, Vector3d pivot, Vector3d rotation, Vector3d size, double inflate,
                      boolean mirror) {
}
