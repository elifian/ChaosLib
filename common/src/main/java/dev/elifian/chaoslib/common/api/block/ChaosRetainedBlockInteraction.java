package dev.elifian.chaoslib.common.api.block;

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
 * Builds interaction geometry for a {@link ChaosRetainedBlock} from its {@link
 * ChaosRetainedBlock#getInteractionParts} bones, so a single retained block can expose several
 * independently clickable zones (e.g. a bank of buttons on one model) without a {@link
 * net.minecraft.world.level.block.entity.BlockEntity}. Bone geometry is read from the model's rest pose;
 * this does not track animated bone motion.
 *
 * <p>Typical use in a {@code Block} subclass:
 * <pre>{@code
 * protected VoxelShape getShape(BlockState state, ...) {
 *     return ChaosRetainedBlockInteraction.buildShape(RETAINED_BLOCK, state);
 * }
 *
 * protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, ..., BlockHitResult hit) {
 *     Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
 *     String part = ChaosRetainedBlockInteraction.resolvePart(RETAINED_BLOCK, state, local).orElse(null);
 *     ...
 * }
 * }</pre>
 */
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
     * The union of {@code block}'s interaction parts for {@code state}, placed and oriented the way the
     * retained instance renders (offset, yaw, scale), or {@link Shapes#block()} if the block declares none.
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

    /**
     * The name of the bone among {@code block}'s interaction parts whose placed bounds contain {@code
     * hit}'s location; empty if none match or the block declares no parts.
     */
    public static Optional<String> resolvePart(
            ChaosRetainedBlock block, BlockState state, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        return resolvePart(block, state, local, hit.getDirection());
    }

    /**
     * The name of the bone among {@code block}'s interaction parts whose placed bounds contain {@code
     * localHit} (block-local coordinates, i.e. the hit location minus the block's integer position).
     * {@code worldFace} is retained for callers that resolve the local face alongside the part; it does
     * not restrict matching.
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
                    && toWorld(local.get(), block, state).inflate(1.0E-5).contains(localHit.x, localHit.y, localHit.z)) {
                return Optional.of(part);
            }
        }
        return Optional.empty();
    }

    /**
     * {@code block}'s single named part matching {@code hit}, resolved via {@link #resolvePart}, or {@code
     * null}.
     */
    public static @Nullable String resolvePartOrNull(
            ChaosRetainedBlock block, BlockState state, BlockHitResult hit) {
        return resolvePart(block, state, hit).orElse(null);
    }

    /**
     * The part {@code hit} landed on, using the animated pose for parts that opt into {@link
     * ChaosRetainedBlock#usesAnimatedInteractionPose} and the rest pose for the others. Works on both
     * sides; prefer it over {@link #resolvePart(ChaosRetainedBlock, BlockState, BlockHitResult)} for
     * animated blocks, whose parts move away from their rest-pose bounds.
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
     * The face of the clicked part in that part's own orientation: for animated parts it follows the
     * current animation (a spinning part reports the side that was actually hit), otherwise it is
     * {@link #resolveLocalFace(ChaosRetainedBlock, BlockState, Direction)}.
     */
    public static Direction resolveLocalFace(
            Level level, ChaosRetainedBlock block, BlockState state, BlockHitResult hit) {
        return ChaosRetainedBlockCollision.animatedPartAt(
                        level, hit.getBlockPos(), hit.getLocation(), ANIMATED_HIT_TOLERANCE)
                .map(ChaosRetainedBlockCollision.AnimatedPartHit::localFace)
                .orElseGet(() -> resolveLocalFace(block, state, hit.getDirection()));
    }

    /**
     * Every declared interaction part of {@code block}, placed and oriented the way the retained instance
     * renders (offset, yaw, scale), keyed by bone name and expressed in block-local coordinates (i.e. add
     * the block's integer position to get world space). Empty if the block declares no parts or has no
     * appearance. Intended for debug visualisation; {@link #buildShape} and {@link #resolvePart} are the
     * gameplay-facing equivalents. Cached per {@link BlockState}, since every input is state-derived; safe
     * to call once per instance per frame even with thousands of retained blocks on screen.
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
     * {@code worldFace} (a {@link net.minecraft.world.phys.BlockHitResult#getDirection()} value) converted
     * to the model's own, un-rotated orientation, undoing {@link ChaosRetainedBlock#getYawSteps} so mod
     * code can react to "the model's front/back/left/right" consistently across every placed {@code
     * FACING}. {@link Direction#UP}/{@link Direction#DOWN} pass through unchanged, since yaw never rotates
     * them.
     */
    public static Direction resolveLocalFace(ChaosRetainedBlock block, BlockState state, Direction worldFace) {
        return rotateFace(worldFace, -(block.getYawSteps(state) & 3));
    }

    /**
     * The inverse of {@link #resolveLocalFace}: the world-space face a placed instance of {@code block}
     * shows for its model-local {@code localFace}.
     */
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
