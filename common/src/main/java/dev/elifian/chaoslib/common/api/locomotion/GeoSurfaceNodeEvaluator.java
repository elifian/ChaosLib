package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the walkable-surface graph a {@link GeoSurfaceNavigation} searches. From one surface cell it follows the
 * surface straight on, turns up into inner corners and wraps down over outer edges, so a path can run across floors,
 * walls and ceilings. Subclass and override the predicates to change what counts as walkable.
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public class GeoSurfaceNodeEvaluator {
    /** Whether a walker body may occupy this block. */
    protected boolean passable(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** Whether a foot may rest on the given face of this block. */
    protected boolean sturdy(BlockGetter level, BlockPos pos, Direction face) {
        BlockState state = level.getBlockState(pos);
        return !state.getCollisionShape(level, pos).isEmpty() && state.isFaceSturdy(level, pos, face);
    }

    /** The surface node at this cell and normal, or null if it is not a standable surface. */
    public @Nullable GeoSurfaceNode node(BlockGetter level, BlockPos cell, Direction normal) {
        if (!this.passable(level, cell)) return null;
        BlockPos support = cell.relative(normal.getOpposite());
        return this.sturdy(level, support, normal) ? new GeoSurfaceNode(cell, normal) : null;
    }

    /** A standable node at or around the cell, preferring the floor, or null if none is nearby. */
    public @Nullable GeoSurfaceNode ground(BlockGetter level, BlockPos cell) {
        if (!this.passable(level, cell)) return null;
        GeoSurfaceNode down = this.node(level, cell, Direction.UP);
        if (down != null) return down;
        for (Direction normal : Direction.values()) {
            if (normal == Direction.UP) continue;
            GeoSurfaceNode node = this.node(level, cell, normal);
            if (node != null) return node;
        }
        BlockPos below = cell.below();
        return this.passable(level, below) ? this.node(level, below, Direction.UP) : null;
    }

    /** The surfaces reachable from this node in one step, including same-surface diagonals so paths run straight. */
    public List<GeoSurfaceNode> neighbors(BlockGetter level, GeoSurfaceNode from) {
        List<GeoSurfaceNode> neighbors = new ArrayList<>(8);
        Direction normal = from.normal();
        BlockPos cell = from.cell();
        List<Direction> tangents = new ArrayList<>(4);
        for (Direction tangent : Direction.values()) {
            if (tangent.getAxis() == normal.getAxis()) continue;
            tangents.add(tangent);
            BlockPos ahead = cell.relative(tangent);
            GeoSurfaceNode step;
            if (!this.passable(level, ahead)) {
                step = this.node(level, cell, tangent.getOpposite());
            } else if (this.sturdy(level, ahead.relative(normal.getOpposite()), normal)) {
                step = this.node(level, ahead, normal);
            } else {
                step = this.node(level, ahead.relative(normal.getOpposite()), tangent);
            }
            if (step != null) neighbors.add(step);
        }
        for (int i = 0; i < tangents.size(); i++) {
            for (int j = i + 1; j < tangents.size(); j++) {
                Direction a = tangents.get(i);
                Direction b = tangents.get(j);
                if (a.getAxis() == b.getAxis()) continue;
                if (!this.passable(level, cell.relative(a)) || !this.passable(level, cell.relative(b))) continue;
                GeoSurfaceNode diagonal = this.node(level, cell.relative(a).relative(b), normal);
                if (diagonal != null) neighbors.add(diagonal);
            }
        }
        return neighbors;
    }
}
