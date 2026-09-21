package dev.elifian.chaoslib.multipart.runtime;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.animatable.cache.AnimationRuntimeSide;
import dev.elifian.chaoslib.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.api.animation.AnimatableManager;
import dev.elifian.chaoslib.api.animation.AnimationState;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.client.animation.GeoAnimationLoader;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import dev.elifian.chaoslib.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.client.multipart.GeoMultipartClientPoseStore;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Predicts, once per client tick, the same pose {@link GeoMultipartServerAnimationRuntime} would compute on
 * the server - locally, from the same model/animation assets and the same {@code AnimationController} logic
 * - so multipart hitboxes track the drawn model with zero added network latency instead of waiting on the
 * buffered {@code GeoMultipartPoseSnapshotS2CPacket} stream.
 * <p>
 * This runs against {@link AnimationRuntimeSide#CLIENT_PREDICTED_HITBOX}, a controller-state slot dedicated
 * to this tick-driven evaluation; it never touches {@link AnimationRuntimeSide#CLIENT_VISUAL}. For a
 * retained/volume entity (the bundled examples, {@code ChaosRetainedEntity}), {@code CLIENT_VISUAL} is never
 * processed at all - the drawn mesh's clip comes from {@code ChaosRetainedEntityManager}'s own GPU clip clock,
 * not from an {@code AnimatableManager} - so there is nothing for this side to mirror. It re-evaluates the
 * controller predicates itself, from the same {@code currentPose()} decision the drawn mesh reads, once per
 * tick.
 * <p>
 * The authoritative network stream keeps flowing unmodified underneath as a fallback: {@link
 * GeoMultipartClientPoseStore} prefers this predicted pose whenever it has data for the entity, and falls
 * back to the buffered authoritative snapshot only when prediction is unavailable (missing assets, owner is
 * not a {@code GeoAnimatable}, or the pose source is not {@code SERVER_ANIMATION}).
 */
@ClientOnly
public final class GeoMultipartClientAnimationRuntime {
    private static final Set<Entity> FAILED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final GeoMultipartModelCache CACHE = new GeoMultipartModelCache();
    private static final ThreadLocal<Object2ObjectOpenHashMap<String, GeoTrackedBonePose>> WORLD_POSES =
            ThreadLocal.withInitial(Object2ObjectOpenHashMap::new);

    private GeoMultipartClientAnimationRuntime() {
    }

    /**
     * Evaluates and stores this tick's predicted pose for the owner, or leaves the predicted store untouched
     * when it cannot be evaluated locally (missing assets, not a client-side {@link GeoAnimatable}) so callers
     * fall back to the networked authoritative snapshot.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void predict(Entity entity, GeoMultipartEntity multipart) {
        Map<String, GeoTrackedBonePose> poses = evaluate(entity, multipart);
        if (poses != null && !poses.isEmpty()) {
            GeoMultipartClientPoseStore.updatePredicted(entity, poses);
        }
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
        AnimatableManager manager = animatable.getAnimatableInstanceCache()
                .getManager(AnimationRuntimeSide.CLIENT_PREDICTED_HITBOX);
        manager.process(animationState);
        Set<String> trackedBones = multipart.getTrackedBones();
        Map<String, GeoAnimationRuntime.EvaluatedBonePose> evaluated = GeoAnimationRuntime.evaluateBonePosesTransient(
                animations,
                manager.getPlaybackControllers(),
                animationState.getAnimationTick(),
                animationState,
                model::getBone,
                CACHE.posedBones(modelResource, model, trackedBones)
        );

        Object2ObjectOpenHashMap<String, GeoTrackedBonePose> worldPoses = WORLD_POSES.get();
        GeoMultipartServerAnimationRuntime.buildWorldPosesInto(
                model, evaluated, trackedBones,
                entity.getX(), entity.getY(), entity.getZ(),
                GeoMultipartServerAnimationRuntime.resolveBodyYaw(entity),
                multipart.getMultipartRootPitchDegrees(),
                worldPoses
        );
        return worldPoses;
    }

    private static void reportOnce(Entity entity, String message) {
        if (FAILED.add(entity)) {
            ChaosLib.LOGGER.error("{} ({}); using authoritative multipart poses", message, entity.getType());
        }
    }
}
