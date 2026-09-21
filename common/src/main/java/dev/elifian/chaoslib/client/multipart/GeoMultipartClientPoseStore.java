package dev.elifian.chaoslib.client.multipart;

import dev.elifian.chaoslib.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.network.s2c.GeoMultipartPoseSnapshotS2CPacket;
import net.minecraft.world.entity.Entity;

import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.multipart.registry.GeoMultipartDefinitionRegistry;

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
        frame.update(entity.tickCount, entity.level().getGameTime(), poses, false);
    }


    /**
     * Records this tick's client-predicted pose ({@code GeoMultipartClientAnimationRuntime}), computed
     * locally from the same model/animation assets and controllers the server uses. {@link #snapshot(Entity)}
     * prefers this source whenever it has data, since it tracks the drawn model with no network latency;
     * the buffered authoritative frames in {@link #SERVER_POSES} remain the fallback for entities prediction
     * cannot evaluate (missing assets, non-{@code GeoAnimatable} owners).
     */
    public static void updatePredicted(Entity entity, Map<String, GeoTrackedBonePose> poses) {
        if (poses.isEmpty()) {
            PREDICTED_POSES.remove(entity);
            return;
        }

        EntityPoseFrame frame = PREDICTED_POSES.computeIfAbsent(entity, ignored -> new EntityPoseFrame());
        frame.update(entity.tickCount, entity.level().getGameTime(), poses, false);
    }

    /** Returns whether client prediction already published this entity's pose during the current tick. */
    public static boolean hasCurrentPredictedPose(Entity entity) {
        EntityPoseFrame frame = PREDICTED_POSES.get(entity);
        return frame != null && frame.isCurrent(entity.tickCount, entity.level().getGameTime());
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
        frame.sample(entity.tickCount, entity.level().getGameTime(), interpolationDelay);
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
        private long sampledGameTime = Long.MIN_VALUE;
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

        void sample(int age, long clientGameTime, double interpolationDelay) {
            if (!this.authoritative || this.serverFrames.isEmpty()) {
                return;
            }
            if (this.sampledGameTime == clientGameTime && this.sampledServerTick == this.lastServerTick) {
                return;
            }
            this.sampledGameTime = clientGameTime;
            this.sampledServerTick = this.lastServerTick;
            double targetTick = clientGameTime - interpolationDelay;
            ServerFrame before = null;
            ServerFrame after = null;
            for (ServerFrame serverFrame : this.serverFrames) {
                if (serverFrame.tick <= targetTick) {
                    before = serverFrame;
                } else {
                    after = serverFrame;
                    break;
                }
            }
            if (before == null) {
                before = this.serverFrames.peekFirst();
            }
            if (after == null) {
                after = before;
            }
            float delta = before == after
                    ? 1.0f
                    : (float) ((targetTick - before.tick) / (double) (after.tick - before.tick));
            delta = Math.max(0.0f, Math.min(1.0f, delta));
            if (before == after) {
                this.previous = this.current.isEmpty() ? after.poses : this.current;
                this.current = after.poses;
            } else {
                LinkedHashMap<String, GeoTrackedBonePose> sampled = new LinkedHashMap<>(after.poses.size());
                for (Map.Entry<String, GeoTrackedBonePose> entry : after.poses.entrySet()) {
                    GeoTrackedBonePose beforePose = before.poses.get(entry.getKey());
                    sampled.put(entry.getKey(), beforePose == null
                            ? entry.getValue()
                            : beforePose.lerp(entry.getValue(), delta));
                }
                this.previous = this.current.isEmpty() ? sampled : this.current;
                this.current = sampled;
            }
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
