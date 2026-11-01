package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * One cell of a walkable surface: the air block {@code cell} a walker stands in and the {@code normal} of the solid
 * face it clings to. The supporting block lies one step opposite the normal.
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public record GeoSurfaceNode(BlockPos cell, Direction normal) {
    public BlockPos support() {
        return this.cell.relative(this.normal.getOpposite());
    }

    public Vec3 center() {
        return Vec3.atCenterOf(this.cell);
    }

    public Vec3 normalVector() {
        return new Vec3(this.normal.getStepX(), this.normal.getStepY(), this.normal.getStepZ());
    }
}
