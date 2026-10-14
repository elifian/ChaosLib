package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedBlockCollision;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedBlockParts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Optional;

/**
 * Clickable zones of a {@link ChaosRetainedBlock} built from its {@link ChaosRetainedBlock#getInteractionParts}
 * bones, so one block can expose several buttons without a block entity. A Block subclass returns
 * {@link #buildShape} from getShape and calls {@link #resolvePart} from its use handler.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosRetainedBlockInteraction {
    private static final Map<BlockState, Map<String, AABB>> PART_BOX_CACHE = new ConcurrentHashMap<>();
    private static final double ANIMATED_HIT_TOLERANCE = 0.125d;

    private ChaosRetainedBlockInteraction() {
    }

    /** Drops cached rest-pose part boxes so they are rebuilt from the currently loaded models. */
    public static void invalidateCaches() {
        PART_BOX_CACHE.clear();
        ChaosRetainedBlockParts.invalidateCaches();
    }

    /**
     * Union of the interaction parts placed like the rendered instance (offset, yaw, scale), or
     * {@link Shapes#block()} if the block declares none.
     */
    public static VoxelShape buildShape(ChaosRetainedBlock block, BlockState state) {
        String[] parts = block.getInteractionParts(state);
        ChaosRetainedAppearance appearance = block.getAppearance(state);
        if (parts.length == 0 || appearance == null) {
            return Shapes.block();
        }

        VoxelShape shape = Shapes.empty();
        for (String part : parts) {
            Optional<AABB> local = ChaosRetainedBlockParts.boneBounds(appearance.model(), part);
            if (local.isEmpty()) {
                continue;
            }
            shape = Shapes.joinUnoptimized(shape, Shapes.create(toWorld(local.get(), block, state)), BooleanOp.OR);
        }
        return shape.isEmpty() ? Shapes.block() : shape.optimize();
    }

    /** Interaction part whose rest-pose bounds contain the hit location. */
    public static Optional<String> resolvePart(
            ChaosRetainedBlock block, BlockState state, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        return resolvePart(block, state, local, hit.getDirection());
    }

    /**
     * Interaction part whose rest-pose bounds contain localHit, the hit location minus the block position.
     * worldFace does not restrict matching.
     */
    public static Optional<String> resolvePart(
            ChaosRetainedBlock block, BlockState state, Vec3 localHit, @Nullable Direction worldFace) {
        String[] parts = block.getInteractionParts(state);
        ChaosRetainedAppearance appearance = block.getAppearance(state);
        if (parts.length == 0 || appearance == null) {
            return Optional.empty();
        }

        for (String part : parts) {
            Optional<AABB> local = ChaosRetainedBlockParts.boneBounds(appearance.model(), part);
            if (local.isPresent()
                    && toWorld(local.get(), block, state).inflate(1.0E-5).contains(localHit.x, localHit.y,
                            localHit.z)) {
                return Optional.of(part);
            }
        }
        return Optional.empty();
    }

    public static @Nullable String resolvePartOrNull(
            ChaosRetainedBlock block, BlockState state, BlockHitResult hit) {
        return resolvePart(block, state, hit).orElse(null);
    }

    /**
     * Part the hit landed on, using the animated pose for parts with
     * {@link ChaosRetainedBlock#usesAnimatedInteractionPose} and the rest pose for the others. Works on both sides;
     * use it for animated blocks, whose parts leave their rest-pose bounds.
     */
    public static Optional<String> resolvePart(
            Level level, ChaosRetainedBlock block, BlockState state, BlockHitResult hit) {
        Optional<ChaosRetainedBlockCollision.AnimatedPartHit> animated = ChaosRetainedBlockCollision.animatedPartAt(
                level, hit.getBlockPos(), hit.getLocation(), ANIMATED_HIT_TOLERANCE);
        if (animated.isPresent()) {
            return Optional.of(animated.get().partName());
        }
        return resolvePart(block, state, hit);
    }

    /**
     * Clicked face in the part's own orientation: animated parts follow the current animation, so a spinning part
     * reports the side actually hit.
     */
    public static Direction resolveLocalFace(
            Level level, ChaosRetainedBlock block, BlockState state, BlockHitResult hit) {
        return ChaosRetainedBlockCollision.animatedPartAt(
                        level, hit.getBlockPos(), hit.getLocation(), ANIMATED_HIT_TOLERANCE)
                .map(ChaosRetainedBlockCollision.AnimatedPartHit::localFace)
                .orElseGet(() -> resolveLocalFace(block, state, hit.getDirection()));
    }

    /**
     * Interaction part boxes by bone name in block-local coordinates, placed like the rendered instance, for debug
     * views. Cached per block state, so calling it every frame for thousands of blocks is cheap.
     */
    public static Map<String, AABB> resolvePartBoxes(ChaosRetainedBlock block, BlockState state) {
        Map<String, AABB> cached = PART_BOX_CACHE.get(state);
        if (cached != null) {
            return cached;
        }

        String[] parts = block.getInteractionParts(state);
        ChaosRetainedAppearance appearance = block.getAppearance(state);
        Map<String, AABB> boxes;
        if (parts.length == 0 || appearance == null) {
            boxes = Map.of();
        } else {
            boxes = new LinkedHashMap<>();
            for (String part : parts) {
                ChaosRetainedBlockParts.boneBounds(appearance.model(), part)
                        .ifPresent(local -> boxes.put(part, toWorld(local, block, state)));
            }
        }
        PART_BOX_CACHE.put(state, boxes);
        return boxes;
    }

    /**
     * Hit face in the model's unrotated orientation, undoing {@link ChaosRetainedBlock#getYawSteps}, so the model's
     * front stays the front for every placed facing. Up and down pass through.
     */
    public static Direction resolveLocalFace(ChaosRetainedBlock block, BlockState state, Direction worldFace) {
        return rotateFace(worldFace, -(block.getYawSteps(state) & 3));
    }

    /** World face a placed instance shows for its model-local face; the inverse of {@link #resolveLocalFace}. */
    public static Direction resolveWorldFace(ChaosRetainedBlock block, BlockState state, Direction localFace) {
        return rotateFace(localFace, block.getYawSteps(state) & 3);
    }

    private static Direction rotateFace(Direction face, int yawSteps) {
        if (face.getAxis() == Direction.Axis.Y) {
            return face;
        }
        double angle = yawSteps * (Math.PI * 0.5);
        double cosAngle = Math.cos(angle);
        double sinAngle = Math.sin(angle);
        double faceX = face.getStepX();
        double faceZ = face.getStepZ();
        int rotatedX = (int) Math.round(cosAngle * faceX + sinAngle * faceZ);
        int rotatedZ = (int) Math.round(-sinAngle * faceX + cosAngle * faceZ);
        for (Direction candidate : Direction.Plane.HORIZONTAL) {
            if (candidate.getStepX() == rotatedX && candidate.getStepZ() == rotatedZ) {
                return candidate;
            }
        }
        return face;
    }

    private static AABB toWorld(AABB local, ChaosRetainedBlock block, BlockState state) {
        float scale = block.getScale(state);
        int yawSteps = block.getYawSteps(state) & 3;
        float offsetX = block.getOffsetX(state);
        float offsetY = block.getOffsetY(state);
        float offsetZ = block.getOffsetZ(state);

        Vec3 min = rotateAndPlace(local.minX, local.minY, local.minZ, scale, yawSteps, offsetX, offsetY, offsetZ);
        Vec3 max = rotateAndPlace(local.maxX, local.maxY, local.maxZ, scale, yawSteps, offsetX, offsetY, offsetZ);
        Vec3 cornerA = rotateAndPlace(local.minX, local.minY, local.maxZ, scale, yawSteps, offsetX, offsetY, offsetZ);
        Vec3 cornerB = rotateAndPlace(local.maxX, local.minY, local.minZ, scale, yawSteps, offsetX, offsetY, offsetZ);

        double minX = Math.min(Math.min(min.x, max.x), Math.min(cornerA.x, cornerB.x));
        double maxX = Math.max(Math.max(min.x, max.x), Math.max(cornerA.x, cornerB.x));
        double minZ = Math.min(Math.min(min.z, max.z), Math.min(cornerA.z, cornerB.z));
        double maxZ = Math.max(Math.max(min.z, max.z), Math.max(cornerA.z, cornerB.z));
        double minY = Math.min(min.y, max.y);
        double maxY = Math.max(min.y, max.y);
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static Vec3 rotateAndPlace(
            double localX, double localY, double localZ,
            float scale, int yawSteps, float offsetX, float offsetY, float offsetZ
    ) {
        double x = localX * scale;
        double y = localY * scale;
        double z = localZ * scale;
        double angle = yawSteps * (Math.PI * 0.5);
        double cosAngle = Math.cos(angle);
        double sinAngle = Math.sin(angle);
        double rotatedX = cosAngle * x + sinAngle * z;
        double rotatedZ = -sinAngle * x + cosAngle * z;
        return new Vec3(rotatedX + offsetX, y + offsetY, rotatedZ + offsetZ);
    }
}
