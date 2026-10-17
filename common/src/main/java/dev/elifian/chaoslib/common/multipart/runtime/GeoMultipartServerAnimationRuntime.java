package dev.elifian.chaoslib.common.multipart.runtime;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimatableManager;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.animatable.cache.AnimationRuntimeSide;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPositionWriter;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.locomotion.GeoFootPlanting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.Collections;
import java.util.WeakHashMap;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.Map;

public final class GeoMultipartServerAnimationRuntime {
    private static final float MOTION_ANIM_THRESHOLD = 0.015f;
    private static final Set<Entity> FAILED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final ThreadLocal<PoseWorkspace> WORKSPACE = ThreadLocal.withInitial(PoseWorkspace::new);
    private static final GeoMultipartModelCache CACHE = new GeoMultipartModelCache();

    private GeoMultipartServerAnimationRuntime() {
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static boolean write(
            Entity entity,
            GeoMultipartEntity multipart,
            GeoMultipartPositionWriter<?> writer
    ) {
        ResourceLocation modelResource = multipart.getMultipartModelResource();
        ResourceLocation animationResource = multipart.getMultipartAnimationResource();
        if (!(entity instanceof GeoAnimatable animatable) || !(entity.level() instanceof ServerLevel serverLevel) || modelResource == null || animationResource == null) {
            reportOnce(entity, "SERVER_ANIMATION requires a server-side GeoAnimatable with model and animation resources");
            return false;
        }

        ResourceManager resourceManager = serverLevel.getServer().getResourceManager();
        BakedGeoModel model;
        GeoAnimationData animations;
        try {
            model = CACHE.loadModel(modelResource, resourceManager);
            animations = GeoAnimationLoader.load(animationResource, resourceManager);
        } catch (RuntimeException exception) {
            reportOnce(entity, "Failed to load headless multipart assets " + modelResource + " / " + animationResource);
            return false;
        }

        AnimationState animationState = createAnimationState(animatable, entity);
        AnimatableManager manager = animatable.getAnimatableInstanceCache().getManager(AnimationRuntimeSide.SERVER_AUTHORITATIVE);
        manager.process(animationState);
        Set<String> trackedBones = multipart.getTrackedBones();
        Map<String, GeoAnimationRuntime.EvaluatedBonePose> evaluated = GeoAnimationRuntime.evaluateBonePoses(
                animations,
                manager.getPlaybackControllers(),
                animationState.getAnimationTick(),
                animationState,
                model.boneIndex()::get,
                CACHE.posedBones(modelResource, model, GeoFootPlanting.withRigBones(entity, trackedBones))
        );
        float bodyYaw = resolveBodyYaw(entity);
        float pitch = multipart.getMultipartRootPitchDegrees();
        GeoFootPlanting.applyEvaluated(entity, model, evaluated,
                rootTransform(entity.getX(), entity.getY(), entity.getZ(), bodyYaw, pitch),
                GeoFootPlanting.Channel.SERVER);

        writer.setPoses(buildWorldPoses(model, evaluated, trackedBones, entity.getX(), entity.getY(), entity.getZ(), bodyYaw, pitch));
        return true;
    }

    public static Map<String, GeoTrackedBonePose> buildWorldPoses(
            BakedGeoModel model,
            Map<String, GeoAnimationRuntime.EvaluatedBonePose> evaluated,
            Set<String> trackedBones,
            double worldX,
            double worldY,
            double worldZ,
            float bodyYaw
    ) {
        return buildWorldPoses(model, evaluated, trackedBones, worldX, worldY, worldZ, bodyYaw, 0.0f);
    }

    public static Map<String, GeoTrackedBonePose> buildWorldPoses(
            BakedGeoModel model,
            Map<String, GeoAnimationRuntime.EvaluatedBonePose> evaluated,
            Set<String> trackedBones,
            double worldX,
            double worldY,
            double worldZ,
            float bodyYaw,
            float pitchDegrees
    ) {
        LinkedHashMap<String, GeoTrackedBonePose> result = new LinkedHashMap<>(trackedBones.size());
        buildWorldPosesInto(
                model, evaluated, trackedBones, worldX, worldY, worldZ, bodyYaw, pitchDegrees, result
        );
        return result;
    }

    static void buildWorldPosesInto(
            BakedGeoModel model,
            Map<String, GeoAnimationRuntime.EvaluatedBonePose> evaluated,
            Set<String> trackedBones,
            double worldX,
            double worldY,
            double worldZ,
            float bodyYaw,
            float pitchDegrees,
            Map<String, GeoTrackedBonePose> result
    ) {
        result.clear();
        if (trackedBones.isEmpty()) {
            return;
        }

        PoseWorkspace workspace = WORKSPACE.get();
        Matrix4f root = workspace.matrix(0).translation((float) worldX, (float) worldY, (float) worldZ)
                .rotateY((float) Math.toRadians(180.0f - bodyYaw))
                .rotateX((float) Math.toRadians(pitchDegrees));
        for (GeoBone bone : model.topLevelBones()) {
            writeBoneHierarchy(bone, root, 1, workspace, evaluated, trackedBones, result);
            if (result.size() == trackedBones.size()) {
                break;
            }
        }
    }

    public static void applyEvaluatedPoseToModel(
            BakedGeoModel model,
            Map<String, GeoAnimationRuntime.EvaluatedBonePose> evaluated
    ) {
        model.resetPose();
        for (Map.Entry<String, GeoAnimationRuntime.EvaluatedBonePose> entry : evaluated.entrySet()) {
            GeoBone bone = model.getBone(entry.getKey()).orElse(null);
            if (bone == null) {
                continue;
            }
            GeoAnimationRuntime.EvaluatedBonePose pose = entry.getValue();
            bone.setPosX(pose.positionX());
            bone.setPosY(pose.positionY());
            bone.setPosZ(pose.positionZ());
            bone.setRotX(pose.rotationX());
            bone.setRotY(pose.rotationY());
            bone.setRotZ(pose.rotationZ());
            bone.setScaleX(pose.scaleX());
            bone.setScaleY(pose.scaleY());
            bone.setScaleZ(pose.scaleZ());
        }
    }

    public static Map<String, GeoTrackedBonePose> captureCpuRenderWorldPoses(
            BakedGeoModel model,
            Set<String> trackedBones,
            double worldX,
            double worldY,
            double worldZ,
            float bodyYaw
    ) {
        LinkedHashMap<String, GeoTrackedBonePose> result = new LinkedHashMap<>();
        Matrix4f root = rootTransform(worldX, worldY, worldZ, bodyYaw);
        for (GeoBone bone : model.topLevelBones()) {
            captureCpuRenderBone(bone, root, trackedBones, result);
        }
        return Map.copyOf(result);
    }

    public static Matrix4f rootTransform(double worldX, double worldY, double worldZ, float bodyYaw) {
        return rootTransform(worldX, worldY, worldZ, bodyYaw, 0.0f);
    }

    public static Matrix4f rootTransform(
            double worldX,
            double worldY,
            double worldZ,
            float bodyYaw,
            float pitchDegrees
    ) {
        return new Matrix4f()
                .translation((float) worldX, (float) worldY, (float) worldZ)
                .rotateY((float) Math.toRadians(180.0f - bodyYaw))
                .rotateX((float) Math.toRadians(pitchDegrees));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static AnimationState createAnimationState(GeoAnimatable animatable, Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return new AnimationState(animatable, 0.0f);
        }
        float limbSwingAmount = Math.min(living.walkAnimation.speed(0.0f), 1.0f);
        float limbSwing = living.walkAnimation.position(0.0f);
        if (living.isBaby()) {
            limbSwing *= 3.0f;
        }
        return new AnimationState(animatable, limbSwing, limbSwingAmount, 0.0f, isMoving(entity, limbSwingAmount));
    }

    private static boolean isMoving(Entity entity, float limbSwingAmount) {
        double displacementX = entity.getX() - entity.xo;
        double displacementZ = entity.getZ() - entity.zo;
        double velocityX = entity.getDeltaMovement().x;
        double velocityZ = entity.getDeltaMovement().z;
        double thresholdSquared = MOTION_ANIM_THRESHOLD * MOTION_ANIM_THRESHOLD;
        return Math.abs(limbSwingAmount) > MOTION_ANIM_THRESHOLD
                || displacementX * displacementX + displacementZ * displacementZ >= thresholdSquared
                || velocityX * velocityX + velocityZ * velocityZ >= thresholdSquared;
    }

    private static void reportOnce(Entity entity, String message) {
        if (FAILED.add(entity)) {
            ChaosLib.LOGGER.error("{} ({}); falling back to writeMultipartPositions", message, entity.getType());
        }
    }

    private static void captureCpuRenderBone(
            GeoBone bone,
            Matrix4f parent,
            Set<String> trackedBones,
            Map<String, GeoTrackedBonePose> result
    ) {
        float pivotX = bone.getPivotX() / 16.0f;
        float pivotY = bone.getPivotY() / 16.0f;
        float pivotZ = bone.getPivotZ() / 16.0f;
        Matrix4f world = new Matrix4f(parent)
                .translate(-bone.getPosX() / 16.0f, bone.getPosY() / 16.0f, bone.getPosZ() / 16.0f)
                .translate(pivotX, pivotY, pivotZ)
                .rotateZ(bone.getRotZ())
                .rotateY(bone.getRotY())
                .rotateX(bone.getRotX())
                .scale(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ())
                .translate(-pivotX, -pivotY, -pivotZ);
        if (trackedBones.contains(bone.getName())) {
            result.put(bone.getName(), GeoTrackedBonePose.fromMatrix(
                    world, bone.getPivotX(), bone.getPivotY(), bone.getPivotZ()
            ));
        }
        for (GeoBone child : bone.getChildBones()) {
            captureCpuRenderBone(child, world, trackedBones, result);
        }
    }

    private static void writeBoneHierarchy(
            GeoBone bone,
            Matrix4f parentMatrix,
            int depth,
            PoseWorkspace workspace,
            Map<String, GeoAnimationRuntime.EvaluatedBonePose> evaluated,
            Set<String> trackedBones,
            Map<String, GeoTrackedBonePose> result
    ) {
        GeoAnimationRuntime.EvaluatedBonePose pose = evaluated.get(bone.getName());
        float positionX = pose == null ? 0.0f : pose.positionX();
        float positionY = pose == null ? 0.0f : pose.positionY();
        float positionZ = pose == null ? 0.0f : pose.positionZ();
        float rotationX = pose == null ? bone.getInitialRotX() : pose.rotationX();
        float rotationY = pose == null ? bone.getInitialRotY() : pose.rotationY();
        float rotationZ = pose == null ? bone.getInitialRotZ() : pose.rotationZ();
        float scaleX = pose == null ? 1.0f : pose.scaleX();
        float scaleY = pose == null ? 1.0f : pose.scaleY();
        float scaleZ = pose == null ? 1.0f : pose.scaleZ();

        float pivotX = bone.getInitialPivotX() / 16.0f;
        float pivotY = bone.getInitialPivotY() / 16.0f;
        float pivotZ = bone.getInitialPivotZ() / 16.0f;
        Matrix4f world = workspace.matrix(depth).set(parentMatrix)
                .translate(-positionX / 16.0f, positionY / 16.0f, positionZ / 16.0f)
                .translate(pivotX, pivotY, pivotZ)
                .rotateZ(rotationZ)
                .rotateY(rotationY)
                .rotateX(rotationX)
                .scale(scaleX, scaleY, scaleZ)
                .translate(-pivotX, -pivotY, -pivotZ);

        if (trackedBones.contains(bone.getName())) {
            Vector3f worldPosition = world.transformPosition(pivotX, pivotY, pivotZ, workspace.position);
            Quaternionf worldRotation = world.getNormalizedRotation(workspace.rotation).normalize();
            result.put(bone.getName(), new GeoTrackedBonePose(
                    worldPosition.x, worldPosition.y, worldPosition.z,
                    worldRotation.x, worldRotation.y, worldRotation.z, worldRotation.w
            ));
            if (result.size() == trackedBones.size()) {
                return;
            }
        }

        for (GeoBone child : bone.getChildBones()) {
            writeBoneHierarchy(child, world, depth + 1, workspace, evaluated, trackedBones, result);
            if (result.size() == trackedBones.size()) {
                return;
            }
        }
    }

    private static final class PoseWorkspace {
        private final Vector3f position = new Vector3f();
        private final Quaternionf rotation = new Quaternionf();
        private Matrix4f[] matrices = new Matrix4f[16];

        private Matrix4f matrix(int depth) {
            if (depth >= this.matrices.length) {
                this.matrices = Arrays.copyOf(this.matrices, Math.max(depth + 1, this.matrices.length * 2));
            }
            Matrix4f matrix = this.matrices[depth];
            if (matrix == null) {
                matrix = new Matrix4f();
                this.matrices[depth] = matrix;
            }
            return matrix;
        }
    }

    public static float resolveBodyYaw(Entity entity) {
        return entity instanceof LivingEntity living ? living.yBodyRot : entity.getYRot();
    }
}
