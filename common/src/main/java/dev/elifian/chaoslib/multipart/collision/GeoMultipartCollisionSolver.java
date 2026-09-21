package dev.elifian.chaoslib.multipart.collision;

import dev.elifian.chaoslib.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoMultipartSweepResult;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartServerHitHelper;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartHitboxMath;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Movement solver for virtual multipart hitboxes.
 * <p>
 * Movement is swept against every oriented box <em>relative to the box's own movement</em>, so a bone
 * travelling into a standing entity produces a contact just like an entity walking into a still bone.
 * Contacts clip the movement and slide the remainder along the contact plane; anything that still ends
 * up overlapping is pushed back out by {@link GeoMultipartPhysics}, the way vanilla separates entities
 * with {@code Entity#push} instead of relying on the movement clip alone.
 */
public final class GeoMultipartCollisionSolver {
    private static final double SEARCH_MARGIN = 1.0E-7d;
    private static final double CONTACT_BACKOFF = 1.0E-5d;
    private static final double CONTACT_SKIN = 2.0E-3d;
    private static final double MIN_MOVEMENT_SQUARED = 1.0E-14d;
    private static final double SUPPORT_PROBE_DEPTH = 0.05d;
    private static final double SLIDE_CONTACT_DEPTH = 0.004d;
    private static final double SLOPE_CONTACT_TOLERANCE = 0.08d;
    private static final int VERTICAL_SEPARATION_STEPS = 6;
    private static final int SLOPE_ASCENT_STEPS = 8;
    private static final double MIN_UPWARD_NORMAL_Y = 0.0872d;
    private static final double MIN_SUPPORT_AXIS_OVERLAP = 1.0E-4d;

    private GeoMultipartCollisionSolver() {
    }

    /**
     * Clips already resolved vanilla movement against every multipart hitbox that may block the entity.
     * <p>
     * Axes are resolved one at a time in vanilla's order - Y, then the smaller of X/Z, then the other -
     * exactly like {@code Entity#collideWithShapes}. Solving the movement as one 3D sweep instead makes
     * a floor contact eat the horizontal step as well, which feels like walking through syrup on top of
     * a part; keeping the axes independent reproduces vanilla movement.
     * <p>
     * Horizontal axes are swept relative to the hitbox's own horizontal movement, so an owner walking
     * into an entity is stopped by the entity instead of driving through it and shoving it out every
     * tick. The parts of the owner an entity is standing on are exempt: in their frame the rider is not
     * moving, and subtracting their movement would clip the rider to a standstill on the very platform
     * carrying it. The vertical axis never subtracts anything - resting on a part is what support and
     * carry are for.
     */
    public static Vec3 clipMovement(CollisionGetter world, Entity entity, AABB box, Vec3 movement) {
        if (movement.lengthSqr() < MIN_MOVEMENT_SQUARED) {
            return movement;
        }

        List<GeoMultipartPartState> parts = collectCollidableParts(
                world,
                entity,
                box.expandTowards(movement).inflate(SEARCH_MARGIN)
        );
        if (parts.isEmpty()) {
            return movement;
        }

        Vec3 halfExtents = halfExtentsOf(box);
        Vec3 center = box.getCenter();
        GeoMultipartEntity carrier = findCarrier(parts, entity, center, halfExtents);
        double x = movement.x;
        double y = movement.y;
        double z = movement.z;

        if (y != 0.0d) {
            y = clipAxis(parts, carrier, center, halfExtents, Direction.Axis.Y, y);
            if (y != 0.0d) {
                center = center.add(0.0d, y, 0.0d);
            }
        }

        boolean clipZFirst = Math.abs(x) < Math.abs(z);
        if (clipZFirst && z != 0.0d) {
            z = clipAxis(parts, carrier, center, halfExtents, Direction.Axis.Z, z);
            if (z != 0.0d) {
                center = center.add(0.0d, 0.0d, z);
            }
        }

        if (x != 0.0d) {
            x = clipAxis(parts, carrier, center, halfExtents, Direction.Axis.X, x);
            if (!clipZFirst && x != 0.0d) {
                center = center.add(x, 0.0d, 0.0d);
            }
        }

        if (!clipZFirst && z != 0.0d) {
            z = clipAxis(parts, carrier, center, halfExtents, Direction.Axis.Z, z);
        }

        return new Vec3(x, y, z);
    }

    private static double clipAxis(
            List<GeoMultipartPartState> parts,
            GeoMultipartEntity carrier,
            Vec3 center,
            Vec3 halfExtents,
            Direction.Axis axis,
            double desiredOffset
    ) {
        Vec3 movement = axisVector(axis, desiredOffset);
        double allowed = desiredOffset;

        for (GeoMultipartPartState state : parts) {
            Vec3 sweepMovement = axis == Direction.Axis.Y || state.part().getOwner() == carrier
                    ? movement
                    : movement.subtract(state.deltaX(), 0.0d, state.deltaZ());
            Optional<GeoMultipartSweepResult> hit = state.part().sweepAgainst(
                    state.pose(),
                    center,
                    halfExtents.x,
                    halfExtents.y,
                    halfExtents.z,
                    sweepMovement
            );
            if (hit.isEmpty()) {
                continue;
            }

            if (hit.get().time() <= 0.0d && shouldBypassEmbeddedContact(state, center, halfExtents, axis, desiredOffset)) {
                continue;
            }

            double contactTime = Math.max(0.0d, hit.get().time() - CONTACT_BACKOFF / Math.max(Math.abs(desiredOffset), 1.0E-9d));
            double partAllowed = desiredOffset * contactTime;
            if (Math.abs(partAllowed) < Math.abs(allowed)) {
                allowed = partAllowed;
            }
        }

        return allowed;
    }

    /**
     * Returns the owner whose part the entity is currently standing on, if any.
     */
    private static GeoMultipartEntity findCarrier(
            List<GeoMultipartPartState> parts,
            Entity entity,
            Vec3 center,
            Vec3 halfExtents
    ) {
        for (GeoMultipartPartState state : parts) {
            if (!state.part().canSupport(entity)) {
                continue;
            }

            Optional<GeoMultipartHitboxMath.SupportSurface> hit = state.part().findSupportSurface(
                    state.pose(),
                    center,
                    halfExtents.x,
                    halfExtents.y,
                    halfExtents.z,
                    SUPPORT_PROBE_DEPTH,
                    MIN_UPWARD_NORMAL_Y,
                    SLOPE_CONTACT_TOLERANCE
            );
            if (hit.isPresent() && isStandableSlope(state.part().getOwner(), hit.get().normal())) {
                return state.part().getOwner();
            }
        }

        return null;
    }

    private static Vec3 axisVector(Direction.Axis axis, double value) {
        return switch (axis) {
            case X -> new Vec3(value, 0.0d, 0.0d);
            case Y -> new Vec3(0.0d, value, 0.0d);
            case Z -> new Vec3(0.0d, 0.0d, value);
        };
    }


    /**
     * Returns whether any multipart hitbox that can block the entity overlaps the given box.
     */
    public static boolean isOccupied(CollisionGetter world, Entity entity, AABB box) {
        Vec3 halfExtents = halfExtentsOf(box);
        Vec3 center = box.getCenter();
        for (GeoMultipartPartState state : collectCollidableParts(world, entity, box.inflate(SEARCH_MARGIN))) {
            if (state.part().intersectsAabb(state.pose(), center, halfExtents.x, halfExtents.y, halfExtents.z)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Replaces a horizontally clipped movement with a small upward move along a real standable OBB
     * face. Vanilla cannot derive this from {@link GeoOrientedVoxelShape}: its only Y coordinates are
     * the bottom and top of the rotated box's enclosing AABB.
     */
    public static Vec3 resolveSlopeAscent(Entity entity, Vec3 desired, Vec3 resolved) {
        double desiredHorizontal = desired.x * desired.x + desired.z * desired.z;
        double resolvedHorizontal = resolved.x * resolved.x + resolved.z * resolved.z;
        double slopeMaxRise = entity.maxUpStep();
        AABB startBox = entity.getBoundingBox();
        List<GeoMultipartPartState> parts = collectCollidableParts(
                entity.level(),
                entity,
                startBox.expandTowards(desired.x, Math.max(slopeMaxRise, desired.y), desired.z)
                        .inflate(SUPPORT_PROBE_DEPTH + SEARCH_MARGIN)
        );
        Vec3 halfExtents = halfExtentsOf(startBox);
        Vec3 steepSlide = resolveSteepSlopeMovement(entity, desired, resolved, startBox, halfExtents, parts);
        if (steepSlide != null) {
            return steepSlide;
        }

        if (desired.y > CONTACT_SKIN
                || desiredHorizontal < MIN_MOVEMENT_SQUARED) {
            return resolved;
        }

        Vec3 horizontalMovement = new Vec3(desired.x, 0.0d, desired.z);
        Vec3 best = resolved;
        double bestHorizontal = resolvedHorizontal;

        for (GeoMultipartPartState state : parts) {
            if (!state.part().canSupport(entity)) {
                continue;
            }

            Optional<GeoMultipartHitboxMath.SupportSurface> currentSupport = state.part().findSupportSurface(
                    state.pose(),
                    startBox.getCenter(),
                    halfExtents.x,
                    halfExtents.y,
                    halfExtents.z,
                    SUPPORT_PROBE_DEPTH,
                    MIN_UPWARD_NORMAL_Y,
                    SLOPE_CONTACT_TOLERANCE
            );
            if (currentSupport.isPresent()) {
                GeoMultipartHitboxMath.SupportSurface surface = currentSupport.get();
                Vec3 normal = surface.normal();
                double uphillDot = desired.x * normal.x + desired.z * normal.z;
                double rise = -uphillDot / normal.y
                        + (surface.descent() < 0.0d ? -surface.descent() + CONTACT_SKIN : 0.0d);
                if (uphillDot < -MIN_MOVEMENT_SQUARED
                        && isStandableSlope(state.part().getOwner(), normal)
                        && rise > 0.0d
                        && rise <= slopeMaxRise) {
                    AABB candidateBox = startBox.move(desired.x, rise, desired.z);
                    Vec3 candidate = new Vec3(desired.x, rise, desired.z);
                    double horizontal = candidate.x * candidate.x + candidate.z * candidate.z;
                    if (GeoMultipartServerHitHelper.isVanillaSpaceEmpty(entity.level(), entity, candidateBox)
                            && !isOccupiedExcept(entity.level(), entity, candidateBox, state)
                            && horizontal + MIN_MOVEMENT_SQUARED >= bestHorizontal
                            && (horizontal > bestHorizontal + MIN_MOVEMENT_SQUARED || candidate.y > best.y)) {
                        best = candidate;
                        bestHorizontal = horizontal;
                    }
                    continue;
                }
            }

            GeoMultipartEntity owner = state.part().getOwner();
            if (!owner.hasMultipartStepUp()) {
                continue;
            }
            double maxRise = owner.getMultipartStepUpHeight(state.part(), entity).resolve(
                    entity.maxUpStep(),
                    entity.getBbHeight()
            );
            if (maxRise <= 0.0d) {
                continue;
            }

            if (!blocksHorizontalSweep(state, startBox, halfExtents, horizontalMovement)) {
                continue;
            }

            double low = 0.0d;
            double high = maxRise;
            if (blocksHorizontalSweep(
                    state,
                    startBox.move(0.0d, high, 0.0d),
                    halfExtents,
                    horizontalMovement
            )) {
                continue;
            }
            for (int iteration = 0; iteration < SLOPE_ASCENT_STEPS; iteration++) {
                double middle = (low + high) * 0.5d;
                AABB raisedProbe = startBox.move(0.0d, middle, 0.0d);
                if (blocksHorizontalSweep(state, raisedProbe, halfExtents, horizontalMovement)) {
                    low = middle;
                } else {
                    high = middle;
                }
            }

            double rise = Math.min(maxRise, high + CONTACT_SKIN);
            AABB raisedBox = startBox.move(0.0d, rise, 0.0d);
            Vec3 steppedHorizontal = clipStepHorizontalMovement(entity, raisedBox, desired);
            AABB raisedCandidateBox = raisedBox.move(steppedHorizontal.x, 0.0d, steppedHorizontal.z);
            Optional<GeoMultipartHitboxMath.SupportSurface> support = state.part().findSupportSurface(
                    state.pose(),
                    raisedCandidateBox.getCenter(),
                    halfExtents.x,
                    halfExtents.y,
                    halfExtents.z,
                    rise + CONTACT_SKIN,
                    MIN_UPWARD_NORMAL_Y
            );
            if (support.isEmpty()) {
                continue;
            }

            GeoMultipartHitboxMath.SupportSurface surface = support.get();
            double landedRise = rise - Math.max(0.0d, surface.descent());
            if (landedRise <= CONTACT_SKIN || landedRise > maxRise + CONTACT_SKIN) {
                continue;
            }
            AABB candidateBox = startBox.move(
                    steppedHorizontal.x,
                    landedRise,
                    steppedHorizontal.z
            );
            Vec3 normal = surface.normal();
            if (!allowsStepDirection(
                        owner.restrictsMultipartStepUpDirection(state.part(), entity),
                        normal,
                        steppedHorizontal
                    )
                    || !isStandableSlope(owner, normal)
                    || !GeoMultipartServerHitHelper.isVanillaSpaceEmpty(entity.level(), entity, candidateBox)
                    || isOccupiedExcept(entity.level(), entity, candidateBox, state)) {
                continue;
            }

            Vec3 candidate = new Vec3(steppedHorizontal.x, landedRise, steppedHorizontal.z);
            double horizontal = candidate.x * candidate.x + candidate.z * candidate.z;
            if (horizontal + MIN_MOVEMENT_SQUARED >= bestHorizontal
                    && (horizontal > bestHorizontal + MIN_MOVEMENT_SQUARED || candidate.y > best.y)) {
                best = candidate;
                bestHorizontal = horizontal;
            }
        }

        return best;
    }

    private static boolean blocksHorizontalSweep(
            GeoMultipartPartState state,
            AABB startBox,
            Vec3 halfExtents,
            Vec3 horizontalMovement
    ) {
        return state.part().sweepAgainst(
                state.pose(),
                startBox.getCenter(),
                halfExtents.x,
                halfExtents.y,
                halfExtents.z,
                horizontalMovement
        ).isPresent();
    }

    private static Vec3 clipStepHorizontalMovement(Entity entity, AABB raisedBox, Vec3 desired) {
        Vec3 horizontal = new Vec3(desired.x, 0.0d, desired.z);
        AABB searchBox = raisedBox.expandTowards(horizontal);
        List<VoxelShape> entityShapes = entity.level().getEntityCollisions(entity, searchBox);
        Vec3 vanillaResolved = Entity.collideBoundingBox(
                entity,
                horizontal,
                raisedBox,
                entity.level(),
                entityShapes
        );
        return clipMovement(entity.level(), entity, raisedBox, vanillaResolved);
    }

    static boolean allowsStepDirection(boolean restricted, Vec3 normal, Vec3 movement) {
        if (!restricted) {
            return true;
        }
        double horizontalNormalSquared = normal.x * normal.x + normal.z * normal.z;
        return horizontalNormalSquared <= MIN_MOVEMENT_SQUARED
                || movement.x * normal.x + movement.z * normal.z < -MIN_MOVEMENT_SQUARED;
    }

    private static Vec3 resolveSteepSlopeMovement(
            Entity entity,
            Vec3 desired,
            Vec3 resolved,
            AABB startBox,
            Vec3 halfExtents,
            List<GeoMultipartPartState> parts
    ) {
        if (hasVanillaGroundSupport(entity, startBox)) {
            return null;
        }

        GeoMultipartPartState steepState = null;
        Vec3 steepNormal = null;
        double closestDescent = Double.POSITIVE_INFINITY;
        Vec3 center = startBox.getCenter();

        for (GeoMultipartPartState state : parts) {
            if (!state.part().canSupport(entity)) {
                continue;
            }

            Optional<GeoMultipartHitboxMath.SupportSurface> support = state.part().findSupportSurface(
                    state.pose(),
                    center,
                    halfExtents.x,
                    halfExtents.y,
                    halfExtents.z,
                    SLIDE_CONTACT_DEPTH,
                    MIN_UPWARD_NORMAL_Y,
                    SLOPE_CONTACT_TOLERANCE
            );
            if (support.isEmpty()
                    || isStandableSlope(state.part().getOwner(), support.get().normal())) {
                continue;
            }

            double descent = Math.abs(support.get().descent());
            if (descent < closestDescent) {
                closestDescent = descent;
                steepState = state;
                steepNormal = support.get().normal();
            }
        }

        if (steepState == null) {
            return null;
        }

        GeoMultipartEntity owner = steepState.part().getOwner();
        if (desired.y > CONTACT_SKIN) {
            Vec3 jump = preserveJumpWhileRejectingUphillMovement(
                    desired,
                    steepNormal,
                    owner.getMultipartMaxSlopeSlideSpeed()
            );
            return canApplySlopeMovement(entity, startBox, jump, steepState) ? jump : resolved;
        }

        Vec3 candidate = projectMovementDownSlope(
                desired,
                steepNormal,
                0.0d,
                owner.getMultipartMaxSlopeSlideSpeed()
        );
        if (canApplySlopeMovement(entity, startBox, candidate, steepState)) {
            return candidate;
        }

        Vec3 fallback = projectMovementDownSlope(
                Vec3.ZERO,
                steepNormal,
                0.0d,
                owner.getMultipartMaxSlopeSlideSpeed()
        );
        return canApplySlopeMovement(entity, startBox, fallback, steepState) ? fallback : resolved;
    }

    public static boolean hasVanillaGroundSupport(Entity entity, AABB box) {
        return entity.onGround()
                && !GeoMultipartServerHitHelper.isVanillaSpaceEmpty(
                        entity.level(),
                        entity,
                        box.move(0.0d, -SLIDE_CONTACT_DEPTH, 0.0d)
                );
    }

    private static boolean canApplySlopeMovement(
            Entity entity,
            AABB startBox,
            Vec3 movement,
            GeoMultipartPartState support
    ) {
        AABB candidateBox = startBox.move(movement);
        return GeoMultipartServerHitHelper.isVanillaSpaceEmpty(entity.level(), entity, candidateBox)
                && !isOccupiedExcept(entity.level(), entity, candidateBox, support);
    }

    static Vec3 projectMovementDownSlope(
            Vec3 desired,
            Vec3 normal,
            double slideAcceleration,
            double maximumSlideSpeed
    ) {
        Vec3 downhill = new Vec3(0.0d, -1.0d, 0.0d)
                .subtract(normal.scale(-normal.y));
        double downhillLength = downhill.length();
        if (downhillLength < MIN_MOVEMENT_SQUARED) {
            return desired;
        }
        downhill = downhill.scale(1.0d / downhillLength);

        Vec3 tangent = desired.subtract(normal.scale(desired.dot(normal)));
        double downhillSpeed = tangent.dot(downhill);
        Vec3 lateral = tangent.subtract(downhill.scale(downhillSpeed));
        double acceleratedSpeed = Math.max(0.0d, downhillSpeed) + Math.max(0.0d, slideAcceleration);
        double cappedSpeed = Math.min(Math.max(0.0d, maximumSlideSpeed), acceleratedSpeed);
        return lateral.add(downhill.scale(cappedSpeed));
    }

    static Vec3 preserveJumpWhileRejectingUphillMovement(
            Vec3 desired,
            Vec3 normal,
            double maximumSlideSpeed
    ) {
        Vec3 horizontalDownhill = new Vec3(normal.x, 0.0d, normal.z);
        double horizontalLength = horizontalDownhill.length();
        if (horizontalLength < MIN_MOVEMENT_SQUARED) {
            return desired;
        }
        horizontalDownhill = horizontalDownhill.scale(1.0d / horizontalLength);

        double downhillSpeed = desired.dot(horizontalDownhill);
        Vec3 lateral = new Vec3(desired.x, 0.0d, desired.z)
                .subtract(horizontalDownhill.scale(downhillSpeed));
        double retainedSpeed = Math.min(
                Math.max(0.0d, maximumSlideSpeed),
                Math.max(0.0d, downhillSpeed)
        );
        Vec3 retainedHorizontal = lateral.add(horizontalDownhill.scale(retainedSpeed));
        return new Vec3(retainedHorizontal.x, desired.y, retainedHorizontal.z);
    }

    private static boolean isOccupiedExcept(
            CollisionGetter world,
            Entity entity,
            AABB box,
            GeoMultipartPartState excluded
    ) {
        Vec3 halfExtents = halfExtentsOf(box);
        Vec3 center = box.getCenter();
        for (GeoMultipartPartState state : collectCollidableParts(world, entity, box.inflate(SEARCH_MARGIN))) {
            if (state.part() == excluded.part()) {
                continue;
            }
            if (state.part().intersectsAabb(
                    state.pose(), center, halfExtents.x, halfExtents.y, halfExtents.z)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns how far the given box has to rise to clear the hitbox, or 0 when it cannot within
     * {@code maxRise}.
     * <p>
     * An entity standing on a part is usually wider than the part - a player is 0.6 wide, a bone box is
     * often half that - so the shortest way out of a part that rose into it points sideways, and pushing
     * along it kicks the entity off its footing. Standing contact is resolved upwards instead, which is
     * what vanilla's own per-axis collision does for a block that grew under an entity.
     */
    public static double resolveVerticalSeparation(GeoMultipartPartState state, AABB box, double maxRise) {
        Vec3 halfExtents = halfExtentsOf(box);
        Vec3 center = box.getCenter();
        if (!state.part().intersectsAabb(state.pose(), center, halfExtents.x, halfExtents.y, halfExtents.z)) {
            return 0.0d;
        }

        if (state.part().intersectsAabb(state.pose(), center.add(0.0d, maxRise, 0.0d), halfExtents.x, halfExtents.y, halfExtents.z)) {
            return 0.0d;
        }

        double low = 0.0d;
        double high = maxRise;
        for (int iteration = 0; iteration < VERTICAL_SEPARATION_STEPS; iteration++) {
            double middle = (low + high) * 0.5d;
            if (state.part().intersectsAabb(state.pose(), center.add(0.0d, middle, 0.0d), halfExtents.x, halfExtents.y, halfExtents.z)) {
                low = middle;
            } else {
                high = middle;
            }
        }

        return high;
    }

    /**
     * Returns the shortest translation that frees the given box from every overlapping hitbox of one owner.
     */
    public static Vec3 resolvePenetration(GeoMultipartEntity multipart, Entity entity, AABB box) {
        Penetration deepest = resolveDeepestPenetration(multipart, entity, box);
        return deepest == null ? Vec3.ZERO : deepest.offset();
    }

    /**
     * Returns the deepest overlap of the given box with any hitbox of one owner, or {@code null} when the
     * box is free.
     */
    public static Penetration resolveDeepestPenetration(GeoMultipartEntity multipart, Entity entity, AABB box) {
        Vec3 halfExtents = halfExtentsOf(box);
        Vec3 center = box.getCenter();
        Penetration deepest = null;
        double deepestLength = 0.0d;

        for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(multipart)) {
            if (!state.enclosingBoxIntersects(box, 0.0d) || !state.part().canCollideWith(entity)) {
                continue;
            }

            Vec3 offset = state.part().computePenetration(state.pose(), center, halfExtents.x, halfExtents.y, halfExtents.z);
            double length = offset.lengthSqr();
            if (length > deepestLength) {
                deepestLength = length;
                deepest = new Penetration(state, offset);
            }
        }

        return deepest;
    }

    /**
     * Overlap of an entity box with a single hitbox.
     *
     * @param state the overlapped hitbox and its pose
     * @param offset shortest translation that frees the box
     */
    public record Penetration(GeoMultipartPartState state, Vec3 offset) {
        /**
         * Returns the overlapped hitbox.
         */
        public GeoEntityPart<?> part() {
            return this.state.part();
        }
    }

    /**
     * Returns the part the given box currently rests on, if any.
     */
    /**
     * Returns the surface the given box currently rests on, with the contact normal, if any.
     */
    public static Optional<SupportContact> findSupport(GeoMultipartEntity multipart, Entity entity, AABB box) {
        Vec3 halfExtents = halfExtentsOf(box);
        Vec3 center = box.getCenter();
        AABB probeBox = box.expandTowards(0.0d, -SLIDE_CONTACT_DEPTH, 0.0d);

        SupportContact closest = null;
        double closestTime = Double.POSITIVE_INFINITY;

        for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(multipart)) {
            if (!state.enclosingBoxIntersects(probeBox, 0.0d) || !state.part().canSupport(entity)) {
                continue;
            }

            Optional<GeoMultipartHitboxMath.SupportSurface> hit = state.part().findSupportSurface(
                    state.pose(),
                    center,
                    halfExtents.x,
                    halfExtents.y,
                    halfExtents.z,
                    SLIDE_CONTACT_DEPTH,
                    MIN_UPWARD_NORMAL_Y,
                    SLOPE_CONTACT_TOLERANCE
            );
            if (hit.isEmpty()) {
                continue;
            }

            double absoluteDescent = Math.abs(hit.get().descent());
            if (absoluteDescent < closestTime) {
                closestTime = absoluteDescent;
                closest = new SupportContact(state, hit.get().normal());
            }
        }

        return Optional.ofNullable(closest);
    }

    /**
     * Surface an entity rests on.
     *
     * @param state the supporting hitbox
     * @param normal contact normal, pointing away from the hitbox
     */
    public record SupportContact(GeoMultipartPartState state, Vec3 normal) {
        /**
         * Returns the surface tilt in degrees, 0 for a flat top face.
         */
        public double slopeDegrees() {
            return Math.toDegrees(Math.acos(Math.min(1.0d, Math.max(-1.0d, this.normal.y))));
        }

        /** Returns the downhill direction along the actual face, or {@link Vec3#ZERO} when flat. */
        public Vec3 downhillDirection() {
            return GeoMultipartCollisionSolver.downhillDirection(this.normal);
        }
    }

    static Vec3 downhillDirection(Vec3 normal) {
        Vec3 downhill = new Vec3(0.0d, -1.0d, 0.0d)
                .subtract(normal.scale(-normal.y));
        double length = downhill.length();
        return length < 1.0E-6d ? Vec3.ZERO : downhill.scale(1.0d / length);
    }

    public static boolean isStandableSlope(GeoMultipartEntity owner, Vec3 normal) {
        if (!owner.hasMultipartSlopeSliding()) {
            return normal.y > 0.0d;
        }
        return isStandableSlope(owner.getMultipartMaxStandableSlope(), normal);
    }

    static boolean isStandableSlope(double maximumSlopeDegrees, Vec3 normal) {
        double clampedAngle = Math.max(0.0d, Math.min(90.0d, maximumSlopeDegrees));
        double minimumNormalY = Math.cos(Math.toRadians(clampedAngle));
        return normal.y + MIN_UPWARD_NORMAL_Y >= minimumNormalY;
    }

    /**
     * Finds the part supporting an entity before this tick's part movement is applied to the entity.
     * Physics runs after multipart poses are updated, while nearby entities are still positioned on the
     * previous pose. Testing the new pose here intermittently loses narrow or rotating carriers before
     * they get a chance to carry their rider.
     */
    public static Optional<GeoMultipartPartState> findPreviousSupportingPart(
            GeoMultipartEntity multipart,
            Entity entity,
            AABB box
    ) {
        return findSupportingPart(multipart, entity, box, true);
    }

    /** Returns the part supporting the entity at the current multipart pose. */
    public static Optional<GeoMultipartPartState> findSupportingPart(
            GeoMultipartEntity multipart,
            Entity entity,
            AABB box
    ) {
        return findSupportingPart(multipart, entity, box, false);
    }

    private static Optional<GeoMultipartPartState> findSupportingPart(
            GeoMultipartEntity multipart,
            Entity entity,
            AABB box,
            boolean previous
    ) {
        Vec3 halfExtents = halfExtentsOf(box);
        Vec3 center = box.getCenter();

        GeoMultipartPartState closest = null;
        double closestTime = Double.POSITIVE_INFINITY;

        for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(multipart)) {
            if (!state.part().canSupport(entity)) {
                continue;
            }

            Optional<GeoMultipartHitboxMath.SupportSurface> hit = state.part().findSupportSurface(
                    previous ? state.previousPose() : state.pose(),
                    center,
                    halfExtents.x,
                    halfExtents.y,
                    halfExtents.z,
                    SUPPORT_PROBE_DEPTH,
                    MIN_UPWARD_NORMAL_Y,
                    SLOPE_CONTACT_TOLERANCE
            );
            if (hit.isEmpty() || !isStandableSlope(state.part().getOwner(), hit.get().normal())) {
                continue;
            }

            double absoluteDescent = Math.abs(hit.get().descent());
            if (absoluteDescent < closestTime) {
                closestTime = absoluteDescent;
                closest = state;
            }
        }

        return Optional.ofNullable(closest);
    }

    /**
     * Returns the collision states of every part that may block the given entity inside the search box.
     */
    public static List<GeoMultipartPartState> collectCollidableParts(CollisionGetter world, Entity entity, AABB searchBox) {
        List<GeoMultipartEntity> worldEntities = GeoMultipartServerHitHelper.multipartEntitiesIn(world);
        if (worldEntities.isEmpty()) {
            return List.of();
        }

        ArrayList<GeoMultipartPartState> parts = null;
        for (GeoMultipartEntity multipart : worldEntities) {
            if (!GeoMultipartServerHitHelper.isMultipartCandidate(world, entity, multipart, searchBox)) {
                continue;
            }

            for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(multipart)) {
                if (!state.part().canCollideWith(entity)) {
                    continue;
                }

                double reach = Math.abs(state.deltaX()) + Math.abs(state.deltaY()) + Math.abs(state.deltaZ());
                if (!state.enclosingBoxIntersects(searchBox, reach)) {
                    continue;
                }

                if (parts == null) {
                    parts = new ArrayList<>();
                }
                parts.add(state);
            }
        }
        return parts == null ? List.of() : parts;
    }

    public static boolean hasSupportFootprint(AABB first, AABB second) {
        double xOverlap = Math.min(first.maxX, second.maxX) - Math.max(first.minX, second.minX);
        double zOverlap = Math.min(first.maxZ, second.maxZ) - Math.max(first.minZ, second.minZ);
        return xOverlap >= MIN_SUPPORT_AXIS_OVERLAP && zOverlap >= MIN_SUPPORT_AXIS_OVERLAP;
    }

    public static Vec3 halfExtentsOf(AABB box) {
        return new Vec3(
                (box.maxX - box.minX) * 0.5d,
                (box.maxY - box.minY) * 0.5d,
                (box.maxZ - box.minZ) * 0.5d
        );
    }

    /**
     * Returns whether a movement of {@code desiredOffset} along {@code axis} should skip this part's
     * clip entirely because the box is already embedded in it past the contact skin.
     * <p>
     * Vanilla's own clip ignores shapes an entity already overlaps ({@code VoxelShape#collideX} only
     * looks at slices past the leading face), because an entity that cannot move inside a shape it is
     * stuck in can never get out. Freeing it is the push-out step's job, not the clip's - but only for
     * movement that continues toward the shortest way out. Movement that instead deepens the
     * embedding (e.g. gravity pulling a rider down through a part whose own motion embedded them from
     * above) must still be clipped, or the entity free-falls through the part with no resistance for as
     * long as the embedding persists.
     */
    private static boolean shouldBypassEmbeddedContact(
            GeoMultipartPartState state,
            Vec3 center,
            Vec3 halfExtents,
            Direction.Axis axis,
            double desiredOffset
    ) {
        Vec3 penetration = state.part().computePenetration(
                state.pose(),
                center,
                halfExtents.x,
                halfExtents.y,
                halfExtents.z
        );
        if (penetration.lengthSqr() <= CONTACT_SKIN * CONTACT_SKIN) {
            return false;
        }

        double penetrationOnAxis = switch (axis) {
            case X -> penetration.x;
            case Y -> penetration.y;
            case Z -> penetration.z;
        };
        return penetrationOnAxis == 0.0d || Math.signum(penetrationOnAxis) == Math.signum(desiredOffset);
    }

}
