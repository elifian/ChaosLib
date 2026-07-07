package dev.elifian.chaoslib.multipart.interaction;

import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import net.minecraft.util.math.Vec3d;

public record GeoMultipartHitResult(GeoEntityPart<?> part, Vec3d hitPos, double distanceSquared) {
}
