package dev.elifian.chaoslib.common.api.model;

import dev.elifian.chaoslib.common.api.ChaosApi;
import org.joml.Vector3d;

/** Read-only view over a locator attached to a geo bone. */
@ChaosApi.Since("2.2.0")
public interface GeoLocatorHandle {
    String getName();

    float getOffsetX();

    float getOffsetY();

    float getOffsetZ();

    float getRotX();

    float getRotY();

    float getRotZ();

    Vector3d getWorldPosition(GeoBoneHandle bone);
}
