package dev.elifian.chaoslib.common.multipart.interaction;

import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.common.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.common.multipart.collision.GeoMultipartCollisionSolver;
import dev.elifian.chaoslib.common.multipart.collision.GeoMultipartCollisionView;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedBlockCollision;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartManagerStore;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartPartManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Predicate;

public final class GeoMultipartServerHitHelper {
    private static final double GLOBAL_MULTIPART_PROJECTILE_SEARCH_MARGIN = 1.0E-7d;
    private static final double GLOBAL_MULTIPART_COLLISION_SEARCH_MARGIN = 1.0E-7d;
    private static final double SUPPORT_CONTACT_TOLERANCE = 1.0E-6d * 8.0d;
    private static final double SNEAK_CLIP_STEP = 0.05d;
    private static final WeakHashMap<CollisionGetter, WorldMultipartSnapshot> WORLD_MULTIPART_SNAPSHOTS =
            new WeakHashMap<>();

    private GeoMultipartServerHitHelper() {
    }

    public static Optional<GeoMultipartHitResult> findOwnerCollisionHit(GeoMultipartEntity multipart, Vec3 from,
            Vec3 to) {
        return findOwnerCollisionHit(multipart, from, to, 0.0d);
    }

    public static Optional<GeoMultipartHitResult> findOwnerCollisionHit(GeoMultipartEntity multipart, Vec3 from,
            Vec3 to, double margin) {
        return findOwnerCollisionHit(multipart, from, to, margin, GeoEntityPart::hasCollision);
    }

    public static Optional<GeoMultipartHitResult> findOwnerCollisionHit(
            GeoMultipartEntity multipart,
            Vec3 from,
            Vec3 to,
            double margin,
            Predicate<GeoEntityPart<?>> partFilter
    ) {
        GeoMultipartHitResult best = null;
        AABB pathBox = createPathBox(from, to, margin, margin, margin);
        for (GeoMultipartPartManager.PartSnapshot snapshot : multipart.getMultipartPartManager().getPartSnapshots()) {
            GeoEntityPart<?> part = snapshot.part();
            if (!partFilter.test(part)) {
                continue;
            }

            GeoTrackedBonePose pose = snapshot.pose();
            AABB partBox = snapshot.enclosingBox();
            if (!partBox.intersects(pathBox)) {
                continue;
            }

            Optional<Vec3> hitPos = margin > 0.0d
                    ? partBox.inflate(margin).clip(from, to)
                    : part.raycast(pose, from, to);
            if (hitPos.isEmpty()) {
                continue;
            }

            double distanceSquared = from.distanceToSqr(hitPos.get());
            if (best == null || distanceSquared < best.distanceSquared()) {
                best = new GeoMultipartHitResult(part, hitPos.get(), distanceSquared);
            }
        }
        return Optional.ofNullable(best);
    }

    public static Optional<GeoMultipartHitResult> findOwnerCollisionHit(
            GeoMultipartEntity multipart,
            Vec3 from,
            Vec3 to,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ
    ) {
        return findOwnerCollisionHit(multipart, from, to, halfExtentX, halfExtentY, halfExtentZ,
                GeoEntityPart::hasCollision);
    }

    public static Optional<GeoMultipartHitResult> findOwnerCollisionHit(
            GeoMultipartEntity multipart,
            Vec3 from,
            Vec3 to,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ,
            Predicate<GeoEntityPart<?>> partFilter
    ) {
        GeoMultipartHitResult best = null;
        AABB pathBox = createPathBox(from, to, halfExtentX, halfExtentY, halfExtentZ);
        for (GeoMultipartPartManager.PartSnapshot snapshot : multipart.getMultipartPartManager().getPartSnapshots()) {
            GeoEntityPart<?> part = snapshot.part();
            if (!partFilter.test(part)) {
                continue;
            }

            GeoTrackedBonePose pose = snapshot.pose();
            AABB partBox = snapshot.enclosingBox();
            if (!partBox.inflate(halfExtentX, halfExtentY, halfExtentZ).intersects(pathBox)) {
                continue;
            }

            Optional<Vec3> hitPos = part.sweepAabbAgainst(pose, from, to, halfExtentX, halfExtentY, halfExtentZ);
            if (hitPos.isEmpty()) {
                continue;
            }

            double distanceSquared = from.distanceToSqr(hitPos.get());
            if (best == null || distanceSquared < best.distanceSquared()) {
                best = new GeoMultipartHitResult(part, hitPos.get(), distanceSquared);
            }
        }
        return Optional.ofNullable(best);
    }

    public static Optional<GeoEntityPart<?>> findOwnerCollisionPartAtPoint(GeoMultipartEntity multipart, Vec3 point) {
        return findOwnerCollisionPartAtPoint(multipart, point, GeoEntityPart::hasCollision);
    }

    public static Optional<GeoEntityPart<?>> findOwnerCollisionPartAtPoint(
            GeoMultipartEntity multipart,
            Vec3 point,
            Predicate<GeoEntityPart<?>> partFilter
    ) {
        GeoEntityPart<?> best = null;
        double bestDistanceSquared = Double.POSITIVE_INFINITY;
        for (GeoMultipartPartManager.PartSnapshot snapshot : multipart.getMultipartPartManager().getPartSnapshots()) {
            GeoEntityPart<?> part = snapshot.part();
            if (!partFilter.test(part)) {
                continue;
            }

            GeoTrackedBonePose pose = snapshot.pose();
            if (!snapshot.enclosingBox().contains(point)) {
                continue;
            }
            if (!part.containsPoint(pose, point)) {
                continue;
            }

            double distanceSquared = point.distanceToSqr(pose.x(), pose.y(), pose.z());
            if (distanceSquared < bestDistanceSquared) {
                bestDistanceSquared = distanceSquared;
                best = part;
            }
        }
        return Optional.ofNullable(best);
    }

    public static Optional<GeoMultipartHitResult> findWorldHit(
            CollisionGetter world,
            Entity source,
            Vec3 from,
            Vec3 to,
            AABB searchBox,
            Predicate<Entity> predicate,
            double maxDistanceSquared,
            double collisionMargin,
            Vec3 collisionHalfExtents
    ) {
        return findWorldHit(
                world,
                source,
                from,
                to,
                searchBox,
                predicate,
                maxDistanceSquared,
                collisionMargin,
                collisionHalfExtents,
                part -> part.canBeHitByProjectile(source)
        );
    }

    public static Optional<GeoMultipartHitResult> findWorldHit(
            CollisionGetter world,
            Entity source,
            Vec3 from,
            Vec3 to,
            AABB searchBox,
            Predicate<Entity> predicate,
            double maxDistanceSquared,
            double collisionMargin,
            Vec3 collisionHalfExtents,
            Predicate<GeoEntityPart<?>> partFilter
    ) {
        GeoMultipartHitResult best = null;
        AABB expandedSearchBox = searchBox.inflate(GLOBAL_MULTIPART_PROJECTILE_SEARCH_MARGIN);
        for (GeoMultipartEntity multipart : collectMultipartCandidates(world, source, expandedSearchBox, predicate)) {
            Optional<GeoMultipartHitResult> ownerHit = collisionHalfExtents != null
                    ? findOwnerCollisionHit(multipart, from, to, collisionHalfExtents.x, collisionHalfExtents.y,
                            collisionHalfExtents.z, partFilter)
                    : findOwnerCollisionHit(multipart, from, to, collisionMargin, partFilter);
            if (ownerHit.isEmpty()) {
                continue;
            }

            double distanceSquared = ownerHit.get().distanceSquared();
            if (distanceSquared > maxDistanceSquared) {
                continue;
            }

            if (best == null || distanceSquared < best.distanceSquared()) {
                best = ownerHit.get();
            }
        }
        return Optional.ofNullable(best);
    }

    public static Vec3 adjustMovementForMultipartCollisions(CollisionGetter world, Entity entity, AABB box,
            Vec3 movement) {
        return GeoMultipartCollisionSolver.clipMovement(world, entity, box, movement);
    }

    public static boolean hasMultipartCollision(CollisionGetter world, Entity source, AABB box) {
        return GeoMultipartCollisionSolver.isOccupied(world, source, box);
    }

    public static boolean isVanillaSpaceEmpty(CollisionGetter world, Entity entity, AABB box) {
        for (VoxelShape shape : world.getBlockCollisions(entity, box)) {
            if (!shape.isEmpty()) {
                return false;
            }
        }

        if (!world.getEntityCollisions(entity, box).isEmpty()) {
            return false;
        }

        if (entity == null) {
            return true;
        }

        WorldBorder worldBorder = world.getWorldBorder();
        if (!worldBorder.isInsideCloseToBorder(entity, box)) {
            return true;
        }

        return !Shapes.joinIsNotEmpty(worldBorder.getCollisionShape(), Shapes.create(box), BooleanOp.AND);
    }

    public static boolean isSpaceEmptyIncludingMultipart(CollisionGetter world, Entity entity, AABB box) {
        return isVanillaSpaceEmpty(world, entity, box) && !hasMultipartCollision(world, entity, box);
    }

    public static boolean isSpaceEmptyForPlayerPose(CollisionGetter world, Entity entity, AABB box) {
        if (!isVanillaSpaceEmpty(world, entity, box)) {
            return false;
        }

        Vec3 center = box.getCenter();
        double halfExtentX = (box.maxX - box.minX) * 0.5d;
        double halfExtentY = (box.maxY - box.minY) * 0.5d;
        double halfExtentZ = (box.maxZ - box.minZ) * 0.5d;
        for (GeoMultipartEntity multipart : multipartEntitiesIn(world)) {
            if (!multipart.allowsMultipartForcedPlayerPose()
                    || !isMultipartCandidate(world, entity, multipart, box)) {
                continue;
            }

            for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(multipart)) {
                if (!state.part().canCollideWith(entity)
                        || !state.enclosingBoxIntersects(box, 0.0d)) {
                    continue;
                }
                if (state.part().intersectsAabb(
                        state.pose(), center, halfExtentX, halfExtentY, halfExtentZ
                )) {
                    return false;
                }
            }
        }
        return true;
    }

    public static Vec3 clipMovementForMultipartSneaking(CollisionGetter world, Entity entity, AABB box, Vec3 movement) {
        if (!entity.isShiftKeyDown()
                || !entity.onGround()
                || movement.lengthSqr() < 1.0E-12d
                || entity.maxUpStep() <= 0.0f) {
            return movement;
        }

        double maxDrop = entity.maxUpStep();
        double x = movement.x;
        double z = movement.z;

        while (x != 0.0d && wouldSneakOffMultipartLedge(world, entity, box, x, 0.0d, maxDrop)) {
            x = trimSneakMovement(x);
        }

        while (z != 0.0d && wouldSneakOffMultipartLedge(world, entity, box, 0.0d, z, maxDrop)) {
            z = trimSneakMovement(z);
        }

        while (x != 0.0d && z != 0.0d && wouldSneakOffMultipartLedge(world, entity, box, x, z, maxDrop)) {
            x = trimSneakMovement(x);
            z = trimSneakMovement(z);
        }

        return new Vec3(x, movement.y, z);
    }

    public static List<GeoMultipartEntity> collectMultipartCandidates(
            CollisionGetter world,
            Entity source,
            AABB searchBox,
            Predicate<Entity> predicate
    ) {
        List<GeoMultipartEntity> worldEntities = multipartEntitiesIn(world);
        if (worldEntities.isEmpty()) {
            return List.of();
        }

        ArrayList<GeoMultipartEntity> candidates = null;
        for (GeoMultipartEntity multipart : worldEntities) {
            if (!isCandidateMultipart(world, source, multipart, searchBox, predicate)) {
                continue;
            }
            if (candidates == null) {
                candidates = new ArrayList<>(worldEntities.size());
            }
            candidates.add(multipart);
        }
        return candidates == null ? List.of() : candidates;
    }

    public static List<GeoMultipartEntity> multipartEntitiesIn(CollisionGetter world) {
        return snapshotWorldMultipartEntities(world);
    }

    public static boolean isMultipartCandidate(CollisionGetter world, Entity source, GeoMultipartEntity multipart,
            AABB searchBox) {
        return isCandidateMultipart(world, source, multipart, searchBox, null);
    }

    private static List<GeoMultipartEntity> snapshotWorldMultipartEntities(CollisionGetter world) {
        List<GeoMultipartEntity> globalSnapshot = GeoMultipartManagerStore.snapshotEntities();
        if (globalSnapshot.isEmpty()) {
            return List.of();
        }

        if (!(world instanceof ServerLevel serverWorld)) {
            return globalSnapshot;
        }

        WorldMultipartSnapshot cached = WORLD_MULTIPART_SNAPSHOTS.get(world);
        long gameTime = ChaosTicks.server();
        if (cached != null && cached.matches(gameTime, globalSnapshot)) {
            return cached.entities();
        }

        ArrayList<GeoMultipartEntity> filtered = new ArrayList<>(globalSnapshot.size());
        for (GeoMultipartEntity multipart : globalSnapshot) {
            if ((Object) multipart instanceof Entity entity && entity.level() == world && !entity.isRemoved()) {
                filtered.add(multipart);
            }
        }

        List<GeoMultipartEntity> worldSnapshot = filtered.isEmpty() ? List.of() : List.copyOf(filtered);
        WORLD_MULTIPART_SNAPSHOTS.put(world, new WorldMultipartSnapshot(gameTime, globalSnapshot, worldSnapshot));
        return worldSnapshot;
    }

    private static boolean isCandidateMultipart(
            CollisionGetter world,
            Entity source,
            GeoMultipartEntity multipart,
            AABB searchBox,
            Predicate<Entity> predicate
    ) {
        if (!((Object) multipart instanceof Entity entity)) {
            return false;
        }
        if (entity.isRemoved()) {
            return false;
        }
        if (entity.level() != world) {
            return false;
        }
        if (source != null && entity == source) {
            return false;
        }
        if (predicate != null && !predicate.test(entity)) {
            return false;
        }
        return multipart.getMultipartBroadPhaseBoundingBox().intersects(searchBox);
    }

    private static boolean wouldSneakOffMultipartLedge(
            CollisionGetter world,
            Entity entity,
            AABB box,
            double offsetX,
            double offsetZ,
            double maxDrop
    ) {
        AABB movedBox = box.move(offsetX, 0.0d, offsetZ);
        if (!isVanillaSpaceEmpty(world, entity, movedBox.move(0.0d, -maxDrop, 0.0d))) {
            return false;
        }

        return !hasMultipartSupportBelow(world, entity, movedBox, maxDrop)
                && !hasRetainedBlockSupportBelow(world, movedBox, maxDrop);
    }

    private static boolean hasRetainedBlockSupportBelow(CollisionGetter world, AABB box, double maxDrop) {
        if (!(world instanceof Level level)) {
            return false;
        }
        AABB searchBox = box.move(0.0d, -maxDrop, 0.0d).inflate(GLOBAL_MULTIPART_COLLISION_SEARCH_MARGIN);
        for (ChaosRetainedBlockCollision.Part part : ChaosRetainedBlockCollision.collectParts(level, searchBox)) {
            AABB collisionBox = part.enclosingBox();
            double top = collisionBox.maxY;
            if (top > box.minY + SUPPORT_CONTACT_TOLERANCE) {
                continue;
            }
            if (top < box.minY - maxDrop - SUPPORT_CONTACT_TOLERANCE) {
                continue;
            }
            if (GeoMultipartCollisionSolver.hasSupportFootprint(box, collisionBox)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasMultipartSupportBelow(CollisionGetter world, Entity entity, AABB box, double maxDrop) {
        AABB searchBox = box.move(0.0d, -maxDrop, 0.0d).inflate(GLOBAL_MULTIPART_COLLISION_SEARCH_MARGIN);
        for (GeoMultipartEntity multipart : collectMultipartCandidates(world, entity, searchBox, null)) {
            for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(multipart)) {
                if (!state.part().canSupport(entity)) {
                    continue;
                }

                ArrayList<AABB> collisionBoxes = new ArrayList<>();
                state.part().appendCollisionBoxes(state.pose(), searchBox, collisionBoxes);
                for (AABB collisionBox : collisionBoxes) {
                    double top = collisionBox.maxY;
                    if (top > box.minY + SUPPORT_CONTACT_TOLERANCE) {
                        continue;
                    }
                    if (top < box.minY - maxDrop - SUPPORT_CONTACT_TOLERANCE) {
                        continue;
                    }
                    if (GeoMultipartCollisionSolver.hasSupportFootprint(box, collisionBox)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static AABB createPathBox(Vec3 from, Vec3 to, double expandX, double expandY, double expandZ) {
        return new AABB(
                Math.min(from.x, to.x),
                Math.min(from.y, to.y),
                Math.min(from.z, to.z),
                Math.max(from.x, to.x),
                Math.max(from.y, to.y),
                Math.max(from.z, to.z)
        ).inflate(expandX, expandY, expandZ);
    }

    private static double trimSneakMovement(double value) {
        if (value > 0.0d) {
            return Math.max(0.0d, value - SNEAK_CLIP_STEP);
        }
        return Math.min(0.0d, value + SNEAK_CLIP_STEP);
    }

    private record WorldMultipartSnapshot(long gameTime, List<GeoMultipartEntity> sourceSnapshot,
            List<GeoMultipartEntity> entities) {
        private boolean matches(long gameTime, List<GeoMultipartEntity> sourceSnapshot) {
            return this.gameTime == gameTime && this.sourceSnapshot == sourceSnapshot;
        }
    }
}
