package dev.elifian.chaoslib.common.cache.object;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.joml.Vector3d;

/** @param isDoubleSided whether the engine's retained scene, which culls back faces, draws the faces from inside too */
@ClientOnly
public record GeoCube(GeoQuad[] quads, Vector3d pivot, Vector3d rotation, Vector3d size, double inflate, boolean mirror, boolean isDoubleSided) {
    public GeoCube(GeoQuad[] quads, Vector3d pivot, Vector3d rotation, Vector3d size, double inflate, boolean mirror) {
        this(quads, pivot, rotation, size, inflate, mirror, false);
    }
}
