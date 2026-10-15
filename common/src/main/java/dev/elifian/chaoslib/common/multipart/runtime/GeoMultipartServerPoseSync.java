package dev.elifian.chaoslib.common.multipart.runtime;

import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
import dev.elifian.chaoslib.common.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartPoseSnapshotS2CPacket;
import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.common.multipart.registry.GeoMultipartDefinitionRegistry;
import dev.elifian.chaoslib.common.multipart.registry.GeoMultipartDefinitionServerSync;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.UUID;

public final class GeoMultipartServerPoseSync {
    private static final Map<Entity, State> STATES = new WeakHashMap<>();

    private GeoMultipartServerPoseSync() {
    }

    public static void tick(Entity entity, GeoMultipartEntity multipart) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        State state = STATES.computeIfAbsent(entity, ignored -> new State());
        long gameTime = ChaosTicks.server();
        List<ServerPlayer> trackingPlayers = multipart.getMultipartTrackingPlayers(serverLevel);
        if (trackingPlayers.isEmpty()) {
            state.players.clear();
            return;
        }

        long currentRigHash = multipart.getMultipartPartManager().getRigHash();
        if (state.definition == null || state.definition.compactHash() != currentRigHash) {
            state.definition = GeoMultipartDefinitionRegistry.registerServer(
                    multipart.getMultipartPartManager().getDefinition()
            );
        }
        long definitionHash = state.definition.compactHash();

        List<? extends GeoEntityPart<?>> parts = multipart.getMultipartParts();
        double threshold = Math.max(0.0d, multipart.getMultipartSyncPositionThreshold());
        double thresholdSquared = threshold * threshold;
        float rotationThreshold = multipart.getMultipartSyncRotationThresholdDot();
        int intervalTicks = multipart.getMultipartSyncIntervalTicks();
        int reducedIntervalTicks = Math.max(intervalTicks, multipart.getMultipartReducedSyncIntervalTicks());
        double reducedDistanceSquared = multipart.getMultipartReducedUpdateDistanceSquared();
        int forcedIntervalTicks = Math.max(1, multipart.getMultipartForcedSyncIntervalTicks());

        for (int index = 0; index < trackingPlayers.size(); index++) {
            ServerPlayer player = trackingPlayers.get(index);
            int playerIntervalTicks = player.distanceToSqr(entity) > reducedDistanceSquared
                    ? reducedIntervalTicks
                    : intervalTicks;
            PlayerState playerState = state.players.computeIfAbsent(player.getUUID(), ignored -> new PlayerState());
            playerState.seenTick = gameTime;
            if (!playerState.knowsDefinition(definitionHash)) {
                GeoMultipartDefinitionServerSync.sendManifest(player, state.definition);
                playerState.onDefinitionChanged(definitionHash);
            }
            sendToPlayer(
                    entity, player, playerState, parts, gameTime, definitionHash,
                    thresholdSquared, rotationThreshold, playerIntervalTicks, forcedIntervalTicks
            );
        }
        if (state.players.size() != trackingPlayers.size()) {
            state.players.values().removeIf(playerState -> playerState.seenTick != gameTime);
        }
    }

    private static void sendToPlayer(
            Entity entity,
            ServerPlayer player,
            PlayerState state,
            List<? extends GeoEntityPart<?>> parts,
            long gameTime,
            long definitionHash,
            double thresholdSquared,
            float rotationThreshold,
            int intervalTicks,
            int forcedIntervalTicks
    ) {
        boolean full = state.lastFullTick == Long.MIN_VALUE || gameTime - state.lastFullTick >= forcedIntervalTicks;
        if (!full && intervalTicks > 0 && gameTime - state.lastSentTick < intervalTicks
                && gameTime >= state.lastSentTick) {
            return;
        }

        GeoTrackedBonePose[] lastSent = state.lastSentFor(parts.size());
        ArrayList<GeoMultipartPoseSnapshotS2CPacket.Entry> entries = null;
        for (int index = 0; index < parts.size(); index++) {
            GeoEntityPart<?> part = parts.get(index);
            int partId = part.getPartIndex();
            if (partId < 0 || partId >= lastSent.length) {
                continue;
            }
            GeoTrackedBonePose pose = part.getTrackedPose();
            GeoTrackedBonePose previous = lastSent[partId];
            if (!full && previous != null
                    && previous.squaredDistanceTo(pose) <= thresholdSquared
                    && previous.rotationDot(pose) >= rotationThreshold) {
                continue;
            }
            if (entries == null) {
                entries = new ArrayList<>(full ? parts.size() : 4);
            }
            entries.add(new GeoMultipartPoseSnapshotS2CPacket.Entry(partId, pose));
            lastSent[partId] = pose;
        }

        if (entries != null) {
            Services.NETWORK.sendToPlayer(player, new GeoMultipartPoseSnapshotS2CPacket(
                    entity.getId(), definitionHash, parts.size(), gameTime, full, false, entries
            ));
            state.stopped = false;
            state.lastSentTick = gameTime;
            if (full) {
                state.lastFullTick = gameTime;
            }
        } else if (!state.stopped) {
            Services.NETWORK.sendToPlayer(player, new GeoMultipartPoseSnapshotS2CPacket(
                    entity.getId(), definitionHash, parts.size(), gameTime, false, true, List.of()
            ));
            state.stopped = true;
            state.lastSentTick = gameTime;
        }
    }

    private static final class State {
        private final Map<UUID, PlayerState> players = new HashMap<>();
        private GeoMultipartDefinitionRegistry.Entry definition;
    }

    private static final class PlayerState {
        private GeoTrackedBonePose[] lastSent = new GeoTrackedBonePose[0];
        private long lastFullTick = Long.MIN_VALUE;
        private long lastSentTick = Long.MIN_VALUE;
        private long seenTick = Long.MIN_VALUE;
        private boolean stopped;
        private boolean definitionKnown;
        private long definitionHash;

        private GeoTrackedBonePose[] lastSentFor(int partCount) {
            if (this.lastSent.length != partCount) {
                this.lastSent = new GeoTrackedBonePose[partCount];
            }
            return this.lastSent;
        }

        private boolean knowsDefinition(long hash) {
            return this.definitionKnown && this.definitionHash == hash;
        }

        private void onDefinitionChanged(long hash) {
            this.definitionKnown = true;
            this.definitionHash = hash;
            Arrays.fill(this.lastSent, null);
            this.lastFullTick = Long.MIN_VALUE;
            this.lastSentTick = Long.MIN_VALUE;
            this.stopped = false;
        }
    }
}
