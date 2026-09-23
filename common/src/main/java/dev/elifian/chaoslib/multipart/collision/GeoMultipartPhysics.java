package dev.elifian.chaoslib.multipart.collision;

import dev.elifian.chaoslib.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoMultipartPushBehaviour;
import dev.elifian.chaoslib.api.multipart.GeoMultipartSweepResult;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartServerHitHelper;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartHitboxMath;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Post-movement multipart physics: carrying entities that stand on a moving hitbox, and pushing out
 * entities a hitbox has moved into.
 * <p>
 * Vanilla never has to do the first half for blocks, and does the second half outside the movement clip
 * as well - {@code Entity#push} for entities, {@code Entity#moveTowardsClosestSpace} for blocks that
 * appeared around an entity. Virtual hitboxes animate into standing entities every tick, so both are
 * mandatory here: the movement clip alone can only stop an entity that is still outside.
 */
public final class GeoMultipartPhysics {
    private static final double MIN_DELTA_SQUARED = 1.0E-12d;
    private static final double SEARCH_MARGIN = 1.0d;
    private static final double MAX_CARRY_DISTANCE = 4.0d;
    private static final double SKIN_WIDTH = 2.0E-3d;
    private static final double STUCK_DEPTH = 0.05d;
    private static final double MIN_UPWARD_NORMAL_Y = 0.0872d;
    private static final double MIN_RISE_BUDGET = 0.02d;
    private static final Map<Entity, SlideState> SLIDE_STATES =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Entity, CarrySupport> CARRY_SUPPORTS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private GeoMultipartPhysics() {
    }

    /**
     * Runs carry and push-out for every entity around the given multipart owner.
     * <p>
     * Each side simulates only the entities it owns: the server moves everything but players, the client
     * moves only the player it predicts, so neither fights the other's corrections.
     */
    public static void tick(GeoMultipartEntity multipart) {
        if (!((Object) multipart instanceof Entity owner) || owner.isRemoved()
                || !multipart.hasMultipartCollisions()) {
            return;
        }

        List<? extends GeoMultipartPartState> states = GeoMultipartCollisionView.statesOf(multipart);
        if (states.isEmpty()) {
            return;
        }

        Level level = owner.level();
        boolean clientSide = level.isClientSide;
        AABB searchBox = sweptBroadPhase(multipart, states).inflate(SEARCH_MARGIN);
        LinkedHashSet<Entity> entities = new LinkedHashSet<>(
                level.getEntities(owner, searchBox, candidate -> shouldSimulate(candidate, clientSide))
        );
        addRememberedRiders(multipart, clientSide, entities);
        if (entities.isEmpty()) {
            return;
        }

        for (Entity entity : entities) {
            if (hasCarrySupport(entity, multipart)) {
                applyCarry(multipart, entity);
                if (hasCarrySupport(entity, multipart)) {
                    continue;
                }
            }

            applyCarry(multipart, entity);
            if (hasCarrySupport(entity, multipart)) {
                continue;
            }

            if (applySweptSupport(multipart, entity) || applySlopeSliding(multipart, entity)) {
                continue;
            }
            applyPushOut(multipart, entity);
        }
    }

    /**
     * Includes both ends of every part's tick movement. Looking only around the current pose lets a
     * sufficiently fast part pass completely through an entity without either endpoint overlapping it.
     */
    private static AABB sweptBroadPhase(
            GeoMultipartEntity multipart,
            List<? extends GeoMultipartPartState> states
    ) {
        AABB bounds = multipart.getMultipartBroadPhaseBoundingBox();
        for (GeoMultipartPartState state : states) {
            bounds = bounds.minmax(state.part().computeEnclosingBox(state.previousPose()));
        }
        return bounds;
    }

    private static void addRememberedRiders(
            GeoMultipartEntity multipart,
            boolean clientSide,
            Set<Entity> entities
    ) {
        synchronized (CARRY_SUPPORTS) {
            for (Map.Entry<Entity, CarrySupport> entry : CARRY_SUPPORTS.entrySet()) {
                Entity entity = entry.getKey();
                CarrySupport support = entry.getValue();
                if (support.owner == multipart && shouldSimulate(entity, clientSide)) {
                    entities.add(entity);
                }
            }
        }
    }

    /**
     * Slides an entity off a hitbox surface too steep to stand on.
     *
     * @return whether the entity is sliding, in which case it is neither carried nor pushed this tick
     */
    public static boolean applySlopeSliding(GeoMultipartEntity multipart, Entity entity) {
        if (!multipart.hasMultipartSlopeSliding()) {
            clearSlideState(entity, multipart);
            return false;
        }

        if (GeoMultipartCollisionSolver.hasVanillaGroundSupport(entity, entity.getBoundingBox())) {
            clearSlideState(entity, multipart);
            return false;
        }

        Optional<GeoMultipartCollisionSolver.SupportContact> support =
                GeoMultipartCollisionSolver.findSupport(multipart, entity, entity.getBoundingBox());
        if (support.isEmpty()) {
            retainSlideState(entity, multipart);
            return false;
        }

        GeoMultipartCollisionSolver.SupportContact contact = support.get();
        double slope = contact.slopeDegrees();
        if (slope <= multipart.getMultipartMaxStandableSlope()) {
            clearSlideState(entity, multipart);
            return false;
        }

        if (contact.downhillDirection().lengthSqr() < MIN_DELTA_SQUARED) {
            return false;
        }

        Vec3 currentVelocity = entity.getDeltaMovement();
        if (currentVelocity.y > SKIN_WIDTH) {
            retainSlideState(entity, multipart);
            entity.setOnGround(false);
            return true;
        }

        Vec3 slidingVelocity = accelerateSlideVelocity(
                multipart,
                entity,
                currentVelocity,
                contact.normal(),
                multipart.getMultipartSlopeSlideAcceleration(),
                multipart.getMultipartMaxSlopeSlideSpeed()
        );
        entity.setDeltaMovement(slidingVelocity);
        entity.setOnGround(true);
        return true;
    }

    private static Vec3 accelerateSlideVelocity(
            GeoMultipartEntity multipart,
            Entity entity,
            Vec3 currentVelocity,
            Vec3 normal,
            double acceleration,
            double maximumSpeed
    ) {
        Vec3 downhill = GeoMultipartCollisionSolver.downhillDirection(normal);
        double currentDownhillSpeed = Math.max(0.0d, currentVelocity.dot(downhill));
        double targetSpeed;

        synchronized (SLIDE_STATES) {
            SlideState state = SLIDE_STATES.get(entity);
            if (state == null || state.owner != multipart || entity.tickCount - state.lastTick > 2) {
                state = new SlideState(multipart, currentDownhillSpeed, entity.tickCount - 1);
                SLIDE_STATES.put(entity, state);
            }

            if (state.lastTick != entity.tickCount) {
                state.speed = nextSlideSpeed(state.speed, currentDownhillSpeed, acceleration, maximumSpeed);
                state.lastTick = entity.tickCount;
            }
            targetSpeed = state.speed;
        }

        double requiredAcceleration = Math.max(0.0d, targetSpeed - currentDownhillSpeed);
        return GeoMultipartCollisionSolver.projectMovementDownSlope(
                currentVelocity,
                normal,
                requiredAcceleration,
                maximumSpeed
        );
    }

    static double nextSlideSpeed(
            double storedSpeed,
            double currentSpeed,
            double acceleration,
            double maximumSpeed
    ) {
        return Math.min(
                Math.max(0.0d, maximumSpeed),
                Math.max(storedSpeed, currentSpeed) + Math.max(0.0d, acceleration)
        );
    }

    private static void clearSlideState(Entity entity, GeoMultipartEntity multipart) {
        synchronized (SLIDE_STATES) {
            SlideState state = SLIDE_STATES.get(entity);
            if (state != null && state.owner == multipart) {
                SLIDE_STATES.remove(entity);
            }
        }
    }

    private static void retainSlideState(Entity entity, GeoMultipartEntity multipart) {
        synchronized (SLIDE_STATES) {
            SlideState state = SLIDE_STATES.get(entity);
            if (state != null && state.owner == multipart) {
                state.lastTick = entity.tickCount;
            }
        }
    }

    private static final class SlideState {
        private final GeoMultipartEntity owner;
        private double speed;
        private int lastTick;

        private SlideState(GeoMultipartEntity owner, double speed, int lastTick) {
            this.owner = owner;
            this.speed = speed;
            this.lastTick = lastTick;
        }
    }

    /**
     * Moves an entity standing on a hitbox along with that hitbox.
     * <p>
     * The surface delta is evaluated at the entity's current feet every tick. This preserves the
     * entity's own walking instead of rigidly binding it to a stale local point on an interpolated part.
     * The last supporting bone is retained briefly so a fast swing does not drop the entity when the
     * support probe misses for a tick or two.
     */
    public static void applyCarry(GeoMultipartEntity multipart, Entity entity) {
        Optional<GeoMultipartPartState> detected =
                GeoMultipartCollisionSolver.findPreviousSupportingPart(multipart, entity, entity.getBoundingBox());
        GeoMultipartPartState state = detected
                .filter(candidate -> multipart.canMultipartCarry(candidate.part(), entity))
                .orElse(null);

        CarrySupport remembered = supportOf(entity, multipart);
        if (state != null) {
            rememberSupport(entity, multipart, state);
        } else if (remembered != null
                && entity.tickCount - remembered.lastSupportedTick <= multipart.getMultipartCarryGraceTicks()) {
            state = findState(multipart, remembered.boneName);
        } else {
            forgetSupport(entity, multipart);
        }

        if (state == null) {
            return;
        }

        AABB riderBox = entity.getBoundingBox();
        Vec3 contactPoint = new Vec3(
                (riderBox.minX + riderBox.maxX) * 0.5d,
                riderBox.minY,
                (riderBox.minZ + riderBox.maxZ) * 0.5d
        );
        Vec3 delta = state.part().surfaceDeltaAt(state.previousPose(), state.pose(), contactPoint);
        if (delta.lengthSqr() < MIN_DELTA_SQUARED || delta.lengthSqr() > MAX_CARRY_DISTANCE * MAX_CARRY_DISTANCE) {
            return;
        }

        AABB carriedBox = entity.getBoundingBox().move(delta);
        if (!GeoMultipartServerHitHelper.isVanillaSpaceEmpty(entity.level(), entity, carriedBox)) {
            return;
        }

        entity.setPos(entity.getX() + delta.x, entity.getY() + delta.y, entity.getZ() + delta.z);
        Vec3 movement = entity.getDeltaMovement();
        if (movement.y < 0.0d) {
            entity.setDeltaMovement(movement.x, 0.0d, movement.z);
        }
        entity.setOnGround(true);
        entity.fallDistance = 0.0f;
    }

    /**
     * Catches a supporting face that crosses an entity completely between two poses.
     * <p>
     * Endpoint overlap and the ordinary support probe cannot see this case. Sweeping the entity in the
     * opposite direction of the moving surface gives the exact contact time for translational movement;
     * using the surface delta also accounts for the local motion produced by a rotating bone. Only an
     * upward, standable face is handled here - side contacts remain governed by the configured push
     * behaviour.
     */
    private static boolean applySweptSupport(GeoMultipartEntity multipart, Entity entity) {
        AABB box = entity.getBoundingBox();
        Vec3 center = box.getCenter();
        double halfExtentX = (box.maxX - box.minX) * 0.5d;
        double halfExtentY = (box.maxY - box.minY) * 0.5d;
        double halfExtentZ = (box.maxZ - box.minZ) * 0.5d;
        SweptSupport closest = null;

        for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(multipart)) {
            if (!state.part().canSupport(entity)) {
                continue;
            }

            Vec3 surfaceMotion = state.part().surfaceDeltaAt(state.previousPose(), state.pose(), center);
            double motionSquared = surfaceMotion.lengthSqr();
            if (motionSquared < MIN_DELTA_SQUARED
                    || motionSquared > MAX_CARRY_DISTANCE * MAX_CARRY_DISTANCE) {
                continue;
            }

            Optional<GeoMultipartSweepResult> swept = state.part().sweepAgainst(
                    state.previousPose(),
                    center,
                    halfExtentX,
                    halfExtentY,
                    halfExtentZ,
                    surfaceMotion.scale(-1.0d)
            );
            if (swept.isEmpty()) {
                continue;
            }

            GeoMultipartSweepResult hit = swept.get();
            double normalMotion = surfaceMotion.dot(hit.normal());
            if (normalMotion <= SKIN_WIDTH
                    || !GeoMultipartCollisionSolver.isStandableSlope(multipart, hit.normal())) {
                continue;
            }

            if (closest == null || hit.time() < closest.hit.time()) {
                closest = new SweptSupport(state, hit, normalMotion);
            }
        }

        if (closest == null) {
            return false;
        }

        double remainingMotion = closest.normalMotion * (1.0d - closest.hit.time()) + SKIN_WIDTH;
        if (!tryMove(entity, closest.hit.normal().scale(remainingMotion))) {
            return false;
        }

        if (multipart.canMultipartCarry(closest.state.part(), entity)) {
            rememberSupport(entity, multipart, closest.state);
        }
        Vec3 movement = entity.getDeltaMovement();
        if (movement.y < 0.0d) {
            entity.setDeltaMovement(movement.x, 0.0d, movement.z);
        }
        entity.setOnGround(true);
        entity.fallDistance = 0.0f;
        return true;
    }

    private record SweptSupport(
            GeoMultipartPartState state,
            GeoMultipartSweepResult hit,
            double normalMotion
    ) {
    }

    private static void rememberSupport(Entity entity, GeoMultipartEntity multipart, GeoMultipartPartState state) {
        synchronized (CARRY_SUPPORTS) {
            CARRY_SUPPORTS.put(entity, new CarrySupport(
                    multipart,
                    state.part().getTrackedBoneName(),
                    entity.tickCount
            ));
        }
    }

    private static CarrySupport supportOf(Entity entity, GeoMultipartEntity multipart) {
        synchronized (CARRY_SUPPORTS) {
            CarrySupport support = CARRY_SUPPORTS.get(entity);
            return support != null && support.owner == multipart ? support : null;
        }
    }

    private static boolean hasCarrySupport(Entity entity, GeoMultipartEntity multipart) {
        return supportOf(entity, multipart) != null;
    }

    private static void forgetSupport(Entity entity, GeoMultipartEntity multipart) {
        synchronized (CARRY_SUPPORTS) {
            CarrySupport support = CARRY_SUPPORTS.get(entity);
            if (support != null && support.owner == multipart) {
                CARRY_SUPPORTS.remove(entity);
            }
        }
    }

    private static GeoMultipartPartState findState(GeoMultipartEntity multipart, String boneName) {
        for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(multipart)) {
            if (boneName.equals(state.part().getTrackedBoneName())) {
                return state;
            }
        }

        return null;
    }

    private static final class CarrySupport {
        private final GeoMultipartEntity owner;
        private final String boneName;
        private final int lastSupportedTick;

        private CarrySupport(GeoMultipartEntity owner, String boneName, int lastSupportedTick) {
            this.owner = owner;
            this.boneName = boneName;
            this.lastSupportedTick = lastSupportedTick;
        }
    }

    /**
     * Pushes an entity out of any hitbox it currently overlaps.
     * <p>
     * Contact from below is treated as standing on the hitbox: the entity is placed on the surface and
     * keeps its own vertical movement, so it can walk and jump on a part instead of being launched.
     * Only sideways contact gets an impulse, which is also what vanilla's {@code Entity#push} does - it
     * pushes on the horizontal plane only.
     */
    public static void applyPushOut(GeoMultipartEntity multipart, Entity entity) {
        AABB box = entity.getBoundingBox();
        GeoMultipartCollisionSolver.Penetration penetration =
                GeoMultipartCollisionSolver.resolveDeepestPenetration(multipart, entity, box);
        if (penetration == null) {
            return;
        }

        double depth = penetration.offset().length();
        if (depth <= SKIN_WIDTH) {
            return;
        }

        Vec3 direction = penetration.offset().scale(1.0d / depth);
        double maxStep = multipart.getMultipartMaxPushOutPerTick(entity);
        double correctedDepth = Math.min(depth, maxStep);

        double riseBudget = riseBudget(penetration.state());
        double supportRise = penetration.state().part().canSupport(entity)
                ? GeoMultipartCollisionSolver.resolveVerticalSeparation(penetration.state(), box, Math.max(maxStep, riseBudget))
                : 0.0d;
        Optional<GeoMultipartHitboxMath.SupportSurface> supportSurface =
                supportRise > SKIN_WIDTH
                ? penetration.state().part().findSupportSurface(
                        penetration.state().pose(),
                        box.getCenter().add(0.0d, supportRise + SKIN_WIDTH, 0.0d),
                        (box.maxX - box.minX) * 0.5d,
                        (box.maxY - box.minY) * 0.5d,
                        (box.maxZ - box.minZ) * 0.5d,
                        SKIN_WIDTH * 2.0d,
                        MIN_UPWARD_NORMAL_Y
                )
                : Optional.empty();
        boolean restsOnRealFace = supportSurface.isPresent()
                && GeoMultipartCollisionSolver.isStandableSlope(
                        penetration.state().part().getOwner(),
                        supportSurface.get().normal()
                );
        if (restsOnRealFace) {
            double requested = supportRise > SKIN_WIDTH ? supportRise : correctedDepth;
            applySupportContact(entity, Math.min(requested, riseBudget));
            return;
        }

        GeoMultipartPushBehaviour behaviour = multipart.getMultipartPushBehaviour(penetration.part(), entity);
        if (behaviour == GeoMultipartPushBehaviour.NONE) {
            if (depth > STUCK_DEPTH && multipart.freesStuckMultipartEntities(entity)) {
                separate(entity, direction, correctedDepth);
            }
            return;
        }

        if (behaviour == GeoMultipartPushBehaviour.PUSH_OUT
                || (depth > STUCK_DEPTH && multipart.freesStuckMultipartEntities(entity))) {
            separate(entity, direction, correctedDepth);
        }

        double impulse = multipart.getMultipartPushImpulse(entity);
        if (impulse > 0.0d && entity.isPushable()) {
            entity.push(direction.x * impulse, 0.0d, direction.z * impulse);
        }
    }

    private static void separate(Entity entity, Vec3 direction, double depth) {
        Vec3 correction = direction.scale(depth);
        if (tryMove(entity, correction)) {
            return;
        }

        if (tryMove(entity, new Vec3(correction.x, 0.0d, correction.z))) {
            return;
        }

        if (tryMove(entity, new Vec3(0.0d, depth, 0.0d))) {
            return;
        }

        tryMove(entity, correction.scale(0.5d));
    }

    /**
     * Returns how far an entity may be lifted this tick: no further than the hitbox itself rose.
     * <p>
     * Lifting by the whole overlap instead makes an entity standing on an animating bone hop upwards in
     * steps of the push-out cap rather than riding the surface.
     */
    private static double riseBudget(GeoMultipartPartState state) {
        return Math.max(MIN_RISE_BUDGET, state.deltaY() + SKIN_WIDTH);
    }

    private static void applySupportContact(Entity entity, double depth) {
        if (!tryMove(entity, new Vec3(0.0d, depth, 0.0d))) {
            return;
        }

        Vec3 movement = entity.getDeltaMovement();
        if (movement.y < 0.0d) {
            entity.setDeltaMovement(movement.x, 0.0d, movement.z);
        }
        entity.setOnGround(true);
        entity.fallDistance = 0.0f;
    }

    private static boolean tryMove(Entity entity, Vec3 offset) {
        if (offset.lengthSqr() < MIN_DELTA_SQUARED) {
            return false;
        }

        AABB movedBox = entity.getBoundingBox().move(offset);
        if (!GeoMultipartServerHitHelper.isVanillaSpaceEmpty(entity.level(), entity, movedBox)) {
            return false;
        }

        entity.setPos(entity.getX() + offset.x, entity.getY() + offset.y, entity.getZ() + offset.z);
        return true;
    }

    private static boolean shouldSimulate(Entity entity, boolean clientSide) {
        if (entity.noPhysics || entity.isSpectator() || entity.isPassenger() || entity.isRemoved()) {
            return false;
        }

        if (entity instanceof Player player) {
            return clientSide && player.isLocalPlayer();
        }

        return !clientSide;
    }
}
