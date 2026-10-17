package dev.elifian.chaoslib.common.locomotion;

import dev.elifian.chaoslib.common.api.locomotion.GeoFootPlantingEntity;
import dev.elifian.chaoslib.common.api.locomotion.GeoFootRig;
import dev.elifian.chaoslib.common.api.locomotion.GeoLeg;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerEntity;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime.EvaluatedBonePose;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4fc;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

public final class GeoFootPlanting {
    public enum Channel {
        SERVER,
        CLIENT_TICK,
        CLIENT_FRAME
    }

    private static final Map<Channel, Map<Entity, GeoFootState>> STATES = new EnumMap<>(Channel.class);
    private static final Map<GeoFootRig, RigBones> RIG_BONES = new ConcurrentHashMap<>();
    private static final ThreadLocal<SavedPose> SAVED = ThreadLocal.withInitial(SavedPose::new);
    private static final float SETTLED_WEIGHT = 0.01f;

    static {
        for (Channel channel : Channel.values()) {
            STATES.put(channel, new WeakHashMap<>());
        }
    }

    private GeoFootPlanting() {
    }

    public static boolean applyLive(Entity entity, BakedGeoModel model, Matrix4fc root) {
        return entity instanceof GeoFootPlantingEntity planting && apply(entity, planting, model, GeoFootPose.LIVE, root, Channel.CLIENT_FRAME);
    }

    public static boolean applyLiveRestorable(Entity entity, BakedGeoModel model, Matrix4fc root) {
        if (!(entity instanceof GeoFootPlantingEntity planting)) {
            return false;
        }
        SavedPose saved = SAVED.get();
        saved.capture(model, planting.getFootRig());
        if (apply(entity, planting, model, GeoFootPose.LIVE, root, Channel.CLIENT_FRAME)) {
            return true;
        }
        saved.clear();
        return false;
    }

    public static void restoreLive() {
        SAVED.get().restore();
    }

    public static void applyEvaluated(Entity entity, BakedGeoModel model, Map<String, EvaluatedBonePose> evaluated, Matrix4fc root, Channel channel) {
        if (entity instanceof GeoFootPlantingEntity planting) {
            apply(entity, planting, model, GeoFootPose.Evaluated.of(evaluated), root, channel);
        }
    }

    public static boolean needsLivePose(Entity entity, BakedGeoModel model, Matrix4fc root) {
        if (!(entity instanceof GeoFootPlantingEntity planting)) {
            return false;
        }
        if (entity instanceof GeoWalkerEntity) {
            return GeoWalkerRuntime.hasClientBody(entity);
        }
        GeoFootState state = state(Channel.CLIENT_FRAME, entity);
        if (planting.getFootPlantingWeight() <= 0.0f && state.currentWeight() <= SETTLED_WEIGHT) {
            return false;
        }
        GeoFootRig rig = planting.getFootRig();
        GeoFootSolver solver = GeoFootSolver.get();
        if (!solver.measure(model, rig, GeoFootPose.Evaluated.of(Map.of()), root)) {
            return false;
        }
        state.offsets(entity, rig, solver, root.m31(), true, 0.0f);
        return !state.isFlat();
    }

    public static Set<String> withRigBones(Entity entity, Set<String> trackedBones) {
        if (!(entity instanceof GeoFootPlantingEntity planting)) {
            return trackedBones;
        }
        GeoFootRig rig = planting.getFootRig();
        RigBones cached = RIG_BONES.get(rig);
        if (cached != null && cached.trackedBones == trackedBones) {
            return cached.bones;
        }
        RigBones resolved = new RigBones(trackedBones, withRigBones(rig, trackedBones));
        RIG_BONES.put(rig, resolved);
        return resolved.bones;
    }

    public static Set<String> rigBones(GeoFootRig rig) {
        return withRigBones(rig, Set.of());
    }

    private static Set<String> withRigBones(GeoFootRig rig, Set<String> trackedBones) {
        HashSet<String> bones = new HashSet<>(trackedBones);
        bones.add(rig.pelvisBone());
        for (GeoLeg leg : rig.legs()) {
            bones.add(leg.hipBone());
            bones.add(leg.kneeBone());
            if (leg.footBone() != null) {
                bones.add(leg.footBone());
            }
        }
        return Set.copyOf(bones);
    }

    private static boolean apply(Entity entity, GeoFootPlantingEntity planting, BakedGeoModel model, GeoFootPose pose, Matrix4fc root, Channel channel) {
        if (planting instanceof GeoWalkerEntity walker) {
            return GeoWalkerRuntime.apply(entity, walker, model, pose, root, channel);
        }
        GeoFootState state = state(channel, entity);
        float seconds = state.advance();
        float weight = state.weight(planting.getFootPlantingWeight(), true, seconds);
        if (weight <= 0.0f) {
            return false;
        }
        GeoFootRig rig = planting.getFootRig();
        GeoFootSolver solver = GeoFootSolver.get();
        if (!solver.measure(model, rig, pose, root)) {
            return false;
        }
        solver.apply(pose, state.offsets(entity, rig, solver, root.m31(), true, seconds), weight);
        return true;
    }

    private static GeoFootState state(Channel channel, Entity entity) {
        return STATES.get(channel).computeIfAbsent(entity, ignored -> new GeoFootState());
    }

    private static final class SavedPose {
        private GeoBone[] bones = new GeoBone[0];
        private float[] channels = new float[0];
        private int count;

        private void capture(BakedGeoModel model, GeoFootRig rig) {
            this.clear();
            this.save(model, rig.pelvisBone());
            for (GeoLeg leg : rig.legs()) {
                this.save(model, leg.hipBone());
                this.save(model, leg.kneeBone());
                if (leg.footBone() != null) {
                    this.save(model, leg.footBone());
                }
            }
        }

        private void save(BakedGeoModel model, String name) {
            GeoBone bone = model.boneIndex().get(name);
            if (bone == null) {
                return;
            }
            if (this.count == this.bones.length) {
                this.bones = Arrays.copyOf(this.bones, Math.max(8, this.count * 2));
                this.channels = Arrays.copyOf(this.channels, this.bones.length * GeoFootPose.CHANNELS);
            }
            int offset = this.count * GeoFootPose.CHANNELS;
            this.channels[offset] = bone.getPosX();
            this.channels[offset + 1] = bone.getPosY();
            this.channels[offset + 2] = bone.getPosZ();
            this.channels[offset + 3] = bone.getRotX();
            this.channels[offset + 4] = bone.getRotY();
            this.channels[offset + 5] = bone.getRotZ();
            this.bones[this.count++] = bone;
        }

        private void restore() {
            for (int i = 0; i < this.count; i++) {
                GeoBone bone = this.bones[i];
                int offset = i * GeoFootPose.CHANNELS;
                bone.setPosX(this.channels[offset]);
                bone.setPosY(this.channels[offset + 1]);
                bone.setPosZ(this.channels[offset + 2]);
                bone.setRotX(this.channels[offset + 3]);
                bone.setRotY(this.channels[offset + 4]);
                bone.setRotZ(this.channels[offset + 5]);
            }
            this.clear();
        }

        private void clear() {
            Arrays.fill(this.bones, 0, this.count, null);
            this.count = 0;
        }
    }

    private record RigBones(Set<String> trackedBones, Set<String> bones) {
    }
}
