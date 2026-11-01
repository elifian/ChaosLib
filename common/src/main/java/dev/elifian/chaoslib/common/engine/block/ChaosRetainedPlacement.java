package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4d;
import org.joml.Matrix4dc;
import org.joml.Vector3d;

/** Where a retained block's model lands in block-local space: offset, yaw, scale, then the appearance root. */
public final class ChaosRetainedPlacement {
    private ChaosRetainedPlacement() {
    }

    public static Matrix4d modelToBlock(ChaosRetainedBlock block, BlockState state, ChaosRetainedAppearance appearance) {
        return compose(block.getOffsetX(state), block.getOffsetY(state), block.getOffsetZ(state), (block.getYawSteps(state) & 3) * 90.0f, block.getScale(state), appearance);
    }

    public static Matrix4d modelToBlock(ChaosRetainedBlock block, BlockGetter level, BlockPos pos, BlockState state, ChaosRetainedAppearance appearance) {
        return compose(block.getOffsetX(level, pos, state), block.getOffsetY(level, pos, state), block.getOffsetZ(level, pos, state), block.getYawDegrees(level, pos, state), block.getScale(level, pos, state), appearance);
    }

    /** Axis-aligned bounds of the transformed box; exact for 90-degree turns. */
    public static AABB transformBox(AABB box, Matrix4dc matrix) {
        Vector3d corner = new Vector3d();
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        for (int index = 0; index < 8; index++) {
            matrix.transformPosition((index & 1) == 0 ? box.minX : box.maxX, (index & 2) == 0 ? box.minY : box.maxY, (index & 4) == 0 ? box.minZ : box.maxZ, corner);
            minX = Math.min(minX, corner.x);
            minY = Math.min(minY, corner.y);
            minZ = Math.min(minZ, corner.z);
            maxX = Math.max(maxX, corner.x);
            maxY = Math.max(maxY, corner.y);
            maxZ = Math.max(maxZ, corner.z);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static Matrix4d compose(float offsetX, float offsetY, float offsetZ, float yawDegrees, float scale, ChaosRetainedAppearance appearance) {
        return new Matrix4d().translation(offsetX, offsetY, offsetZ)
                .rotateY(Math.toRadians(yawDegrees))
                .scale(scale)
                .mul(new Matrix4d(appearance.root()));
    }
}
