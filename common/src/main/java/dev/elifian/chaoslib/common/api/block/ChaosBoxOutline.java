package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.joml.Matrix4d;
import org.joml.Matrix4fc;
import org.joml.Vector3d;
import org.joml.Vector3fc;

/**
 * Outline of the union of boxes that may be turned, for merging touching parts into one shape: it keeps only the creases
 * of the union surface, so edges inside other boxes and seams where boxes join flush are dropped and lines where box faces
 * cut through each other are added.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosBoxOutline {
    private static final int PROBES = 32;
    private static final double PROBE_RADIUS = 1.0E-3;
    private static final double PROBE_PHASE = 0.123;
    private static final double EPSILON = 1.0E-6;
    private static final int[][] EDGES = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

    private final List<Box> boxes = new ArrayList<>();

    /** Adds the box spanning {@code min} to {@code max} in the space that {@code transform} maps into outline space. */
    public ChaosBoxOutline add(Matrix4fc transform, Vector3fc min, Vector3fc max) {
        boxes.add(new Box(new Matrix4d(transform), new Vector3d(min), new Vector3d(max)));
        return this;
    }

    /** Outline segments as x1 y1 z1 x2 y2 z2 runs in outline space. */
    public float[] segments() {
        FloatArrayList segments = new FloatArrayList();
        for (Box box : boxes) {
            for (int[] edge : EDGES) addVisible(segments, box.corners[edge[0]], box.corners[edge[1]]);
        }
        for (int first = 0; first < boxes.size(); first++) {
            for (int second = first + 1; second < boxes.size(); second++) {
                addCrossings(segments, boxes.get(first), boxes.get(second));
            }
        }
        return segments.toFloatArray();
    }

    private void addCrossings(FloatArrayList segments, Box first, Box second) {
        if (!first.overlaps(second.min, second.max, EPSILON)) return;
        for (Face firstFace : first.faces) {
            for (Face secondFace : second.faces) addCrossing(segments, firstFace, secondFace);
        }
    }

    /** Adds the line where two faces cut through each other; lines along a face border are box edges already. */
    private void addCrossing(FloatArrayList segments, Face first, Face second) {
        Vector3d direction = first.normal.cross(second.normal, new Vector3d());
        double lengthSquared = direction.lengthSquared();
        if (lengthSquared < EPSILON * EPSILON) return;
        Vector3d firstPart = second.normal.cross(direction, new Vector3d()).mul(first.distance);
        Vector3d secondPart = direction.cross(first.normal, new Vector3d()).mul(second.distance);
        Vector3d origin = firstPart.add(secondPart).div(lengthSquared);
        double[] range = {Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY};
        if (!first.clip(origin, direction, range) || !second.clip(origin, direction, range)) return;
        if ((range[1] - range[0]) * Math.sqrt(lengthSquared) < EPSILON) return;
        addVisible(segments, origin.fma(range[0], direction, new Vector3d()), origin.fma(range[1], direction, new Vector3d()));
    }

    /** Adds the parts of a candidate segment that lie on a crease of the union, split where it crosses box faces. */
    private void addVisible(FloatArrayList segments, Vector3d from, Vector3d to) {
        Vector3d direction = to.sub(from, new Vector3d());
        if (direction.length() < EPSILON) return;
        Vector3d low = from.min(to, new Vector3d()).sub(PROBE_RADIUS, PROBE_RADIUS, PROBE_RADIUS);
        Vector3d high = from.max(to, new Vector3d()).add(PROBE_RADIUS, PROBE_RADIUS, PROBE_RADIUS);
        List<Box> nearby = new ArrayList<>();
        for (Box box : boxes) {
            if (box.overlaps(low, high, 0.0)) nearby.add(box);
        }
        DoubleArrayList cuts = new DoubleArrayList();
        cuts.add(0.0);
        cuts.add(1.0);
        for (Box box : nearby) {
            for (Face face : box.faces) {
                double along = face.normal.dot(direction);
                if (Math.abs(along) < EPSILON) continue;
                double cut = (face.distance - face.normal.dot(from)) / along;
                if (cut > 0.0 && cut < 1.0) cuts.add(cut);
            }
        }
        double[] sorted = cuts.toDoubleArray();
        Arrays.sort(sorted);
        Vector3d[] axes = perpendicularAxes(direction);
        double runStart = Double.NaN;
        for (int index = 0; index + 1 < sorted.length; index++) {
            double start = sorted[index];
            double end = sorted[index + 1];
            if (end - start < EPSILON) continue;
            boolean crease = isCrease(from.fma((start + end) * 0.5, direction, new Vector3d()), axes, nearby);
            if (crease && Double.isNaN(runStart)) runStart = start;
            if (crease || Double.isNaN(runStart)) continue;
            addSegment(segments, from, direction, runStart, start);
            runStart = Double.NaN;
        }
        if (!Double.isNaN(runStart)) addSegment(segments, from, direction, runStart, 1.0);
    }

    /** A point is on a crease unless the union around it is empty, full or a flat half space, the last being a seam. */
    private static boolean isCrease(Vector3d point, Vector3d[] axes, List<Box> nearby) {
        boolean[] filled = new boolean[PROBES];
        int filledCount = 0;
        Vector3d probe = new Vector3d();
        for (int index = 0; index < PROBES; index++) {
            double angle = PROBE_PHASE + index * Math.PI * 2.0 / PROBES;
            probe.set(point).fma(Math.cos(angle) * PROBE_RADIUS, axes[0]).fma(Math.sin(angle) * PROBE_RADIUS, axes[1]);
            for (Box box : nearby) {
                if (!box.contains(probe)) continue;
                filled[index] = true;
                filledCount++;
                break;
            }
        }
        if (filledCount == 0 || filledCount == PROBES) return false;
        if (filledCount != PROBES / 2) return true;
        int changes = 0;
        for (int index = 0; index < PROBES; index++) {
            if (filled[index] != filled[(index + 1) % PROBES]) changes++;
        }
        return changes != 2;
    }

    private static Vector3d[] perpendicularAxes(Vector3d direction) {
        Vector3d unit = direction.normalize(new Vector3d());
        Vector3d helper = Math.abs(unit.x) < 0.9 ? new Vector3d(1.0, 0.0, 0.0) : new Vector3d(0.0, 1.0, 0.0);
        Vector3d first = unit.cross(helper, new Vector3d()).normalize();
        return new Vector3d[] {first, unit.cross(first, new Vector3d())};
    }

    private static void addSegment(FloatArrayList segments, Vector3d from, Vector3d direction, double start, double end) {
        segments.add((float) (from.x + direction.x * start));
        segments.add((float) (from.y + direction.y * start));
        segments.add((float) (from.z + direction.z * start));
        segments.add((float) (from.x + direction.x * end));
        segments.add((float) (from.y + direction.y * end));
        segments.add((float) (from.z + direction.z * end));
    }

    private static final class Box {
        private final Matrix4d toLocal;
        private final Vector3d localMin;
        private final Vector3d localMax;
        private final Vector3d[] corners = new Vector3d[8];
        private final Face[] faces = new Face[6];
        private final Vector3d min = new Vector3d(Double.POSITIVE_INFINITY);
        private final Vector3d max = new Vector3d(Double.NEGATIVE_INFINITY);
        private final Vector3d scratch = new Vector3d();

        private Box(Matrix4d toWorld, Vector3d localMin, Vector3d localMax) {
            this.toLocal = toWorld.invert(new Matrix4d());
            this.localMin = localMin;
            this.localMax = localMax;
            for (int index = 0; index < 8; index++) {
                corners[index] = toWorld.transformPosition(new Vector3d((index & 1) == 0 ? localMin.x : localMax.x, (index & 2) == 0 ? localMin.y : localMax.y, (index & 4) == 0 ? localMin.z : localMax.z));
                min.min(corners[index]);
                max.max(corners[index]);
            }
            for (int axis = 0; axis < 3; axis++) {
                int firstBit = 1 << ((axis + 1) % 3);
                int secondBit = 1 << ((axis + 2) % 3);
                for (int side = 0; side < 2; side++) {
                    int base = side << axis;
                    faces[axis * 2 + side] = new Face(corners[base], corners[base | firstBit], corners[base | secondBit]);
                }
            }
        }

        private boolean overlaps(Vector3d low, Vector3d high, double margin) {
            return min.x <= high.x + margin && max.x >= low.x - margin && min.y <= high.y + margin && max.y >= low.y - margin && min.z <= high.z + margin && max.z >= low.z - margin;
        }

        private boolean contains(Vector3d point) {
            toLocal.transformPosition(point, scratch);
            return scratch.x >= localMin.x && scratch.x <= localMax.x && scratch.y >= localMin.y && scratch.y <= localMax.y && scratch.z >= localMin.z && scratch.z <= localMax.z;
        }
    }

    /** A rectangle spanned from {@code origin} by two perpendicular sides, on the plane {@code normal . x = distance}. */
    private static final class Face {
        private final Vector3d origin;
        private final Vector3d firstSide;
        private final Vector3d secondSide;
        private final Vector3d normal;
        private final double distance;

        private Face(Vector3d origin, Vector3d firstCorner, Vector3d secondCorner) {
            this.origin = origin;
            this.firstSide = firstCorner.sub(origin, new Vector3d());
            this.secondSide = secondCorner.sub(origin, new Vector3d());
            this.normal = firstSide.cross(secondSide, new Vector3d()).normalize();
            this.distance = normal.dot(origin);
        }

        /** Narrows {@code range} to where the line lies strictly inside this rectangle; false when nothing is left. */
        private boolean clip(Vector3d lineOrigin, Vector3d direction, double[] range) {
            return clipSide(lineOrigin, direction, firstSide, range) && clipSide(lineOrigin, direction, secondSide, range);
        }

        private boolean clipSide(Vector3d lineOrigin, Vector3d direction, Vector3d side, double[] range) {
            double length = side.length();
            double start = (lineOrigin.dot(side) - origin.dot(side)) / length;
            double along = direction.dot(side) / length;
            if (Math.abs(along) < EPSILON) return start > EPSILON && start < length - EPSILON;
            double enter = -start / along;
            double exit = (length - start) / along;
            range[0] = Math.max(range[0], Math.min(enter, exit));
            range[1] = Math.min(range[1], Math.max(enter, exit));
            return range[0] < range[1];
        }
    }
}
