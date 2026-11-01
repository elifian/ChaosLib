package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;

import java.util.List;

/** A walked route across surfaces: a sequence of {@link GeoSurfaceNode} waypoints and a cursor into them. */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public final class GeoSurfacePath {
    private final List<GeoSurfaceNode> nodes;
    private int index;

    public GeoSurfacePath(List<GeoSurfaceNode> nodes) {
        this.nodes = List.copyOf(nodes);
    }

    public boolean isDone() {
        return this.index >= this.nodes.size();
    }

    public GeoSurfaceNode current() {
        return this.nodes.get(Math.min(this.index, this.nodes.size() - 1));
    }

    /** The node this many steps past the cursor, clamped to the last node; used to aim ahead so corners read smooth. */
    public GeoSurfaceNode lookahead(int steps) {
        return this.nodes.get(Math.min(this.index + steps, this.nodes.size() - 1));
    }

    public void advance() {
        this.index++;
    }

    public int length() {
        return this.nodes.size();
    }

    public List<GeoSurfaceNode> nodes() {
        return this.nodes;
    }
}
