package dev.elifian.chaoslib.common.engine.hitbox;

import dev.elifian.chaoslib.common.api.hitbox.ChaosHitbox;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxRole;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Ray queries over resolved parts, shared by blocks, entities, the client pick and the server checks. */
public final class ChaosHitboxRays {
    private ChaosHitboxRays() {
    }

    /**
     * Nearest part with the role that the segment enters; tolerance grows every box on each side, for checks that
     * replay a ray the client already resolved. A null role accepts every part.
     */
    public static Optional<Hit> nearest(List<ChaosHitbox> parts, @Nullable ChaosHitboxRole role, Vec3 from, Vec3 to, double tolerance) {
        Hit best = null;
        for (ChaosHitbox part : parts) {
            if (role != null && !part.has(role)) continue;
            ChaosHitbox tested = tolerance > 0.0d ? new ChaosHitbox(part.name(), part.pose(), part.width() + tolerance * 2.0d, part.height() + tolerance * 2.0d, part.depth() + tolerance * 2.0d, part.roles(), part.damageFactor()) : part;
            Optional<Vec3> location = tested.raycast(from, to);
            if (location.isEmpty()) continue;
            double distance = from.distanceToSqr(location.get());
            if (best == null || distance < best.distanceSqr()) best = new Hit(part, location.get(), distance);
        }
        return Optional.ofNullable(best);
    }

    public static boolean covers(List<ChaosHitbox> parts, ChaosHitboxRole role) {
        for (ChaosHitbox part : parts) {
            if (part.has(role)) return true;
        }
        return false;
    }

    /** World direction of the part's face nearest to a point on its surface. */
    public static Direction face(ChaosHitbox part, Vec3 location) {
        Quaternionf rotation = new Quaternionf(part.pose().qx(), part.pose().qy(), part.pose().qz(), part.pose().qw());
        Vector3f local = rotation.conjugate(new Quaternionf()).transform(new Vector3f((float) (location.x - part.pose().x()), (float) (location.y - part.pose().y()), (float) (location.z - part.pose().z())));
        double x = Math.abs(local.x) / Math.max(part.width() * 0.5d, 1.0E-6d);
        double y = Math.abs(local.y) / Math.max(part.height() * 0.5d, 1.0E-6d);
        double z = Math.abs(local.z) / Math.max(part.depth() * 0.5d, 1.0E-6d);
        Vector3f normal;
        if (x >= y && x >= z) normal = new Vector3f(Math.signum(local.x), 0.0f, 0.0f);
        else if (y >= z) normal = new Vector3f(0.0f, Math.signum(local.y), 0.0f);
        else normal = new Vector3f(0.0f, 0.0f, Math.signum(local.z));
        rotation.transform(normal);
        return nearestDirection(normal);
    }

    public record Hit(ChaosHitbox part, Vec3 location, double distanceSqr) {
    }

//#if MC >= 26.3
    //$$ private static Direction nearestDirection(Vector3f normal) {
        //$$ return Direction.getApproximateNearest(normal.x, normal.y, normal.z);
    //$$ }
//#else
    private static Direction nearestDirection(Vector3f normal) {
        return Direction.getNearest(normal.x, normal.y, normal.z);
    }
//#endif
}
