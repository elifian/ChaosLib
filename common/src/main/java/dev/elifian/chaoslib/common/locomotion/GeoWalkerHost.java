package dev.elifian.chaoslib.common.locomotion;

import dev.elifian.chaoslib.common.api.locomotion.GeoGait;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerSteering;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3dc;

interface GeoWalkerHost {
    @Nullable Hit clip(Vector3dc from, Vector3dc to);

    boolean isSolid(Vector3dc point);

    GeoGait gait();

    void steer(GeoWalkerSteering steering);

    void footStep(Vector3dc position, Vector3dc down);

    record Hit(Vector3d position, Vector3d normal, boolean inside) {
    }
}
