package dev.elifian.chaoslib.common.multipart.runtime;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.animatable.cache.AnimationRuntimeSide;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimatableManager;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationLoader;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.client.multipart.GeoMultipartClientPoseStore;
import dev.elifian.chaoslib.common.locomotion.GeoFootPlanting;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

@ClientOnly
public final class GeoMultipartClientAnimationRuntime {
    private static final Set<Entity> FAILED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final GeoMultipartModelCache CACHE = new GeoMultipartModelCache();
    private static final ThreadLocal<Object2ObjectOpenHashMap<String, GeoTrackedBonePose>> WORLD_POSES = ThreadLocal.withInitial(Object2ObjectOpenHashMap::new);

    private GeoMultipartClientAnimationRuntime() {
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void predict(Entity entity, GeoMultipartEntity multipart) {
        Map<String, GeoTrackedBonePose> poses = evaluate(entity, multipart);
        if (poses != null && !poses.isEmpty()) {
            GeoMultipartClientPoseStore.updatePredicted(entity, poses);
        }
    }

    public static void publishVisualClipPose(
            Entity entity,
            GeoMultipartEntity multipart,
            ResourceLocation modelResource,
            BakedGeoModel model,
            GeoAnimationData animations,
            String clipName,
            float animationTime
    ) {
        Set<String> trackedBones = multipart.getTrackedBones();
        Map<String, GeoAnimationRuntime.EvaluatedBonePose> evaluated = GeoAnimationRuntime.evaluateClipPoseTransient(
                animations, clipName, animationTime, model.boneIndex()::get,
                CACHE.posedBones(modelResource, model, GeoFootPlanting.withRigBones(entity, trackedBones)));
        Object2ObjectOpenHashMap<String, GeoTrackedBonePose> worldPoses = WORLD_POSES.get();
        buildPlantedWorldPoses(entity, multipart, model, evaluated, trackedBones, worldPoses);
        GeoMultipartClientPoseStore.updateVisual(entity, worldPoses);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Map<String, GeoTrackedBonePose> evaluate(Entity entity, GeoMultipartEntity multipart) {
        ResourceLocation modelResource = multipart.getMultipartModelResource();
        ResourceLocation animationResource = multipart.getMultipartAnimationResource();
        if (!(entity instanceof GeoAnimatable animatable) || modelResource == null || animationResource == null) {
            return null;
        }

        ResourceManager resourceManager = Minecraft.getInstance().getResourceManager();
        BakedGeoModel model;
        GeoAnimationData animations;
        try {
            model = CACHE.loadModel(modelResource, resourceManager);
            animations = GeoAnimationLoader.load(animationResource, resourceManager);
        } catch (RuntimeException exception) {
            reportOnce(entity, "Failed to load client-side multipart prediction assets " + modelResource + " / " + animationResource);
            return null;
        }

        AnimationState animationState = GeoMultipartServerAnimationRuntime.createAnimationState(animatable, entity);
        AnimatableManager manager = animatable.getAnimatableInstanceCache().getManager(AnimationRuntimeSide.CLIENT_PREDICTED_HITBOX);
        manager.process(animationState);
        Set<String> trackedBones = multipart.getTrackedBones();
        Map<String, GeoAnimationRuntime.EvaluatedBonePose> evaluated = GeoAnimationRuntime.evaluateBonePosesTransient(
                animations,
                manager.getPlaybackControllers(),
                animationState.getAnimationTick(),
                animationState,
                model.boneIndex()::get,
                CACHE.posedBones(modelResource, model, GeoFootPlanting.withRigBones(entity, trackedBones))
        );

        Object2ObjectOpenHashMap<String, GeoTrackedBonePose> worldPoses = WORLD_POSES.get();
        buildPlantedWorldPoses(entity, multipart, model, evaluated, trackedBones, worldPoses);
        return worldPoses;
    }

    private static void buildPlantedWorldPoses(
            Entity entity,
            GeoMultipartEntity multipart,
            BakedGeoModel model,
            Map<String, GeoAnimationRuntime.EvaluatedBonePose> evaluated,
            Set<String> trackedBones,
            Map<String, GeoTrackedBonePose> worldPoses
    ) {
        float bodyYaw = GeoMultipartServerAnimationRuntime.resolveBodyYaw(entity);
        float pitch = multipart.getMultipartRootPitchDegrees();
        GeoFootPlanting.applyEvaluated(entity, model, evaluated,
                GeoMultipartServerAnimationRuntime.rootTransform(entity.getX(), entity.getY(), entity.getZ(),
                        bodyYaw, pitch),
                GeoFootPlanting.Channel.CLIENT_TICK);
        GeoMultipartServerAnimationRuntime.buildWorldPosesInto(
                model, evaluated, trackedBones, entity.getX(), entity.getY(), entity.getZ(), bodyYaw, pitch,
                worldPoses);
    }

    private static void reportOnce(Entity entity, String message) {
        if (FAILED.add(entity)) {
            ChaosLib.LOGGER.error("{} ({}); using authoritative multipart poses", message, entity.getType());
        }
    }
}
