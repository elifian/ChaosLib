package dev.elifian.chaoslib.common.multipart.runtime;

import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
import dev.elifian.chaoslib.common.multipart.collision.GeoMultipartPhysics;
import dev.elifian.chaoslib.common.client.multipart.GeoMultipartClientPoseStore;
import dev.elifian.chaoslib.common.client.multipart.GeoMultipartClientThrottle;
import dev.elifian.chaoslib.common.client.multipart.GeoMultipartHitboxHelper;
import dev.elifian.chaoslib.common.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPositionWriter;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPoseProvider;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPoseSource;
import dev.elifian.chaoslib.common.multipart.registry.GeoMultipartDefinitionRegistry;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;

public final class GeoMultipartRuntimeCoordinator {
    private GeoMultipartRuntimeCoordinator() {
    }

    @SuppressWarnings("unchecked")
    public static <T extends Entity & GeoMultipartEntity> GeoMultipartPartManager<T> getManager(T entity) {
        return GeoMultipartManagerStore.get(entity);
    }

    public static AABB getBroadPhaseBoundingBox(GeoMultipartEntity multipart) {
        if (!((Object) multipart instanceof Entity entity)) {
            AABB box = multipart.getMultipartPartManager().getMultipartEnclosingBoxOrNull();
            if (box == null) {
                throw new IllegalStateException("Multipart broad-phase box requested for non-entity owner");
            }
            return box;
        }

        GeoMultipartPartManager<?> manager = multipart.getMultipartPartManager();
        if (!entity.level().isClientSide) {
            AABB box = manager.getMultipartEnclosingBoxOrNull();
            return box != null ? box : entity.getBoundingBox();
        }
        AABB remembered = manager.clientBroadPhaseBoxOrNull();
        return remembered != null ? remembered : refreshClientBroadPhaseBox(entity, multipart, manager);
    }

    static AABB refreshClientBroadPhaseBox(Entity entity, GeoMultipartEntity multipart, GeoMultipartPartManager<?> manager) {
        GeoMultipartClientPoseStore.PoseSnapshot snapshot = GeoMultipartClientPoseStore.snapshot(entity);
        if (snapshot == null) {
            AABB box = manager.getMultipartEnclosingBoxOrNull();
            return box != null ? box : entity.getBoundingBox();
        }

        List<? extends GeoEntityPart<?>> parts = multipart.getMultipartParts();
        if (parts.isEmpty()) {
            return entity.getBoundingBox();
        }

        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        for (GeoEntityPart<?> part : parts) {
            GeoTrackedBonePose trackedPose = snapshot.getCurrentPoseOrNull(part.getTrackedBoneName());
            GeoTrackedBonePose collisionPose = trackedPose != null
                    ? GeoMultipartHitboxHelper.resolvePartPose(trackedPose, part)
                    : part.getTrackedPose();
            AABB partBox = part.computeEnclosingBox(collisionPose);
            minX = Math.min(minX, partBox.minX);
            minY = Math.min(minY, partBox.minY);
            minZ = Math.min(minZ, partBox.minZ);
            maxX = Math.max(maxX, partBox.maxX);
            maxY = Math.max(maxY, partBox.maxY);
            maxZ = Math.max(maxZ, partBox.maxZ);
        }

        AABB union = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
        manager.rememberClientBroadPhaseBox(union);
        return union;
    }

    public static GeoTrackedBonePose getCollisionPose(GeoMultipartEntity multipart, GeoEntityPart<?> part) {
        if ((Object) multipart instanceof Entity entity && entity.level().isClientSide) {
            GeoMultipartClientPoseStore.PoseSnapshot snapshot = GeoMultipartClientPoseStore.snapshot(entity);
            if (snapshot != null) {
                GeoTrackedBonePose trackedPose = snapshot.getCurrentPoseOrNull(part.getTrackedBoneName());
                if (trackedPose != null) {
                    return GeoMultipartHitboxHelper.resolvePartPose(trackedPose, part);
                }
            }

            return part.getTrackedPose();
        }

        return part.getTrackedPose();
    }

    public static void receiveTrackedBonePositions(GeoMultipartEntity multipart, Map<String, Vec3> positions) {
        if (positions == null || positions.isEmpty()) {
            return;
        }

        multipart.getMultipartPartManager().applyTrackedBonePositions(positions);
    }

    public static void receiveTrackedBonePoses(GeoMultipartEntity multipart, Map<String, GeoTrackedBonePose> poses) {
        if (poses == null || poses.isEmpty()) {
            return;
        }

        if ((Object) multipart instanceof Entity entity && entity.level().isClientSide) {
            GeoMultipartClientPoseStore.update(entity, poses);
            return;
        }

        GeoMultipartPartManager<?> manager = multipart.getMultipartPartManager();
        manager.applyTrackedBonePoses(poses, false);
        manager.invalidateMultipartEnclosingBox();
    }

    public static void assignPartIds(GeoMultipartEntity multipart, int entityId) {
        multipart.getMultipartPartManager().assignPartIds(entityId);
    }

    public static void syncPreviousPartPositions(GeoMultipartEntity multipart) {
        multipart.getMultipartPartManager().syncPreviousPartPositions();
    }

    public static void resetPreviousPartPositions(GeoMultipartEntity multipart) {
        GeoMultipartPartManager<?> manager = multipart.getMultipartPartManager();
        manager.resetPreviousPartPositions();
        manager.resetOwnerPositionTracking();
    }

    public static void tickPartPositions(GeoMultipartEntity multipart) {
        multipart.writeMultipartPositions((GeoMultipartPositionWriter<?>) multipart.getMultipartPartManager().getPositionWriter());
    }

    public static void onTickStart(GeoMultipartEntity multipart) {
        if (!((Object) multipart instanceof Entity entity) || entity.level().isClientSide) {
            return;
        }

        ServerLevel serverWorld = (ServerLevel) entity.level();
        GeoMultipartPartManager<?> manager = multipart.getMultipartPartManager();
        if (!manager.beginServerUpdate(multipart.shouldTickMultipartServerNow(serverWorld))) {
            return;
        }

        if (!manager.didServerUpdateActivateThisTick()) {
            manager.syncPreviousPartPositions();
        }
    }

    public static void onTickEnd(GeoMultipartEntity multipart) {
        if (!((Object) multipart instanceof Entity entity)) {
            return;
        }

        if (entity.level().isClientSide) {
            boolean fullRate = GeoMultipartClientThrottle.isFullRate(entity, multipart);
            if (multipart.writesOwnMultipartPoses()) {
                GeoMultipartPartManager<?> ownManager = multipart.getMultipartPartManager();
                ownManager.syncPreviousPartPositions();
                multipart.writeMultipartPositions(ownManager.getPositionWriter());
                ownManager.invalidateMultipartEnclosingBox();
            } else if (multipart.getMultipartPoseSource() == GeoMultipartPoseSource.SERVER_ANIMATION && (fullRate || GeoMultipartClientThrottle.isReducedTick(entity, multipart))) {
                GeoMultipartClientAnimationRuntime.predict(entity, multipart);
            }

            if (fullRate) {
                GeoMultipartPhysics.tick(multipart);
            }
            GeoMultipartPartManager<?> clientManager = multipart.getMultipartPartManager();
            GeoMultipartManagerStore.refresh(entity, clientManager);
            refreshClientBroadPhaseBox(entity, multipart, clientManager);
            return;
        }

        GeoMultipartPartManager<?> manager = multipart.getMultipartPartManager();
        GeoMultipartManagerStore.refresh(entity, manager);
        GeoMultipartPoseSource poseSource = multipart.getMultipartPoseSource();
        if (poseSource == GeoMultipartPoseSource.CLIENT_VISUAL_ONLY) {
            manager.finishServerUpdate();
            return;
        }
        if (!manager.isServerUpdateActive()) {
            manager.finishServerUpdate();
            return;
        }
        if (!manager.didServerUpdateActivateThisTick()) {
            manager.followOwnerMovement();
        }
        if (GeoMultipartDefinitionRegistry.hasServerOverrides()) {
            GeoMultipartDefinitionRegistry.Entry override = GeoMultipartDefinitionRegistry.getServerOverride(multipart.getMultipartDefinitionId()).orElse(null);
            if (override != null && override.compactHash() != manager.getRigHash()) {
                manager.applyDefinition(override.definition());
            }
        }
        writeAuthoritativePoses(multipart, entity, manager, poseSource);
        if (manager.didServerUpdateActivateThisTick()) {
            resetPreviousPartPositions(multipart);
        }
        manager.tickParts();
        manager.finishServerUpdate();
        GeoMultipartPhysics.tick(multipart);
        GeoMultipartServerPoseSync.tick(entity, multipart);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void writeAuthoritativePoses(
            GeoMultipartEntity multipart,
            Entity entity,
            GeoMultipartPartManager<?> manager,
            GeoMultipartPoseSource poseSource
    ) {
        if (poseSource == GeoMultipartPoseSource.SERVER_ANIMATION && GeoMultipartServerAnimationRuntime.write(entity, multipart, manager.getPositionWriter())) {
            return;
        }
        GeoMultipartPoseProvider provider = multipart.getMultipartPoseProvider();
        if (provider != null) {
            provider.writePoses(entity, manager.getPositionWriter(), ChaosTicks.of(entity.level()));
            return;
        }
        multipart.writeMultipartPositions(manager.getPositionWriter());
    }
}
