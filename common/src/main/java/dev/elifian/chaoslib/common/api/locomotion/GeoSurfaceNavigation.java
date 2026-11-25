package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Standalone surface pathfinder for a {@link GeoWalkerEntity}: it searches the graph from
 * {@link GeoSurfaceNodeEvaluator} with A* and yields a {@link GeoSurfacePath} whose waypoints may lie on walls and
 * ceilings. It plans only; a {@link SurfacePathController} walks the result. Vanilla navigation is not used because its
 * nodes are keyed by block position alone and cannot tell apart two surfaces that share a cell.
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public final class GeoSurfaceNavigation {
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib");
    private static final boolean DEBUG = Boolean.getBoolean("chaoslib.gpu.debug");

    private final Mob mob;
    private final GeoSurfaceNodeEvaluator evaluator;
    private int maxVisited = 4000;
    private @Nullable GeoSurfacePath path;
    private String lastLog = "";

    public GeoSurfaceNavigation(Mob mob) {
        this(mob, new GeoSurfaceNodeEvaluator());
    }

    public GeoSurfaceNavigation(Mob mob, GeoSurfaceNodeEvaluator evaluator) {
        this.mob = mob;
        this.evaluator = evaluator;
    }

    public GeoSurfaceNavigation withMaxVisited(int maxVisited) {
        this.maxVisited = maxVisited;
        return this;
    }

    public GeoSurfaceNodeEvaluator evaluator() {
        return this.evaluator;
    }

    public @Nullable GeoSurfacePath getPath() {
        return this.path;
    }

    public boolean isDone() {
        return this.path == null || this.path.isDone();
    }

    public void stop() {
        this.path = null;
    }

    public boolean moveTo(Vec3 target) {
        Level level = this.mob.level();
        GeoSurfaceNode start = this.evaluator.ground(level, this.mob.blockPosition());
        GeoSurfaceNode goal = this.evaluator.ground(level, BlockPos.containing(target));
        if (start == null || goal == null) {
            if (DEBUG) {
                logDiagnostic("start=" + (start == null ? "null@" + this.mob.blockPosition() : start.normal()) + " goal=" + (goal == null ? "null@" + BlockPos.containing(target) : goal.normal()));
            }
            this.path = null;
            return false;
        }
        List<GeoSurfaceNode> route = this.search(start, goal);
        this.path = route == null ? null : new GeoSurfacePath(route);
        if (DEBUG) {
            int climb = route == null ? 0 : (int) route.stream().filter(n -> n.normal() != Direction.UP).count();
            boolean reached = route != null && !route.isEmpty() && route.get(route.size() - 1).equals(goal);
            logDiagnostic("goal=" + goal.normal() + "@" + goal.cell() + " size=" + (route == null ? 0 : route.size()) + " climbNodes=" + climb + " reachedGoal=" + reached);
        }
        return this.path != null;
    }

    private void logDiagnostic(String summary) {
        if (summary.equals(this.lastLog)) return;
        this.lastLog = summary;
        LOGGER.info("[surface-nav] {}", summary);
    }

    private @Nullable List<GeoSurfaceNode> search(GeoSurfaceNode start, GeoSurfaceNode goal) {
        Level level = this.mob.level();
        Vec3 goalCenter = goal.center();
        Map<GeoSurfaceNode, GeoSurfaceNode> cameFrom = new HashMap<>();
        Map<GeoSurfaceNode, Double> cost = new HashMap<>();
        PriorityQueue<Scored> open = new PriorityQueue<>();
        cost.put(start, 0.0d);
        open.add(new Scored(start, start.center().distanceTo(goalCenter)));

        GeoSurfaceNode closest = start;
        double closestDistance = start.center().distanceTo(goalCenter);
        int visited = 0;
        while (!open.isEmpty() && visited < this.maxVisited) {
            GeoSurfaceNode node = open.poll().node;
            visited++;
            if (node.equals(goal)) return this.reconstruct(cameFrom, node);
            double here = cost.get(node);
            Vec3 center = node.center();
            double distance = center.distanceTo(goalCenter);
            if (distance < closestDistance) {
                closestDistance = distance;
                closest = node;
            }
            for (GeoSurfaceNode next : this.evaluator.neighbors(level, node)) {
                double step = center.distanceTo(next.center());
                double tentative = here + step;
                Double known = cost.get(next);
                if (known == null || tentative < known) {
                    cost.put(next, tentative);
                    cameFrom.put(next, node);
                    open.add(new Scored(next, tentative + next.center().distanceTo(goalCenter)));
                }
            }
        }
        return closest.equals(start) ? null : this.reconstruct(cameFrom, closest);
    }

    private List<GeoSurfaceNode> reconstruct(Map<GeoSurfaceNode, GeoSurfaceNode> cameFrom, GeoSurfaceNode goal) {
        Deque<GeoSurfaceNode> route = new ArrayDeque<>();
        GeoSurfaceNode node = goal;
        while (node != null) {
            route.addFirst(node);
            node = cameFrom.get(node);
        }
        return new ArrayList<>(route);
    }

    private record Scored(GeoSurfaceNode node, double priority) implements Comparable<Scored> {
        @Override
        public int compareTo(Scored other) {
            return Double.compare(this.priority, other.priority);
        }
    }
}
