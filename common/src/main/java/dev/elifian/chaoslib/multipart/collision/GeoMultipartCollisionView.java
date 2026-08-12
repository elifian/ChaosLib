package dev.elifian.chaoslib.multipart.collision;

import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.api.multipart.GeoMultipartPoseSource;
import dev.elifian.chaoslib.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.client.multipart.GeoMultipartClientPoseStore;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Side-aware view of multipart hitbox poses.
 * <p>
 * On the server the authoritative poses live on the parts themselves; on the client they live in
 * {@link GeoMultipartClientPoseStore}, because part poses arrive as sync packets and are interpolated.
 * Physics must read whichever side it runs on, otherwise the client never blocks the player it is
 * predicting movement for.
 * <p>
 * Both sides hand out a cached list: the server reuses the part manager's own snapshot list, the client
 * rebuilds only when a new pose packet replaced the pose map. Collision queries run many times per
 * entity per tick, so rebuilding this list per query would dominate their cost.
 */
public final class GeoMultipartCollisionView {
    private static final Map<Entity, ClientStateCache> CLIENT_STATES = new WeakHashMap<>();
    private static final int MAX_POSE_AGE_TICKS = 20;

    private GeoMultipartCollisionView() {
    }

    /**
     * Returns the collision state of every part of the given owner for the side it is queried from.
     */
    public static List<? extends GeoMultipartPartState> statesOf(GeoMultipartEntity multipart) {
        if ((Object) multipart instanceof Entity entity
                && entity.level().isClientSide
                && multipart.getMultipartPoseSource() != GeoMultipartPoseSource.SERVER) {
            return clientStates(multipart, entity);
        }

        return multipart.getMultipartPartManager().getPartSnapshots();
    }

    private static List<? extends GeoMultipartPartState> clientStates(GeoMultipartEntity multipart, Entity entity) {
        GeoMultipartClientPoseStore.PoseSnapshot snapshot = GeoMultipartClientPoseStore.snapshot(entity);
        if (snapshot == null || !snapshot.hasPoses()) {
            return List.of();
        }

        if (!snapshot.stopped() && entity.tickCount - snapshot.age() > MAX_POSE_AGE_TICKS) {
            return List.of();
        }

        ClientStateCache cached = CLIENT_STATES.get(entity);
        Object token = snapshot.cacheToken();
        if (cached != null && cached.token == token && cached.age == entity.tickCount) {
            return cached.states;
        }

        List<? extends GeoEntityPart<?>> parts = multipart.getMultipartParts();
        ArrayList<ClientPartState> states = new ArrayList<>(parts.size());
        for (GeoEntityPart<?> part : parts) {
            GeoTrackedBonePose trackedPose = snapshot.getCurrentPoseOrNull(part.getTrackedBoneName());
            if (trackedPose == null) {
                continue;
            }

            GeoTrackedBonePose previousTrackedPose = snapshot.getPreviousPoseOrNull(part.getTrackedBoneName());
            GeoTrackedBonePose pose = part.resolveTrackedPose(trackedPose);
            GeoTrackedBonePose previousPose = previousTrackedPose == null
                    ? pose
                    : part.resolveTrackedPose(previousTrackedPose);
            states.add(new ClientPartState(part, pose, previousPose, part.computeEnclosingBox(pose)));
        }

        List<ClientPartState> resolvedStates = List.copyOf(states);
        CLIENT_STATES.put(entity, new ClientStateCache(token, entity.tickCount, resolvedStates));
        return resolvedStates;
    }

    private record ClientPartState(
            GeoEntityPart<?> part,
            GeoTrackedBonePose pose,
            GeoTrackedBonePose previousPose,
            AABB enclosingBox
    ) implements GeoMultipartPartState {
    }

    private record ClientStateCache(Object token, int age, List<ClientPartState> states) {
    }
}
