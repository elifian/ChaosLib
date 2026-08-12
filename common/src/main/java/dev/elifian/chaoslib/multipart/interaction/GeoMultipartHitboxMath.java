package dev.elifian.chaoslib.multipart.interaction;

import dev.elifian.chaoslib.api.multipart.GeoMultipartSweepResult;
import dev.elifian.chaoslib.api.multipart.GeoTrackedBonePose;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Optional;

/**
 * Separating-axis math for oriented multipart hitboxes.
 * <p>
 * Overlap, sweep and penetration run for every part of every nearby owner on every movement step, so
 * they work on plain doubles in reusable per-thread buffers instead of allocating vectors per axis.
 */
public final class GeoMultipartHitboxMath {
    private static final double SAT_EPSILON = 1.0E-6d;
    private static final double SWEEP_EPSILON = 1.0E-9d;
    private static final double MIN_SUPPORT_FOOTPRINT = 1.0E-3d;
    private static final int MAX_AXES = 15;
    private static final ThreadLocal<double[]> AXIS_BUFFER = ThreadLocal.withInitial(() -> new double[MAX_AXES * 3]);
    private static final ThreadLocal<double[]> MATRIX_BUFFER = ThreadLocal.withInitial(() -> new double[9]);

    private GeoMultipartHitboxMath() {
    }

    public static Optional<Vec3> raycast(GeoTrackedBonePose pose, double width, double height, double depth, Vec3 from, Vec3 to) {
        Quaternionf inverseRotation = new Quaternionf(pose.rotation()).conjugate();
        Vec3 center = pose.position();
        Vec3 localFrom = toLocalSpace(from.subtract(center), inverseRotation);
        Vec3 localTo = toLocalSpace(to.subtract(center), inverseRotation);
        Optional<Vec3> localHit = new AABB(
                -width * 0.5d,
                -height * 0.5d,
                -depth * 0.5d,
                width * 0.5d,
                height * 0.5d,
                depth * 0.5d
        ).clip(localFrom, localTo);
        if (localHit.isEmpty()) {
            return Optional.empty();
        }

        Vector3f localHitVector = new Vector3f((float) localHit.get().x, (float) localHit.get().y, (float) localHit.get().z);
        pose.rotation().transform(localHitVector);
        return Optional.of(center.add(localHitVector.x, localHitVector.y, localHitVector.z));
    }

    public static boolean containsPoint(GeoTrackedBonePose pose, double width, double height, double depth, Vec3 point) {
        double[] matrix = rotationMatrix(pose);
        double offsetX = point.x - pose.x();
        double offsetY = point.y - pose.y();
        double offsetZ = point.z - pose.z();
        double localX = matrix[0] * offsetX + matrix[3] * offsetY + matrix[6] * offsetZ;
        double localY = matrix[1] * offsetX + matrix[4] * offsetY + matrix[7] * offsetZ;
        double localZ = matrix[2] * offsetX + matrix[5] * offsetY + matrix[8] * offsetZ;
        return Math.abs(localX) <= width * 0.5d
                && Math.abs(localY) <= height * 0.5d
                && Math.abs(localZ) <= depth * 0.5d;
    }

    /**
     * Returns the first contact of an axis-aligned box swept along {@code movement} against an oriented
     * hitbox, or empty when the two never touch.
     * <p>
     * {@code movement} is the movement of the box <em>relative</em> to the hitbox, so a hitbox that moves
     * into a standing entity produces a contact just like an entity walking into a still hitbox.
     */
    public static Optional<GeoMultipartSweepResult> sweepAabbAgainstOrientedBox(
            GeoTrackedBonePose pose,
            double width,
            double height,
            double depth,
            Vec3 aabbCenter,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ,
            Vec3 movement
    ) {
        double[] matrix = rotationMatrix(pose);
        double[] axes = AXIS_BUFFER.get();
        int axisCount = fillSeparatingAxes(axes, matrix);

        double offsetX = pose.x() - aabbCenter.x;
        double offsetY = pose.y() - aabbCenter.y;
        double offsetZ = pose.z() - aabbCenter.z;

        double enterTime = Double.NEGATIVE_INFINITY;
        double exitTime = Double.POSITIVE_INFINITY;
        int enterAxis = -1;
        double enterDistance = 0.0d;

        for (int axis = 0; axis < axisCount; axis++) {
            int index = axis * 3;
            double axisX = axes[index];
            double axisY = axes[index + 1];
            double axisZ = axes[index + 2];

            double radius = projectAabbRadius(axisX, axisY, axisZ, halfExtentX, halfExtentY, halfExtentZ)
                    + projectObbRadius(axisX, axisY, axisZ, matrix, width, height, depth);
            double distance = offsetX * axisX + offsetY * axisY + offsetZ * axisZ;
            double speed = movement.x * axisX + movement.y * axisY + movement.z * axisZ;

            if (Math.abs(speed) < SWEEP_EPSILON) {
                if (Math.abs(distance) > radius) {
                    return Optional.empty();
                }
                continue;
            }

            double firstTime = (distance - radius) / speed;
            double secondTime = (distance + radius) / speed;
            double axisEnter = Math.min(firstTime, secondTime);
            double axisExit = Math.max(firstTime, secondTime);

            if (axisEnter > enterTime) {
                enterTime = axisEnter;
                enterAxis = axis;
                enterDistance = distance;
            }
            exitTime = Math.min(exitTime, axisExit);

            if (enterTime > exitTime) {
                return Optional.empty();
            }
        }

        if (enterAxis < 0 || enterTime > 1.0d || exitTime < 0.0d) {
            return Optional.empty();
        }

        if (enterTime <= 0.0d) {
            Vec3 contactAxis = orientedAxis(axes, enterAxis, enterDistance);
            Vec3 penetration = penetrationVector(pose, width, height, depth, aabbCenter, halfExtentX, halfExtentY, halfExtentZ);
            Vec3 normal = penetration.lengthSqr() > SAT_EPSILON * SAT_EPSILON
                    ? penetration.normalize()
                    : contactAxis;
            if (movement.dot(normal) >= -SWEEP_EPSILON) {
                return Optional.empty();
            }
            return Optional.of(new GeoMultipartSweepResult(0.0d, normal));
        }

        return Optional.of(new GeoMultipartSweepResult(enterTime, orientedAxis(axes, enterAxis, enterDistance)));
    }

    /**
     * Returns the shortest translation that pushes an axis-aligned box out of an oriented hitbox, or
     * {@link Vec3#ZERO} when the two do not overlap.
     */
    public static Vec3 penetrationVector(
            GeoTrackedBonePose pose,
            double width,
            double height,
            double depth,
            Vec3 aabbCenter,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ
    ) {
        double[] matrix = rotationMatrix(pose);
        double[] axes = AXIS_BUFFER.get();
        int axisCount = fillSeparatingAxes(axes, matrix);

        double offsetX = pose.x() - aabbCenter.x;
        double offsetY = pose.y() - aabbCenter.y;
        double offsetZ = pose.z() - aabbCenter.z;

        double smallestOverlap = Double.POSITIVE_INFINITY;
        int smallestAxis = -1;
        double smallestDistance = 0.0d;

        for (int axis = 0; axis < axisCount; axis++) {
            int index = axis * 3;
            double axisX = axes[index];
            double axisY = axes[index + 1];
            double axisZ = axes[index + 2];

            double radius = projectAabbRadius(axisX, axisY, axisZ, halfExtentX, halfExtentY, halfExtentZ)
                    + projectObbRadius(axisX, axisY, axisZ, matrix, width, height, depth);
            double distance = offsetX * axisX + offsetY * axisY + offsetZ * axisZ;
            double overlap = radius - Math.abs(distance);
            if (overlap <= 0.0d) {
                return Vec3.ZERO;
            }

            if (overlap < smallestOverlap) {
                smallestOverlap = overlap;
                smallestAxis = axis;
                smallestDistance = distance;
            }
        }

        if (smallestAxis < 0) {
            return Vec3.ZERO;
        }

        return orientedAxis(axes, smallestAxis, smallestDistance).scale(smallestOverlap);
    }

    public static boolean intersectsAabbAndOrientedBox(
            GeoTrackedBonePose pose,
            double width,
            double height,
            double depth,
            Vec3 aabbCenter,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ
    ) {
        double[] matrix = rotationMatrix(pose);
        double[] axes = AXIS_BUFFER.get();
        int axisCount = fillSeparatingAxes(axes, matrix);

        double offsetX = pose.x() - aabbCenter.x;
        double offsetY = pose.y() - aabbCenter.y;
        double offsetZ = pose.z() - aabbCenter.z;

        for (int axis = 0; axis < axisCount; axis++) {
            int index = axis * 3;
            double axisX = axes[index];
            double axisY = axes[index + 1];
            double axisZ = axes[index + 2];

            double radius = projectAabbRadius(axisX, axisY, axisZ, halfExtentX, halfExtentY, halfExtentZ)
                    + projectObbRadius(axisX, axisY, axisZ, matrix, width, height, depth)
                    + SAT_EPSILON;
            double distance = Math.abs(offsetX * axisX + offsetY * axisY + offsetZ * axisZ);
            if (distance > radius) {
                return false;
            }
        }

        return true;
    }

    /**
     * Finds a real upward-facing OBB face directly below an axis-aligned box.
     *
     * <p>This deliberately considers only the three actual faces of the oriented box. SAT sweep
     * normals may also be world axes or edge cross-products; treating those as floor normals is what
     * makes a side/edge contact lift an entity beside a long, rotated hitbox.</p>
     */
    public static Optional<SupportSurface> findSupportSurface(
            GeoTrackedBonePose pose,
            double width,
            double height,
            double depth,
            Vec3 aabbCenter,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ,
            double probeDepth,
            double minimumNormalY
    ) {
        return findSupportSurface(
                pose,
                width,
                height,
                depth,
                aabbCenter,
                halfExtentX,
                halfExtentY,
                halfExtentZ,
                probeDepth,
                minimumNormalY,
                0.0d
        );
    }

    /**
     * Variant used while resolving a contact that may already be slightly inside the surface skin.
     */
    public static Optional<SupportSurface> findSupportSurface(
            GeoTrackedBonePose pose,
            double width,
            double height,
            double depth,
            Vec3 aabbCenter,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ,
            double probeDepth,
            double minimumNormalY,
            double maximumPenetration
    ) {
        double[] matrix = rotationMatrix(pose);
        double[] obbHalfExtents = {width * 0.5d, height * 0.5d, depth * 0.5d};
        double bestDescent = Double.POSITIVE_INFINITY;
        double bestAbsoluteDescent = Double.POSITIVE_INFINITY;
        Vec3 bestNormal = null;

        for (int faceAxis = 0; faceAxis < 3; faceAxis++) {
            int faceIndex = faceAxis * 3;
            double axisX = matrix[faceIndex];
            double axisY = matrix[faceIndex + 1];
            double axisZ = matrix[faceIndex + 2];
            double sign = axisY < 0.0d ? -1.0d : 1.0d;
            double normalX = axisX * sign;
            double normalY = axisY * sign;
            double normalZ = axisZ * sign;
            if (normalY < minimumNormalY) {
                continue;
            }

            double faceCenterX = pose.x() + normalX * obbHalfExtents[faceAxis];
            double faceCenterY = pose.y() + normalY * obbHalfExtents[faceAxis];
            double faceCenterZ = pose.z() + normalZ * obbHalfExtents[faceAxis];
            double relativeX = aabbCenter.x - faceCenterX;
            double relativeY = aabbCenter.y - faceCenterY;
            double relativeZ = aabbCenter.z - faceCenterZ;
            double aabbRadiusOnNormal = projectAabbRadius(
                    normalX, normalY, normalZ, halfExtentX, halfExtentY, halfExtentZ
            );
            double faceGap = relativeX * normalX + relativeY * normalY + relativeZ * normalZ - aabbRadiusOnNormal;
            if (faceGap < -maximumPenetration * normalY - SAT_EPSILON
                    || faceGap > probeDepth * normalY + SAT_EPSILON) {
                continue;
            }

            boolean overlapsFace = true;
            for (int tangentAxis = 0; tangentAxis < 3; tangentAxis++) {
                if (tangentAxis == faceAxis) {
                    continue;
                }
                int tangentIndex = tangentAxis * 3;
                double tangentX = matrix[tangentIndex];
                double tangentY = matrix[tangentIndex + 1];
                double tangentZ = matrix[tangentIndex + 2];
                double centerDistance = Math.abs(
                        relativeX * tangentX + relativeY * tangentY + relativeZ * tangentZ
                );
                double allowedDistance = obbHalfExtents[tangentAxis] + projectAabbRadius(
                        tangentX, tangentY, tangentZ, halfExtentX, halfExtentY, halfExtentZ
                );
                if (centerDistance > allowedDistance - MIN_SUPPORT_FOOTPRINT) {
                    overlapsFace = false;
                    break;
                }
            }
            if (!overlapsFace) {
                continue;
            }

            double descent = faceGap / normalY;
            double absoluteDescent = Math.abs(descent);
            if (bestNormal == null
                    || normalY > bestNormal.y + SAT_EPSILON
                    || (Math.abs(normalY - bestNormal.y) <= SAT_EPSILON
                    && absoluteDescent < bestAbsoluteDescent)) {
                bestDescent = descent;
                bestAbsoluteDescent = absoluteDescent;
                bestNormal = new Vec3(normalX, normalY, normalZ);
            }
        }

        return bestNormal == null ? Optional.empty() : Optional.of(new SupportSurface(bestDescent, bestNormal));
    }

    public record SupportSurface(double descent, Vec3 normal) {
    }

    /**
     * Returns how a point attached to an oriented box moved between two poses.
     *
     * <p>The supplied world point belongs to the previous pose: riders have not been carried yet when
     * the part finishes its tick. Resolving it in the current pose instead feeds the rotation backwards
     * and makes a rider drift across small animated surfaces. The same clamped local point is therefore
     * transformed from the previous pose to the current pose.</p>
     */
    public static Vec3 surfaceDeltaAtWorldPoint(
            GeoTrackedBonePose previousPose,
            GeoTrackedBonePose currentPose,
            double width,
            double height,
            double depth,
            Vec3 worldPoint
    ) {
        Quaternionf inversePreviousRotation = new Quaternionf(previousPose.rotation()).conjugate();
        Vec3 localPoint = toLocalSpace(worldPoint.subtract(previousPose.position()), inversePreviousRotation);
        double localX = clamp(localPoint.x, -width * 0.5d, width * 0.5d);
        double localY = clamp(localPoint.y, -height * 0.5d, height * 0.5d);
        double localZ = clamp(localPoint.z, -depth * 0.5d, depth * 0.5d);

        Vec3 previousWorldPoint = toWorldSpace(previousPose, localX, localY, localZ);
        Vec3 currentWorldPoint = toWorldSpace(currentPose, localX, localY, localZ);
        return currentWorldPoint.subtract(previousWorldPoint);
    }

    public static Optional<Vec3> sweepAabbAgainstOrientedBox(
            GeoTrackedBonePose pose,
            double width,
            double height,
            double depth,
            Vec3 from,
            Vec3 to,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ
    ) {
        Vec3 movement = to.subtract(from);
        Optional<GeoMultipartSweepResult> hit = sweepAabbAgainstOrientedBox(
                pose,
                width,
                height,
                depth,
                from,
                halfExtentX,
                halfExtentY,
                halfExtentZ,
                movement
        );
        return hit.map(result -> from.add(movement.scale(result.time())));
    }

    public static double facePenetrationDepthAabbAndOrientedBox(
            GeoTrackedBonePose pose,
            double width,
            double height,
            double depth,
            Vec3 aabbCenter,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ
    ) {
        return penetrationVector(pose, width, height, depth, aabbCenter, halfExtentX, halfExtentY, halfExtentZ).length();
    }

    private static Vec3 orientedAxis(double[] axes, int axis, double distanceAlongAxis) {
        int index = axis * 3;
        double sign = distanceAlongAxis > 0.0d ? -1.0d : 1.0d;
        return new Vec3(axes[index] * sign, axes[index + 1] * sign, axes[index + 2] * sign);
    }

    private static double projectAabbRadius(
            double axisX,
            double axisY,
            double axisZ,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ
    ) {
        return Math.abs(axisX) * halfExtentX + Math.abs(axisY) * halfExtentY + Math.abs(axisZ) * halfExtentZ;
    }

    private static double projectObbRadius(
            double axisX,
            double axisY,
            double axisZ,
            double[] matrix,
            double width,
            double height,
            double depth
    ) {
        double alongX = Math.abs(axisX * matrix[0] + axisY * matrix[1] + axisZ * matrix[2]) * width * 0.5d;
        double alongY = Math.abs(axisX * matrix[3] + axisY * matrix[4] + axisZ * matrix[5]) * height * 0.5d;
        double alongZ = Math.abs(axisX * matrix[6] + axisY * matrix[7] + axisZ * matrix[8]) * depth * 0.5d;
        return alongX + alongY + alongZ;
    }

    private static void fillFaceAxes(double[] axes, double[] matrix) {
        axes[0] = 1.0d;
        axes[1] = 0.0d;
        axes[2] = 0.0d;
        axes[3] = 0.0d;
        axes[4] = 1.0d;
        axes[5] = 0.0d;
        axes[6] = 0.0d;
        axes[7] = 0.0d;
        axes[8] = 1.0d;
        for (int obbAxis = 0; obbAxis < 3; obbAxis++) {
            int index = 9 + obbAxis * 3;
            int matrixIndex = obbAxis * 3;
            axes[index] = matrix[matrixIndex];
            axes[index + 1] = matrix[matrixIndex + 1];
            axes[index + 2] = matrix[matrixIndex + 2];
        }
    }

    private static int fillSeparatingAxes(double[] axes, double[] matrix) {
        fillFaceAxes(axes, matrix);
        int axisCount = 6;

        for (int worldAxis = 0; worldAxis < 3; worldAxis++) {
            double worldX = worldAxis == 0 ? 1.0d : 0.0d;
            double worldY = worldAxis == 1 ? 1.0d : 0.0d;
            double worldZ = worldAxis == 2 ? 1.0d : 0.0d;

            for (int obbAxis = 0; obbAxis < 3; obbAxis++) {
                int matrixIndex = obbAxis * 3;
                double obbX = matrix[matrixIndex];
                double obbY = matrix[matrixIndex + 1];
                double obbZ = matrix[matrixIndex + 2];
                double crossX = worldY * obbZ - worldZ * obbY;
                double crossY = worldZ * obbX - worldX * obbZ;
                double crossZ = worldX * obbY - worldY * obbX;
                double length = Math.sqrt(crossX * crossX + crossY * crossY + crossZ * crossZ);
                if (length <= SAT_EPSILON) {
                    continue;
                }

                int index = axisCount * 3;
                axes[index] = crossX / length;
                axes[index + 1] = crossY / length;
                axes[index + 2] = crossZ / length;
                axisCount++;
            }
        }

        return axisCount;
    }

    private static double[] rotationMatrix(GeoTrackedBonePose pose) {
        double qx = pose.qx();
        double qy = pose.qy();
        double qz = pose.qz();
        double qw = pose.qw();
        double lengthSquared = qx * qx + qy * qy + qz * qz + qw * qw;
        if (lengthSquared > 0.0d && Math.abs(lengthSquared - 1.0d) > 1.0E-9d) {
            double inverseLength = 1.0d / Math.sqrt(lengthSquared);
            qx *= inverseLength;
            qy *= inverseLength;
            qz *= inverseLength;
            qw *= inverseLength;
        }

        double[] matrix = MATRIX_BUFFER.get();
        matrix[0] = 1.0d - 2.0d * (qy * qy + qz * qz);
        matrix[1] = 2.0d * (qx * qy + qw * qz);
        matrix[2] = 2.0d * (qx * qz - qw * qy);
        matrix[3] = 2.0d * (qx * qy - qw * qz);
        matrix[4] = 1.0d - 2.0d * (qx * qx + qz * qz);
        matrix[5] = 2.0d * (qy * qz + qw * qx);
        matrix[6] = 2.0d * (qx * qz + qw * qy);
        matrix[7] = 2.0d * (qy * qz - qw * qx);
        matrix[8] = 1.0d - 2.0d * (qx * qx + qy * qy);
        return matrix;
    }

    private static Vec3 toLocalSpace(Vec3 worldOffset, Quaternionf inverseRotation) {
        Vector3f rotated = inverseRotation.transform(new Vector3f((float) worldOffset.x, (float) worldOffset.y, (float) worldOffset.z));
        return new Vec3(rotated.x, rotated.y, rotated.z);
    }

    private static Vec3 toWorldSpace(GeoTrackedBonePose pose, double localX, double localY, double localZ) {
        Vector3f rotated = pose.rotation().transform(new Vector3f((float) localX, (float) localY, (float) localZ));
        return pose.position().add(rotated.x, rotated.y, rotated.z);
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
