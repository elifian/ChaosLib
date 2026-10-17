package dev.elifian.chaoslib.common.multipart.collision;

import dev.elifian.chaoslib.common.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPoseSource;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.common.client.multipart.GeoMultipartClientPoseStore;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class GeoMultipartCollisionView {
    private static final Map<Entity, ClientStateCache> CLIENT_STATES = new WeakHashMap<>();
    private static final int MAX_POSE_AGE_TICKS = 20;

    private GeoMultipartCollisionView() {
    }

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

        ClientStateCache cache = CLIENT_STATES.computeIfAbsent(entity, ignored -> new ClientStateCache());
        Object token = snapshot.cacheToken();
        if (cache.token == token && cache.age == snapshot.age() && cache.serverTick == snapshot.serverTick()) {
            return cache.states;
        }

        List<? extends GeoEntityPart<?>> parts = multipart.getMultipartParts();
        int stateIndex = 0;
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
            ClientPartState state;
            if (stateIndex < cache.states.size()) {
                state = cache.states.get(stateIndex);
            } else {
                state = new ClientPartState();
                cache.states.add(state);
            }
            state.set(part, pose, previousPose, part.computeEnclosingBox(pose));
            stateIndex++;
        }

        if (stateIndex < cache.states.size()) {
            cache.states.subList(stateIndex, cache.states.size()).clear();
        }
        cache.token = token;
        cache.age = snapshot.age();
        cache.serverTick = snapshot.serverTick();
        return cache.states;
    }

    private static final class ClientPartState implements GeoMultipartPartState {
        private GeoEntityPart<?> part;
        private GeoTrackedBonePose pose;
        private GeoTrackedBonePose previousPose;
        private AABB enclosingBox;

        void set(
                GeoEntityPart<?> part,
                GeoTrackedBonePose pose,
                GeoTrackedBonePose previousPose,
                AABB enclosingBox
        ) {
            this.part = part;
            this.pose = pose;
            this.previousPose = previousPose;
            this.enclosingBox = enclosingBox;
        }

        @Override
        public GeoEntityPart<?> part() {
            return this.part;
        }

        @Override
        public GeoTrackedBonePose pose() {
            return this.pose;
        }

        @Override
        public GeoTrackedBonePose previousPose() {
            return this.previousPose;
        }

        @Override
        public AABB enclosingBox() {
            return this.enclosingBox;
        }
    }

    private static final class ClientStateCache {
        private final ArrayList<ClientPartState> states = new ArrayList<>();
        private Object token;
        private int age = Integer.MIN_VALUE;
        private long serverTick = Long.MIN_VALUE;
    }
}
