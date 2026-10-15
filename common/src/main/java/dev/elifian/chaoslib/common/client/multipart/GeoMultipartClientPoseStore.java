package dev.elifian.chaoslib.common.client.multipart;

import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.common.api.multipart.GeoEntityPart;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartPoseSnapshotS2CPacket;
import net.minecraft.world.entity.Entity;
import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
import dev.elifian.chaoslib.common.tick.ChaosClientTicks;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.multipart.registry.GeoMultipartDefinitionRegistry;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.LinkedHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import net.minecraft.resources.ResourceLocation;

@ClientOnly
public final class GeoMultipartClientPoseStore {
    private static final int MAX_SERVER_FRAMES = 8;
    private static final double MAX_EXTRAPOLATION_TICKS = 1.0d;
    private static final Map<Entity, EntityPoseFrame> SERVER_POSES = new WeakHashMap<>();
    private static final Map<Entity, EntityPoseFrame> VISUAL_POSES = new WeakHashMap<>();
    private static final Map<Entity, EntityPoseFrame> PREDICTED_POSES = new WeakHashMap<>();
    private static final Map<Entity, GeoMultipartPoseSnapshotS2CPacket> PENDING_SNAPSHOTS = new WeakHashMap<>();

    private GeoMultipartClientPoseStore() {
    }

    public static void update(Entity entity, Map<String, GeoTrackedBonePose> poses) {
        updateVisual(entity, poses);
    }

    public static void updateVisual(Entity entity, Map<String, GeoTrackedBonePose> poses) {
        if (poses.isEmpty()) {
            VISUAL_POSES.remove(entity);
            return;
        }

        EntityPoseFrame frame = VISUAL_POSES.computeIfAbsent(entity, ignored -> new EntityPoseFrame());
        frame.update(entity.tickCount, ChaosClientTicks.local(), poses, false);
    }

    public static void updatePredicted(Entity entity, Map<String, GeoTrackedBonePose> poses) {
        if (poses.isEmpty()) {
            PREDICTED_POSES.remove(entity);
            return;
        }

        EntityPoseFrame frame = PREDICTED_POSES.computeIfAbsent(entity, ignored -> new EntityPoseFrame());
        frame.update(entity.tickCount, ChaosClientTicks.local(), poses, false);
    }

    public static boolean hasCurrentPredictedPose(Entity entity) {
        EntityPoseFrame frame = PREDICTED_POSES.get(entity);
        return frame != null && frame.isCurrent(entity.tickCount, ChaosClientTicks.local());
    }

    public static void receiveServerSnapshot(
            Entity entity,
            GeoMultipartEntity multipart,
            GeoMultipartPoseSnapshotS2CPacket packet
    ) {
        if (packet.rigHash() != multipart.getMultipartPartManager().getRigHash()) {
            GeoMultipartDefinitionRegistry.Entry definition = GeoMultipartDefinitionRegistry
                    .getClient(multipart.getMultipartDefinitionId(), packet.rigHash()).orElse(null);
            if (definition != null) {
                multipart.getMultipartPartManager().applyDefinition(definition.definition());
                SERVER_POSES.remove(entity);
            } else {
                if (packet.full()) {
                    PENDING_SNAPSHOTS.put(entity, packet);
                }
                return;
            }
        }
        if (packet.partCount() != multipart.getMultipartParts().size()) {
            SERVER_POSES.remove(entity);
            return;
        }
        EntityPoseFrame frame = SERVER_POSES.computeIfAbsent(entity, ignored -> new EntityPoseFrame());
        ChaosClientTicks.receive(packet.serverTick());
        if (packet.stopped()) {
            frame.stop(packet.serverTick());
            return;
        }

        Map<String, GeoTrackedBonePose> poses = packet.full()
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(frame.latestReceived);
        for (GeoMultipartPoseSnapshotS2CPacket.Entry entry : packet.entries()) {
            GeoEntityPart<?> part = multipart.getMultipartPartManager().getPart(entry.partId()).orElse(null);
            if (part != null) {
                poses.put(part.getTrackedBoneName(), entry.pose());
            }
        }
        frame.receiveAuthoritative(entity.tickCount, packet.serverTick(), poses);
        PENDING_SNAPSHOTS.remove(entity);
    }

    public static void onDefinitionAvailable(ResourceLocation definitionId, long compactHash) {
        ArrayList<Entity> owners = new ArrayList<>(PENDING_SNAPSHOTS.keySet());
        for (Entity owner : owners) {
            if (!(owner instanceof GeoMultipartEntity multipart)
                    || !multipart.getMultipartDefinitionId().equals(definitionId)) {
                continue;
            }
            GeoMultipartPoseSnapshotS2CPacket packet = PENDING_SNAPSHOTS.get(owner);
            if (packet == null || packet.rigHash() != compactHash) {
                continue;
            }
            PENDING_SNAPSHOTS.remove(owner);
            receiveServerSnapshot(owner, multipart, packet);
        }
    }

    public static void clearAuthoritative() {
        SERVER_POSES.clear();
        PENDING_SNAPSHOTS.clear();
    }

    public static PoseSnapshot snapshot(Entity entity) {
        EntityPoseFrame frame = PREDICTED_POSES.get(entity);
        if (frame == null || !frame.hasReceivedPoses()) {
            frame = SERVER_POSES.get(entity);
        }
        if (frame == null || !frame.hasReceivedPoses()) {
            frame = VISUAL_POSES.get(entity);
        }
        if (frame == null) {
            return null;
        }
        double interpolationDelay = entity instanceof GeoMultipartEntity multipart
                ? Math.max(0.0d, multipart.getMultipartInterpolationDelayTicks())
                : 4.0d;
        frame.sample(entity.tickCount, ChaosTicks.client(0.0f), interpolationDelay);
        return frame.snapshot();
    }

    public static Optional<GeoTrackedBonePose> getPose(Entity entity, String boneName, float partialTick) {
        PoseSnapshot snapshot = snapshot(entity);
        if (snapshot == null) {
            return Optional.empty();
        }
        return snapshot.getPose(boneName, partialTick);
    }

    public static GeoTrackedBonePose getPoseOrNull(Entity entity, String boneName, float partialTick) {
        PoseSnapshot snapshot = snapshot(entity);
        return snapshot == null ? null : snapshot.getPoseOrNull(boneName, partialTick);
    }

    public static boolean hasPoses(Entity entity) {
        PoseSnapshot snapshot = snapshot(entity);
        return snapshot != null && snapshot.hasPoses();
    }

    public static boolean hasPose(Entity entity, String boneName) {
        PoseSnapshot snapshot = snapshot(entity);
        return snapshot != null && snapshot.hasPose(boneName);
    }

    static final class EntityPoseFrame {
        private final Object2ObjectOpenHashMap<String, GeoTrackedBonePose> localA = new Object2ObjectOpenHashMap<>();
        private final Object2ObjectOpenHashMap<String, GeoTrackedBonePose> localB = new Object2ObjectOpenHashMap<>();
        private Map<String, GeoTrackedBonePose> previous = Map.of();
        private Map<String, GeoTrackedBonePose> current = Map.of();
        private int lastAge = Integer.MIN_VALUE;
        private long lastServerTick = Long.MIN_VALUE;
        private boolean authoritative;
        private boolean stopped;
        private Map<String, GeoTrackedBonePose> latestReceived = Map.of();
        private final Deque<ServerFrame> serverFrames = new ArrayDeque<>();
        private PoseSnapshot snapshot = PoseSnapshot.EMPTY;
        private int sampledAge = Integer.MIN_VALUE;
        private long sampledServerTick = Long.MIN_VALUE;

        void update(
                int age, long serverTick, Map<String, GeoTrackedBonePose> poses, boolean authoritative) {
            Object2ObjectOpenHashMap<String, GeoTrackedBonePose> target =
                    this.current == this.localA ? this.localB : this.localA;
            if (this.lastAge != age || this.lastServerTick != serverTick) {
                this.previous = this.current;
                this.lastAge = age;
                this.lastServerTick = serverTick;
            }
            target.clear();
            target.putAll(poses);
            this.current = target;
            if (this.previous.isEmpty()) {
                Object2ObjectOpenHashMap<String, GeoTrackedBonePose> initialPrevious =
                        target == this.localA ? this.localB : this.localA;
                initialPrevious.clear();
                initialPrevious.putAll(poses);
                this.previous = initialPrevious;
            }

            this.authoritative = authoritative;
            this.stopped = false;
            this.snapshot = new PoseSnapshot(
                    this.previous, this.current, this.lastAge, this.lastServerTick, this.authoritative, this.stopped
            );
        }

        boolean isCurrent(int age, long gameTime) {
            return !this.current.isEmpty() && this.lastAge == age && this.lastServerTick == gameTime;
        }

        void receiveAuthoritative(int age, long serverTick, Map<String, GeoTrackedBonePose> poses) {
            if (serverTick <= this.lastServerTick) {
                return;
            }
            this.latestReceived = Map.copyOf(poses);
            this.serverFrames.addLast(new ServerFrame(serverTick, this.latestReceived));
            while (this.serverFrames.size() > MAX_SERVER_FRAMES) {
                this.serverFrames.removeFirst();
            }
            this.lastServerTick = serverTick;
            this.lastAge = age;
            this.authoritative = true;
            this.stopped = false;
        }

        void sample(int age, double clockTick, double interpolationDelay) {
            if (!this.authoritative || this.serverFrames.isEmpty()) {
                return;
            }
            if (this.sampledAge == age && this.sampledServerTick == this.lastServerTick) {
                return;
            }
            this.sampledAge = age;
            this.sampledServerTick = this.lastServerTick;
            double targetTick = clockTick - interpolationDelay;
            ServerFrame beforeBefore = null;
            ServerFrame before = null;
            ServerFrame after = null;
            for (ServerFrame serverFrame : this.serverFrames) {
                if (serverFrame.tick <= targetTick) {
                    beforeBefore = before;
                    before = serverFrame;
                } else {
                    after = serverFrame;
                    break;
                }
            }
            Map<String, GeoTrackedBonePose> sampled;
            if (before == null) {
                sampled = this.serverFrames.peekFirst().poses;
            } else if (after != null) {
                sampled = blend(before, after, (targetTick - before.tick) / (double) (after.tick - before.tick));
            } else if (beforeBefore != null && !this.stopped && targetTick > before.tick) {
                double ahead = Math.min(targetTick - before.tick, MAX_EXTRAPOLATION_TICKS);
                sampled = blend(beforeBefore, before, 1.0d + ahead / (before.tick - beforeBefore.tick));
            } else {
                sampled = before.poses;
            }
            this.previous = this.current.isEmpty() ? sampled : this.current;
            this.current = sampled;
            this.lastAge = age;
            this.snapshot = new PoseSnapshot(
                    this.previous, this.current, this.lastAge, this.lastServerTick, true, this.stopped
            );
        }

        private void stop(long serverTick) {
            this.lastServerTick = serverTick;
            this.previous = this.current;
            this.stopped = true;
            this.snapshot = new PoseSnapshot(
                    this.previous, this.current, this.lastAge, this.lastServerTick, this.authoritative, true
            );
        }

        private static Map<String, GeoTrackedBonePose> blend(ServerFrame from, ServerFrame to, double delta) {
            LinkedHashMap<String, GeoTrackedBonePose> sampled = new LinkedHashMap<>(to.poses.size());
            for (Map.Entry<String, GeoTrackedBonePose> entry : to.poses.entrySet()) {
                GeoTrackedBonePose fromPose = from.poses.get(entry.getKey());
                sampled.put(entry.getKey(), fromPose == null
                        ? entry.getValue()
                        : fromPose.lerp(entry.getValue(), (float) delta));
            }
            return sampled;
        }

        PoseSnapshot snapshot() {
            return this.snapshot;
        }

        boolean hasReceivedPoses() {
            return !this.latestReceived.isEmpty() || !this.current.isEmpty();
        }

        private record ServerFrame(long tick, Map<String, GeoTrackedBonePose> poses) {
        }
    }

    public static final class PoseSnapshot {
        private static final PoseSnapshot EMPTY = new PoseSnapshot(
                Map.of(), Map.of(), Integer.MIN_VALUE, Long.MIN_VALUE, false, true
        );

        private final Map<String, GeoTrackedBonePose> previous;
        private final Map<String, GeoTrackedBonePose> current;
        private final int age;
        private final long serverTick;
        private final boolean authoritative;
        private final boolean stopped;

        private PoseSnapshot(
                Map<String, GeoTrackedBonePose> previous,
                Map<String, GeoTrackedBonePose> current,
                int age,
                long serverTick,
                boolean authoritative,
                boolean stopped
        ) {
            this.previous = previous;
            this.current = current;
            this.age = age;
            this.serverTick = serverTick;
            this.authoritative = authoritative;
            this.stopped = stopped;
        }

        public Optional<GeoTrackedBonePose> getPose(String boneName, float partialTick) {
            GeoTrackedBonePose pose = getPoseOrNull(boneName, partialTick);
            return pose == null ? Optional.empty() : Optional.of(pose);
        }

        public GeoTrackedBonePose getPoseOrNull(String boneName, float partialTick) {
            GeoTrackedBonePose currentPose = this.current.get(boneName);
            if (currentPose == null) {
                return null;
            }
            if (partialTick <= 0.0f) {
                return this.previous.getOrDefault(boneName, currentPose);
            }
            if (partialTick >= 1.0f) {
                return currentPose;
            }

            GeoTrackedBonePose previousPose = this.previous.getOrDefault(boneName, currentPose);
            return previousPose == currentPose ? currentPose : previousPose.lerp(currentPose, partialTick);
        }

        public GeoTrackedBonePose getCurrentPoseOrNull(String boneName) {
            return this.current.get(boneName);
        }

        public GeoTrackedBonePose getPreviousPoseOrNull(String boneName) {
            GeoTrackedBonePose previousPose = this.previous.get(boneName);
            return previousPose != null ? previousPose : this.current.get(boneName);
        }

        public Object cacheToken() {
            return this.current;
        }

        public int age() {
            return this.age;
        }

        public long serverTick() {
            return this.serverTick;
        }

        public boolean authoritative() {
            return this.authoritative;
        }

        public boolean stopped() {
            return this.stopped;
        }

        public boolean hasPoses() {
            return !this.current.isEmpty();
        }

        public boolean hasPose(String boneName) {
            return this.current.containsKey(boneName);
        }
    }
}
