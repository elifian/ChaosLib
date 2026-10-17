package dev.elifian.chaoslib.common.client.animation;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimationController;
import dev.elifian.chaoslib.common.api.animation.AnimationPlaybackController;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.molang.MolangQueryProvider;
import dev.elifian.chaoslib.common.molang.MolangRuntime;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public final class GeoAnimationRuntime {
    private static final double POSE_TIME_QUANTIZATION = 16.0d;
    private static final int MAX_SHARED_CLIP_POSES = 4096;
    private static final ThreadLocal<GeoAnimationMolangContext> RUNTIME_CONTEXT = ThreadLocal.withInitial(GeoAnimationMolangContext::new);
    private static final ThreadLocal<BlendWorkspace> BLEND_WORKSPACE = ThreadLocal.withInitial(BlendWorkspace::new);
    private static final ThreadLocal<SampleWorkspace> SAMPLE_WORKSPACE = ThreadLocal.withInitial(SampleWorkspace::new);
    private static final ThreadLocal<Object2ObjectOpenHashMap<String, EvaluatedBonePose>> EVALUATED_POSES = ThreadLocal.withInitial(Object2ObjectOpenHashMap::new);

    private GeoAnimationRuntime() {
    }

    public static void setRenderQueryProviderFactory(Function<Entity, MolangQueryProvider> factory) {
        GeoAnimationMolangContext.setRenderQueryProviderFactory(factory);
    }

    public static <T extends GeoAnimatable> void applyAnimations(
            GeoAnimationData animationData,
            Iterable<? extends AnimationPlaybackController<T>> controllers,
            AnimationState<T> animationState,
            Function<String, GeoBone> boneResolver
    ) {
        applyAnimations(animationData, controllers, animationState.getAnimationTick(), animationState, boneResolver);
    }

    public static <T extends GeoAnimatable> Map<String, EvaluatedBonePose> evaluateBonePoses(
            GeoAnimationData animationData,
            Iterable<? extends AnimationPlaybackController<T>> controllers,
            double animationTick,
            @Nullable AnimationState<T> animationState,
            Function<String, GeoBone> boneResolver
    ) {
        return evaluateBonePoses(animationData, controllers, animationTick, animationState, boneResolver, null);
    }

    public static <T extends GeoAnimatable> Map<String, EvaluatedBonePose> evaluateBonePoses(
            GeoAnimationData animationData,
            Iterable<? extends AnimationPlaybackController<T>> controllers,
            double animationTick,
            @Nullable AnimationState<T> animationState,
            Function<String, GeoBone> boneResolver,
            @Nullable Set<String> requiredBones
    ) {
        return evaluateBonePosesInto(
                animationData, controllers, animationTick, animationState, boneResolver, requiredBones,
                new LinkedHashMap<>()
        );
    }

    public static <T extends GeoAnimatable> Map<String, EvaluatedBonePose> evaluateBonePosesTransient(
            GeoAnimationData animationData,
            Iterable<? extends AnimationPlaybackController<T>> controllers,
            double animationTick,
            @Nullable AnimationState<T> animationState,
            Function<String, GeoBone> boneResolver,
            @Nullable Set<String> requiredBones
    ) {
        Object2ObjectOpenHashMap<String, EvaluatedBonePose> result = EVALUATED_POSES.get();
        result.clear();
        return evaluateBonePosesInto(
                animationData, controllers, animationTick, animationState, boneResolver, requiredBones, result
        );
    }

    private static <T extends GeoAnimatable> Map<String, EvaluatedBonePose> evaluateBonePosesInto(
            GeoAnimationData animationData,
            Iterable<? extends AnimationPlaybackController<T>> controllers,
            double animationTick,
            @Nullable AnimationState<T> animationState,
            Function<String, GeoBone> boneResolver,
            @Nullable Set<String> requiredBones,
            Map<String, EvaluatedBonePose> result
    ) {
        BlendWorkspace workspace = BLEND_WORKSPACE.get();
        workspace.begin();
        @SuppressWarnings("unchecked")
        ArrayList<ControllerBlend<T>> orderedBlends = (ArrayList<ControllerBlend<T>>) (ArrayList<?>) workspace.orderedBlends;
        for (AnimationPlaybackController<T> controller : controllers) {
            ControllerBlend<T> blend = sampleController(animationData, controller, animationTick, animationState, boneResolver, requiredBones);
            if (blend != null) {
                orderedBlends.add(blend);
            }
        }
        orderedBlends.sort((left, right) -> Integer.compare(left.controller().getPriority(), right.controller().getPriority()));

        for (ControllerBlend<T> blend : orderedBlends) {
            if (blend.controller().getBlendMode() == AnimationPlaybackController.BlendMode.OVERRIDE) {
                clearOverriddenChannels(workspace.mixedSamples, blend.previousPose, blend.previousWeight);
                clearOverriddenChannels(workspace.mixedSamples, blend.currentPose, blend.currentWeight);
            }
            boolean additive = blend.controller().getBlendMode() == AnimationPlaybackController.BlendMode.ADDITIVE;
            accumulatePose(workspace, blend.currentPose, blend.currentWeight, additive);
            accumulatePose(workspace, blend.previousPose, blend.previousWeight, additive);
        }

        result.clear();
        for (String boneName : workspace.activeBones) {
            GeoBone bone = boneResolver.apply(boneName);
            result.put(boneName, workspace.intern(workspace.mixedSamples.get(boneName).resolve(bone)));
        }
        return result;
    }

    private static void accumulatePose(
            BlendWorkspace workspace,
            Map<String, BoneSample> pose,
            float weight,
            boolean additive
    ) {
        for (Map.Entry<String, BoneSample> entry : pose.entrySet()) {
            MixedBoneSample mixed = workspace.acquire(entry.getKey());
            if (additive) {
                mixed.accumulateAdditive(entry.getValue(), weight);
            } else {
                mixed.accumulateBlend(entry.getValue(), weight);
            }
        }
    }

    public record EvaluatedBonePose(
            float positionX,
            float positionY,
            float positionZ,
            float rotationX,
            float rotationY,
            float rotationZ,
            float scaleX,
            float scaleY,
            float scaleZ
    ) {
    }

    public static <T extends GeoAnimatable> void applyAnimations(
            GeoAnimationData animationData,
            Iterable<? extends AnimationPlaybackController<T>> controllers,
            double animationTick,
            @Nullable AnimationState<T> animationState,
            Function<String, GeoBone> boneResolver
    ) {
        BlendWorkspace workspace = BLEND_WORKSPACE.get();
        workspace.begin();
        @SuppressWarnings("unchecked")
        ArrayList<ControllerBlend<T>> orderedBlends = (ArrayList<ControllerBlend<T>>) (ArrayList<?>) workspace.orderedBlends;
        for (AnimationPlaybackController<T> controller : controllers) {
            ControllerBlend<T> blend = sampleController(animationData, controller, animationTick, animationState, boneResolver, null);
            if (blend != null) {
                orderedBlends.add(blend);
            }
        }
        orderedBlends.sort((left, right) -> Integer.compare(left.controller().getPriority(), right.controller().getPriority()));

        for (ControllerBlend<T> blend : orderedBlends) {
            if (blend.controller().getBlendMode() == AnimationPlaybackController.BlendMode.OVERRIDE) {
                clearOverriddenChannels(workspace.mixedSamples, blend.previousPose, blend.previousWeight);
                clearOverriddenChannels(workspace.mixedSamples, blend.currentPose, blend.currentWeight);
            }
            boolean additive = blend.controller().getBlendMode() == AnimationPlaybackController.BlendMode.ADDITIVE;
            accumulatePose(workspace, blend.currentPose, blend.currentWeight, additive);
            accumulatePose(workspace, blend.previousPose, blend.previousWeight, additive);
        }

        for (String boneName : workspace.activeBones) {
            GeoBone bone = boneResolver.apply(boneName);
            if (bone != null) {
                workspace.mixedSamples.get(boneName).apply(bone);
            }
        }
    }

    public static void applyClipPose(
            GeoAnimationData animationData,
            String clipName,
            float animTimeSeconds,
            Function<String, GeoBone> boneResolver
    ) {
        Map<String, BoneSample> pose = sampleClipPose(animationData, clipName, animTimeSeconds, animTimeSeconds * 20.0d, null, boneResolver, null);
        if (pose.isEmpty()) {
            return;
        }

        BlendWorkspace workspace = BLEND_WORKSPACE.get();
        workspace.begin();
        accumulatePose(workspace, pose, 1.0f, false);
        for (String boneName : workspace.activeBones) {
            GeoBone bone = boneResolver.apply(boneName);
            if (bone != null) {
                workspace.mixedSamples.get(boneName).apply(bone);
            }
        }
    }

    public static void applyBlendedClipPose(
            GeoAnimationData animationData,
            String previousClipName,
            float previousTimeSeconds,
            float previousWeight,
            String currentClipName,
            float currentTimeSeconds,
            float currentWeight,
            BakedGeoModel model
    ) {
        BlendWorkspace workspace = BLEND_WORKSPACE.get();
        Map<String, BoneSample> previousPose = previousWeight <= 1.0e-4f
                ? Map.of()
                : workspace.sharedClipPose(model, animationData, previousClipName, previousTimeSeconds);
        Map<String, BoneSample> currentPose = currentWeight <= 1.0e-4f
                ? Map.of()
                : workspace.sharedClipPose(model, animationData, currentClipName, currentTimeSeconds);
        if (previousPose.isEmpty() && currentPose.isEmpty()) {
            return;
        }

        workspace.begin();
        accumulatePose(workspace, previousPose, previousWeight, false);
        accumulatePose(workspace, currentPose, currentWeight, false);
        for (String boneName : workspace.activeBones) {
            GeoBone bone = model.boneIndex().get(boneName);
            if (bone != null) {
                workspace.mixedSamples.get(boneName).apply(bone);
            }
        }
    }

    public static Map<String, EvaluatedBonePose> evaluateClipPose(
            GeoAnimationData animationData,
            String clipName,
            float animTimeSeconds,
            Function<String, GeoBone> boneResolver
    ) {
        return evaluateClipPoseInto(animationData, clipName, animTimeSeconds, boneResolver, null, new LinkedHashMap<>());
    }

    public static Map<String, EvaluatedBonePose> evaluateClipPoseTransient(
            GeoAnimationData animationData,
            String clipName,
            float animTimeSeconds,
            Function<String, GeoBone> boneResolver,
            @Nullable Set<String> requiredBones
    ) {
        return evaluateClipPoseInto(animationData, clipName, animTimeSeconds, boneResolver, requiredBones, EVALUATED_POSES.get());
    }

    private static Map<String, EvaluatedBonePose> evaluateClipPoseInto(
            GeoAnimationData animationData,
            String clipName,
            float animTimeSeconds,
            Function<String, GeoBone> boneResolver,
            @Nullable Set<String> requiredBones,
            Map<String, EvaluatedBonePose> result
    ) {
        result.clear();
        Map<String, BoneSample> pose = sampleClipPose(animationData, clipName, animTimeSeconds, animTimeSeconds * 20.0d, null, boneResolver, requiredBones);
        BlendWorkspace workspace = BLEND_WORKSPACE.get();
        workspace.begin();
        accumulatePose(workspace, pose, 1.0f, false);
        for (String boneName : workspace.activeBones) {
            result.put(boneName, workspace.mixedSamples.get(boneName).resolve(boneResolver.apply(boneName)));
        }
        return result;
    }

    private static void clearOverriddenChannels(Map<String, MixedBoneSample> mixedSamples, Map<String, BoneSample> pose, float weight) {
        if (weight <= 1.0e-4f || pose.isEmpty()) {
            return;
        }

        for (Map.Entry<String, BoneSample> entry : pose.entrySet()) {
            MixedBoneSample mixedBoneSample = mixedSamples.get(entry.getKey());
            if (mixedBoneSample != null) {
                mixedBoneSample.clearChannels(entry.getValue());
            }
        }
    }

    public static Object createAnimationStateKey(Iterable<? extends AnimationPlaybackController<?>> controllers, double animationTick) {
        ArrayList<AnimationPlaybackController<?>> controllerList = new ArrayList<>();
        for (AnimationPlaybackController<?> controller : controllers) {
            controllerList.add(controller);
        }
        long[] numericKey = new long[controllerList.size() * 11];
        RawAnimation[] animationKey = new RawAnimation[controllerList.size() * 2];
        int numericIndex = 0;
        int animationIndex = 0;
        for (AnimationPlaybackController<?> controller : controllerList) {
            numericKey[numericIndex++] = quantizeTick(controller.getAccumulatedAnimationTick());
            animationKey[animationIndex++] = controller.getCurrentAnimation();
            numericKey[numericIndex++] = quantizeTick(animationTick - controller.getAnimationStartedTick());
            animationKey[animationIndex++] = controller.getPreviousAnimation();
            numericKey[numericIndex++] = quantizeTick(animationTick - controller.getPreviousAnimationStartedTick());
            numericKey[numericIndex++] = quantizeTick(animationTick - controller.getTransitionStartedTick());
            numericKey[numericIndex++] = controller.getTransitionLengthTicks();
            numericKey[numericIndex++] = transitionPoseStateKey(controller.getTransitionBonePoses());
            numericKey[numericIndex++] = Math.round(controller.getAnimationSpeed() * 1000.0d);
            numericKey[numericIndex++] = controller.getPriority();
            numericKey[numericIndex++] = controller.getBlendMode().ordinal();
        }
        return new AnimationStateCacheKey(numericKey, animationKey);
    }

    private static long quantizeTick(double tick) {
        return Math.round(tick * POSE_TIME_QUANTIZATION);
    }

    private static int transitionPoseStateKey(Map<String, AnimationPlaybackController.TransitionBonePose> poses) {
        if (poses.isEmpty()) {
            return 0;
        }

        ArrayList<String> boneNames = new ArrayList<>(poses.keySet());
        boneNames.sort(String::compareTo);
        int hash = 1;
        for (String boneName : boneNames) {
            AnimationPlaybackController.TransitionBonePose pose = poses.get(boneName);
            hash = 31 * hash + boneName.hashCode();
            hash = 31 * hash + Float.floatToIntBits(pose.hasPosition() ? pose.posX() : 0.0f);
            hash = 31 * hash + Float.floatToIntBits(pose.hasPosition() ? pose.posY() : 0.0f);
            hash = 31 * hash + Float.floatToIntBits(pose.hasPosition() ? pose.posZ() : 0.0f);
            hash = 31 * hash + Float.floatToIntBits(pose.hasRotation() ? pose.rotX() : 0.0f);
            hash = 31 * hash + Float.floatToIntBits(pose.hasRotation() ? pose.rotY() : 0.0f);
            hash = 31 * hash + Float.floatToIntBits(pose.hasRotation() ? pose.rotZ() : 0.0f);
            hash = 31 * hash + Float.floatToIntBits(pose.hasScale() ? pose.scaleX() : 1.0f);
            hash = 31 * hash + Float.floatToIntBits(pose.hasScale() ? pose.scaleY() : 1.0f);
            hash = 31 * hash + Float.floatToIntBits(pose.hasScale() ? pose.scaleZ() : 1.0f);
            hash = 31 * hash + Boolean.hashCode(pose.hasPosition());
            hash = 31 * hash + Boolean.hashCode(pose.hasRotation());
            hash = 31 * hash + Boolean.hashCode(pose.hasScale());
        }
        return hash;
    }

    private static final class AnimationStateCacheKey {
        private final long[] numericKey;
        private final RawAnimation[] animationKey;
        private final int hashCode;

        private AnimationStateCacheKey(long[] numericKey, RawAnimation[] animationKey) {
            this.numericKey = numericKey;
            this.animationKey = animationKey;
            int result = Arrays.hashCode(numericKey);
            for (RawAnimation animation : animationKey) {
                result = 31 * result + (animation == null ? 0 : animation.hashCode());
            }
            this.hashCode = result;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof AnimationStateCacheKey key) || this.hashCode != key.hashCode) {
                return false;
            }
            return Arrays.equals(this.numericKey, key.numericKey) && animationKeysEqual(this.animationKey, key.animationKey);
        }

        @Override
        public int hashCode() {
            return this.hashCode;
        }
    }

    private static boolean animationKeysEqual(RawAnimation[] first, RawAnimation[] second) {
        if (first.length != second.length) {
            return false;
        }
        for (int i = 0; i < first.length; i++) {
            RawAnimation left = first[i];
            RawAnimation right = second[i];
            if (left != right && (left == null || !left.equals(right))) {
                return false;
            }
        }
        return true;
    }

    public static Map<String, AnimationPlaybackController.TransitionBonePose> createTransitionBonePoses(
            GeoAnimationData animationData,
            AnimationPlaybackController<?> controller
    ) {
        double sampleTick = controller.getAccumulatedAnimationTick();
        ControllerSample sample = sampleRawAnimation(
                animationData,
                controller.getPreviousAnimation(),
                controller.getPreviousAnimationStartedTick(),
                sampleTick
        );
        if (sample == null) {
            return Map.of();
        }

        Map<String, BoneSample> pose = sampleClipPose(
                animationData,
                sample.clipName(),
                sample.localTimeSeconds(),
                sampleTick,
                null,
                ignored -> null,
                null
        );
        if (pose.isEmpty()) {
            return Map.of();
        }

        LinkedHashMap<String, AnimationPlaybackController.TransitionBonePose> result = new LinkedHashMap<>(pose.size());
        for (Map.Entry<String, BoneSample> entry : pose.entrySet()) {
            BoneSample boneSample = entry.getValue();
            Vector3 position = boneSample.position == null ? Vector3.ZERO : boneSample.position;
            Vector3 rotation = boneSample.rotation == null ? Vector3.ZERO : boneSample.rotation;
            Vector3 scale = boneSample.scale == null ? Vector3.ONE : boneSample.scale;
            result.put(entry.getKey(), new AnimationPlaybackController.TransitionBonePose(
                    position.x,
                    position.y,
                    position.z,
                    rotation.x,
                    rotation.y,
                    rotation.z,
                    scale.x,
                    scale.y,
                    scale.z,
                    boneSample.position != null,
                    boneSample.rotation != null,
                    boneSample.scale != null
            ));
        }
        return Map.copyOf(result);
    }

    private static <T extends GeoAnimatable> @Nullable ControllerBlend<T> sampleController(
            GeoAnimationData animationData,
            AnimationPlaybackController<T> controller,
            double animationTick,
            @Nullable AnimationState<T> animationState,
            Function<String, GeoBone> boneResolver,
            @Nullable Set<String> requiredBones
    ) {
        double accumulatedAnimationTick = controller.getAccumulatedAnimationTick();
        Map<String, BoneSample> transitionPose = controller.getTransitionLengthTicks() <= 0
                ? Map.of()
                : transitionPose(controller);
        boolean transitioning = controller.getPreviousAnimation() != null;
        ControllerSample currentSample = sampleRawAnimation(
                animationData, controller.getCurrentAnimation(), controller.getAnimationStartedTick(),
                        accumulatedAnimationTick
        );
        ControllerSample previousSample = transitionPose.isEmpty()
                ? sampleRawAnimation(
                        animationData,
                        controller.getPreviousAnimation(),
                        controller.getPreviousAnimationStartedTick(),
                        accumulatedAnimationTick
                )
                : null;
        float transition = (float) controller.getTransitionProgress(animationTick);

        float currentWeight = transitioning
                ? transition
                : (currentSample == null ? 0.0f : 1.0f);
        float previousWeight = transitioning
                ? 1.0f - transition
                : 0.0f;
        if (currentWeight <= 1.0e-4f && previousWeight <= 1.0e-4f) {
            return null;
        }

        Map<String, BoneSample> currentPose = currentSample == null
                ? Map.of()
                : sampleClipPose(animationData, currentSample.clipName, currentSample.localTimeSeconds, animationTick,
                        animationState, boneResolver, requiredBones);
        Map<String, BoneSample> previousPose = transitionPose.isEmpty()
                ? (previousSample == null
                        ? Map.of()
                        : sampleClipPose(animationData, previousSample.clipName, previousSample.localTimeSeconds,
                                animationTick, animationState, boneResolver, requiredBones))
                : transitionPose;
        if (transitioning) {
            TransitionChannelCoverage stabilized = stabilizeTransitionChannelCoverage(currentPose, currentWeight, previousPose, previousWeight, boneResolver);
            currentPose = stabilized.currentPose();
            previousPose = stabilized.previousPose();
        }
        if (currentPose.isEmpty() && previousPose.isEmpty()) {
            return null;
        }
        return new ControllerBlend<>(controller, currentPose, currentWeight, previousPose, previousWeight);
    }

    private static Map<String, BoneSample> transitionPose(AnimationPlaybackController<?> controller) {
        Map<String, AnimationPlaybackController.TransitionBonePose> poses = controller.getTransitionBonePoses();
        if (poses.isEmpty()) {
            return Map.of();
        }

        LinkedHashMap<String, BoneSample> samples = new LinkedHashMap<>(poses.size());
        for (Map.Entry<String, AnimationPlaybackController.TransitionBonePose> entry : poses.entrySet()) {
            AnimationPlaybackController.TransitionBonePose pose = entry.getValue();
            samples.put(entry.getKey(), new BoneSample(
                    pose.hasPosition() ? new Vector3(pose.posX(), pose.posY(), pose.posZ()) : null,
                    pose.hasRotation() ? new Vector3(pose.rotX(), pose.rotY(), pose.rotZ()) : null,
                    pose.hasScale() ? new Vector3(pose.scaleX(), pose.scaleY(), pose.scaleZ()) : null
            ));
        }
        return samples;
    }

    private static @Nullable ControllerSample sampleRawAnimation(GeoAnimationData animationData,
            @Nullable RawAnimation rawAnimation, double startedTick, double animationTick) {
        if (rawAnimation == null || rawAnimation.isEmpty()) {
            return null;
        }

        double elapsedSeconds = Math.max(0.0d, (animationTick - startedTick) / 20.0d);
        for (RawAnimation.Stage stage : rawAnimation.getStages()) {
            GeoAnimationData.AnimationClip clip = animationData.get(stage.animationName());
            if (clip == null) {
                continue;
            }

            double length = Math.max(clip.lengthSeconds(), 0.0f);
            if (stage.playbackMode() == RawAnimation.PlaybackMode.LOOP || clip.loop()) {
                double localTime = length <= 0.0d ? elapsedSeconds : elapsedSeconds % length;
                return new ControllerSample(stage.animationName(), (float) localTime);
            }
            if (elapsedSeconds <= length) {
                return new ControllerSample(stage.animationName(), (float) elapsedSeconds);
            }

            elapsedSeconds -= length;
            if (stage.playbackMode() == RawAnimation.PlaybackMode.PLAY_AND_HOLD) {
                return new ControllerSample(stage.animationName(), (float) length);
            }
        }

        return null;
    }

    private static Map<String, BoneSample> sampleClipPose(GeoAnimationData animationData, String clipName,
            float animTimeSeconds, double animationTick, @Nullable AnimationState<?> animationState,
            Function<String, GeoBone> boneResolver, @Nullable Set<String> requiredBones) {
        GeoAnimationData.AnimationClip clip = animationData.get(clipName);
        if (clip == null) {
            return Map.of();
        }

        boolean hasNonLocalRelativeTo = false;
        for (GeoAnimationData.BoneAnimation boneAnimation : clip.bones().values()) {
            hasNonLocalRelativeTo |= boneAnimation.hasNonLocalRelativeTo();
        }

        GeoAnimationMolangContext context = RUNTIME_CONTEXT.get().reset(animTimeSeconds, animationTick / 20.0d, animationState, animationData, boneResolver);
        LinkedHashMap<String, BoneSample> samples = new LinkedHashMap<>();
        if (!hasNonLocalRelativeTo) {
            for (Map.Entry<String, GeoAnimationData.BoneAnimation> entry : clip.bones().entrySet()) {
                if (requiredBones != null && !requiredBones.contains(entry.getKey())) {
                    continue;
                }
                GeoBone bone = boneResolver.apply(entry.getKey());
                GeoAnimationData.BoneAnimation boneAnimation = entry.getValue();
                context.withCurrentBone(bone);
                Vector3 position = sampleChannel(boneAnimation.position(), animTimeSeconds, context);
                Vector3 rotation = sampleChannel(boneAnimation.rotation(), animTimeSeconds, context);
                Vector3 scale = sampleChannel(boneAnimation.scale(), animTimeSeconds, context);
                context.withCurrentBone(null);
                samples.put(entry.getKey(), new BoneSample(position, defaultLocalRotation(rotation, bone), scale));
            }
            return samples.isEmpty() ? Map.of() : samples;
        }

        SampleWorkspace workspace = SAMPLE_WORKSPACE.get();
        workspace.begin();
        LinkedHashMap<String, RawBoneSample> rawSamples = workspace.rawSamples;
        for (Map.Entry<String, GeoAnimationData.BoneAnimation> entry : clip.bones().entrySet()) {
            GeoAnimationData.BoneAnimation boneAnimation = entry.getValue();
            context.withCurrentBone(boneResolver.apply(entry.getKey()));
            Vector3 position = sampleChannel(boneAnimation.position(), animTimeSeconds, context);
            Vector3 rotation = sampleChannel(boneAnimation.rotation(), animTimeSeconds, context);
            Vector3 scale = sampleChannel(boneAnimation.scale(), animTimeSeconds, context);
            context.withCurrentBone(null);
            rawSamples.put(entry.getKey(), new RawBoneSample(position, rotation, scale, boneAnimation.relativeTo()));
        }

        for (Map.Entry<String, RawBoneSample> entry : rawSamples.entrySet()) {
            ResolvedBoneState state = resolveBoneState(entry.getKey(), entry.getValue(), workspace, boneResolver);
            if (!state.sample().isIdentity()) {
                samples.put(entry.getKey(), state.sample());
            }
        }
        return samples.isEmpty() ? Map.of() : samples;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static @Nullable Vector3f sampleChannelValue(
            GeoAnimationData animationData,
            @Nullable GeoAnimationData.Channel channel,
            String boneName,
            float animTimeSeconds,
            double animationTick,
            @Nullable AnimationState<?> animationState,
            @Nullable AnimationPlaybackController<?> controller,
            Function<String, GeoBone> boneResolver
    ) {
        if (channel == null || channel.isEmpty()) {
            return null;
        }

        AnimationState<?> runtimeState = animationState;
        if (animationState != null && controller instanceof AnimationController<?> animationController) {
            runtimeState = ((AnimationState) animationState).forController((AnimationController) animationController);
        }

        GeoAnimationMolangContext context = RUNTIME_CONTEXT.get().reset(animTimeSeconds, animationTick / 20.0d, runtimeState, animationData, boneResolver);
        context.withCurrentBone(boneResolver.apply(boneName));
        Vector3 sampled = sampleChannel(channel, animTimeSeconds, context);
        context.withCurrentBone(null);
        return sampled == null ? null : new Vector3f(sampled.x, sampled.y, sampled.z);
    }

    private static @Nullable Vector3 sampleChannel(@Nullable GeoAnimationData.Channel channel, float animTimeSeconds, GeoAnimationMolangContext context) {
        if (channel == null || channel.isEmpty()) {
            return null;
        }
        if (channel.isConstant()) {
            return evaluateVector(channel.constantValue(), context);
        }

        List<GeoAnimationData.Keyframe> keyframes = channel.keyframes();
        int keyframeCount = keyframes.size();
        if (keyframeCount == 1) {
            return evaluateVector(keyframes.get(0).post(), context);
        }

        GeoAnimationData.Keyframe first = keyframes.get(0);
        if (animTimeSeconds <= first.timeSeconds()) {
            return evaluateVector(first.pre(), context);
        }

        int searchStart = channel.lastKeyframe();
        if (searchStart >= keyframeCount || animTimeSeconds <= keyframes.get(searchStart - 1).timeSeconds()) {
            searchStart = 1;
        }
        GeoAnimationData.Keyframe previous = keyframes.get(searchStart - 1);
        for (int i = searchStart; i < keyframeCount; i++) {
            GeoAnimationData.Keyframe next = keyframes.get(i);
            if (animTimeSeconds <= next.timeSeconds()) {
                channel.rememberKeyframe(i);
                float span = next.timeSeconds() - previous.timeSeconds();
                float alpha = span <= 1.0e-6f ? 1.0f : (animTimeSeconds - previous.timeSeconds()) / span;
                Vector3 start = evaluateVector(previous.post(), context);
                Vector3 end = evaluateVector(next.pre(), context);
                if (next.easing() != null) {
                    float easedAlpha = GeoAnimationEasing.apply(
                            next.easing().type(),
                            alpha,
                            evaluateEasingArg(next.easing(), context)
                    );
                    return start.lerp(end, easedAlpha);
                }
                return switch (next.lerpMode()) {
                    case STEP -> start;
                    case SMOOTH -> start.lerp(end, smooth(alpha));
                    case BEZIER -> {
                        Vector3 control1 = evaluateVector(previous.rightBezier(), context);
                        Vector3 control2 = evaluateVector(next.leftBezier(), context);
                        yield cubicBezier(start, control1, control2, end, alpha);
                    }
                    case LINEAR -> start.lerp(end, alpha);
                };
            }
            previous = next;
        }

        return evaluateVector(previous.post(), context);
    }

    private static float smooth(float alpha) {
        return alpha * alpha * (3.0f - 2.0f * alpha);
    }

    private static Vector3 cubicBezier(Vector3 p0, Vector3 p1, Vector3 p2, Vector3 p3, float t) {
        float u = 1.0f - t;
        float tt = t * t;
        float uu = u * u;
        float uuu = uu * u;
        float ttt = tt * t;
        return new Vector3(
                uuu * p0.x + 3.0f * uu * t * p1.x + 3.0f * u * tt * p2.x + ttt * p3.x,
                uuu * p0.y + 3.0f * uu * t * p1.y + 3.0f * u * tt * p2.y + ttt * p3.y,
                uuu * p0.z + 3.0f * uu * t * p1.z + 3.0f * u * tt * p2.z + ttt * p3.z
        );
    }

    private static Vector3 evaluateVector(GeoAnimationData.VectorExpression expression, GeoAnimationMolangContext context) {
        Vector3 constant = expression.constantVector();
        if (constant != null) {
            return constant;
        }

        return new Vector3(
                (float) expression.x().evaluateNumber(context),
                (float) expression.y().evaluateNumber(context),
                (float) expression.z().evaluateNumber(context)
        );
    }

    private static @Nullable Double evaluateEasingArg(GeoAnimationData.Easing easing, GeoAnimationMolangContext context) {
        if (easing.args().isEmpty()) {
            return null;
        }

        return easing.args().get(0).evaluateNumber(context);
    }

    private static ResolvedBoneState resolveBoneState(
            String boneName,
            RawBoneSample rawSample,
            SampleWorkspace workspace,
            Function<String, GeoBone> boneResolver
    ) {
        ResolvedBoneState cached = workspace.resolvedByName.get(boneName);
        if (cached != null) {
            return cached;
        }

        GeoBone bone = boneResolver.apply(boneName);
        ResolvedBoneState parentState = resolveParentState(bone, workspace, boneResolver);
        Quaternionf parentModelRotation = parentState.modelRotation();

        Vector3 position = rawSample.position();
        if (rawSample.relativeTo().position() == GeoAnimationData.Space.ENTITY && position != null) {
            Vector3f rotated = workspace.inverseParent.set(parentModelRotation).invert().transform(workspace.vector.set(position.x, position.y, position.z));
            position = new Vector3(rotated.x, rotated.y, rotated.z);
        }

        Vector3 scale = rawSample.scale();
        Vector3 rotation = rawSample.relativeTo().rotation() == GeoAnimationData.Space.ENTITY
                ? entityRelativeRotation(rawSample.rotation(), bone, parentModelRotation, workspace)
                : defaultLocalRotation(rawSample.rotation(), bone);
        Quaternionf localRotation = workspace.localRotation.rotationZYX(rotation.z, rotation.y, rotation.x);
        Quaternionf modelRotation = workspace.rotation().set(parentModelRotation).mul(localRotation);
        ResolvedBoneState resolved = new ResolvedBoneState(new BoneSample(position, rotation, scale), modelRotation);
        workspace.resolvedByName.put(boneName, resolved);
        return resolved;
    }

    private static ResolvedBoneState resolveParentState(
            @Nullable GeoBone bone,
            SampleWorkspace workspace,
            Function<String, GeoBone> boneResolver
    ) {
        if (bone == null || bone.getParent() == null) {
            return ResolvedBoneState.IDENTITY;
        }

        GeoBone parent = bone.getParent();
        ResolvedBoneState cached = workspace.resolvedBones.get(parent);
        if (cached != null) {
            return cached;
        }

        RawBoneSample parentRaw = workspace.rawSamples.get(parent.getName());
        ResolvedBoneState resolved = parentRaw != null
                ? resolveBoneState(parent.getName(), parentRaw, workspace, boneResolver)
                : resolveStaticBoneState(parent, workspace);
        workspace.resolvedBones.put(parent, resolved);
        return resolved;
    }

    private static ResolvedBoneState resolveStaticBoneState(GeoBone bone, SampleWorkspace workspace) {
        ResolvedBoneState cached = workspace.resolvedBones.get(bone);
        if (cached != null) {
            return cached;
        }

        ResolvedBoneState parentState = bone.getParent() == null
                ? ResolvedBoneState.IDENTITY
                : resolveStaticBoneState(bone.getParent(), workspace);
        Quaternionf localRotation = workspace.localRotation.rotationZYX(bone.getInitialRotZ(), bone.getInitialRotY(), bone.getInitialRotX());
        ResolvedBoneState resolved = new ResolvedBoneState(
                new BoneSample(null, new Vector3(bone.getInitialRotX(), bone.getInitialRotY(), bone.getInitialRotZ()),
                        null),
                workspace.rotation().set(parentState.modelRotation()).mul(localRotation)
        );
        workspace.resolvedBones.put(bone, resolved);
        return resolved;
    }

    private static Vector3 entityRelativeRotation(@Nullable Vector3 rawRotationDegrees, @Nullable GeoBone bone, Quaternionf parentModelRotation, SampleWorkspace workspace) {
        Quaternionf baseLocalRotation = bone == null
                ? workspace.baseRotation.identity()
                : workspace.baseRotation.rotationZYX(bone.getInitialRotZ(), bone.getInitialRotY(),
                        bone.getInitialRotX());
        if (rawRotationDegrees == null) {
            return rotationAngles(baseLocalRotation, workspace);
        }

        Quaternionf entityDelta = workspace.deltaRotation.rotationZYX(
                (float) Math.toRadians(rawRotationDegrees.z),
                (float) Math.toRadians(-rawRotationDegrees.y),
                (float) Math.toRadians(-rawRotationDegrees.x)
        );
        Quaternionf localRotation = workspace.localRotation.set(parentModelRotation)
                .invert()
                .mul(entityDelta)
                .mul(parentModelRotation)
                .mul(baseLocalRotation);
        return rotationAngles(localRotation, workspace);
    }

    private static Vector3 defaultLocalRotation(@Nullable Vector3 rawRotationDegrees, @Nullable GeoBone bone) {
        float baseX = bone == null ? 0.0f : bone.getInitialRotX();
        float baseY = bone == null ? 0.0f : bone.getInitialRotY();
        float baseZ = bone == null ? 0.0f : bone.getInitialRotZ();
        if (rawRotationDegrees == null) {
            return new Vector3(baseX, baseY, baseZ);
        }

        return new Vector3(
                baseX + (float) Math.toRadians(-rawRotationDegrees.x),
                baseY + (float) Math.toRadians(-rawRotationDegrees.y),
                baseZ + (float) Math.toRadians(rawRotationDegrees.z)
        );
    }

    private static Vector3 rotationAngles(Quaternionf rotation, SampleWorkspace workspace) {
        Vector3f angles = workspace.rotationMatrix.rotation(rotation.normalize(workspace.normalized)).getEulerAnglesZYX(workspace.vector);
        return new Vector3(angles.x, angles.y, angles.z);
    }

    private record ControllerSample(String clipName, float localTimeSeconds) {
    }

    private record TransitionChannelCoverage(Map<String, BoneSample> currentPose, Map<String, BoneSample> previousPose) {
    }

    private record ControllerBlend<T extends GeoAnimatable>(
            AnimationPlaybackController<T> controller,
            Map<String, BoneSample> currentPose,
            float currentWeight,
            Map<String, BoneSample> previousPose,
            float previousWeight
    ) {
    }

    record Vector3(float x, float y, float z) {
        private static final Vector3 ZERO = new Vector3(0.0f, 0.0f, 0.0f);
        private static final Vector3 ONE = new Vector3(1.0f, 1.0f, 1.0f);

        private Vector3 lerp(Vector3 target, float alpha) {
            return new Vector3(
                    this.x + (target.x - this.x) * alpha,
                    this.y + (target.y - this.y) * alpha,
                    this.z + (target.z - this.z) * alpha
            );
        }
    }

    private record BoneSample(@Nullable Vector3 position, @Nullable Vector3 rotation, @Nullable Vector3 scale) {
        private boolean isIdentity() {
            return this.position == null && this.rotation == null && this.scale == null;
        }
    }

    private record RawBoneSample(@Nullable Vector3 position, @Nullable Vector3 rotation, @Nullable Vector3 scale, GeoAnimationData.RelativeTo relativeTo) {
    }

    private record ResolvedBoneState(BoneSample sample, Quaternionf modelRotation) {
        private static final ResolvedBoneState IDENTITY = new ResolvedBoneState(
                new BoneSample(null, null, null),
                new Quaternionf().identity()
        );
    }

    private static TransitionChannelCoverage stabilizeTransitionChannelCoverage(
            Map<String, BoneSample> currentPose,
            float currentWeight,
            Map<String, BoneSample> previousPose,
            float previousWeight,
            Function<String, GeoBone> boneResolver
    ) {
        if (currentWeight <= 1.0e-4f && previousWeight <= 1.0e-4f) {
            return new TransitionChannelCoverage(currentPose, previousPose);
        }

        LinkedHashMap<String, BoneSample> adjustedCurrent = null;
        LinkedHashMap<String, BoneSample> adjustedPrevious = null;
        LinkedHashMap<String, BoneSample> union = new LinkedHashMap<>(previousPose.size() + currentPose.size());
        union.putAll(previousPose);
        currentPose.forEach(union::putIfAbsent);

        for (Map.Entry<String, BoneSample> entry : union.entrySet()) {
            String boneName = entry.getKey();
            BoneSample currentSample = currentPose.get(boneName);
            BoneSample previousSample = previousPose.get(boneName);

            boolean addCurrentPosition = currentWeight > 1.0e-4f
                    && hasPosition(previousSample)
                    && !hasPosition(currentSample);
            boolean addCurrentRotation = currentWeight > 1.0e-4f
                    && hasRotation(previousSample)
                    && !hasRotation(currentSample);
            boolean addCurrentScale = currentWeight > 1.0e-4f
                    && hasScale(previousSample)
                    && !hasScale(currentSample);
            if (addCurrentPosition || addCurrentRotation || addCurrentScale) {
                adjustedCurrent = ensureMutableCopy(adjustedCurrent, currentPose);
                adjustedCurrent.put(
                        boneName,
                        addFallbackChannels(
                                currentSample,
                                defaultBoneSample(boneResolver.apply(boneName)),
                                addCurrentPosition,
                                addCurrentRotation,
                                addCurrentScale
                        )
                );
            }

            boolean addPreviousPosition = previousWeight > 1.0e-4f
                    && hasPosition(currentSample)
                    && !hasPosition(previousSample);
            boolean addPreviousRotation = previousWeight > 1.0e-4f
                    && hasRotation(currentSample)
                    && !hasRotation(previousSample);
            boolean addPreviousScale = previousWeight > 1.0e-4f
                    && hasScale(currentSample)
                    && !hasScale(previousSample);
            if (addPreviousPosition || addPreviousRotation || addPreviousScale) {
                adjustedPrevious = ensureMutableCopy(adjustedPrevious, previousPose);
                adjustedPrevious.put(
                        boneName,
                        addFallbackChannels(
                                previousSample,
                                defaultBoneSample(boneResolver.apply(boneName)),
                                addPreviousPosition,
                                addPreviousRotation,
                                addPreviousScale
                        )
                );
            }
        }

        return new TransitionChannelCoverage(
                adjustedCurrent == null ? currentPose : adjustedCurrent,
                adjustedPrevious == null ? previousPose : adjustedPrevious
        );
    }

    private static LinkedHashMap<String, BoneSample> ensureMutableCopy(@Nullable LinkedHashMap<String, BoneSample> current, Map<String, BoneSample> source) {
        return current == null ? new LinkedHashMap<>(source) : current;
    }

    private static BoneSample addFallbackChannels(
            @Nullable BoneSample sample,
            BoneSample defaults,
            boolean addPosition,
            boolean addRotation,
            boolean addScale
    ) {
        Vector3 position = sample == null ? null : sample.position();
        Vector3 rotation = sample == null ? null : sample.rotation();
        Vector3 scale = sample == null ? null : sample.scale();
        return new BoneSample(
                addPosition ? defaults.position() : position,
                addRotation ? defaults.rotation() : rotation,
                addScale ? defaults.scale() : scale
        );
    }

    private static BoneSample defaultBoneSample(@Nullable GeoBone bone) {
        return new BoneSample(
                Vector3.ZERO,
                new Vector3(
                        bone == null ? 0.0f : bone.getInitialRotX(),
                        bone == null ? 0.0f : bone.getInitialRotY(),
                        bone == null ? 0.0f : bone.getInitialRotZ()
                ),
                Vector3.ONE
        );
    }

    private static boolean hasPosition(@Nullable BoneSample sample) {
        return sample != null && sample.position() != null;
    }

    private static boolean hasRotation(@Nullable BoneSample sample) {
        return sample != null && sample.rotation() != null;
    }

    private static boolean hasScale(@Nullable BoneSample sample) {
        return sample != null && sample.scale() != null;
    }

    private static final class BlendWorkspace {
        private final ArrayList<ControllerBlend<?>> orderedBlends = new ArrayList<>();
        private final Object2ObjectOpenHashMap<String, MixedBoneSample> mixedSamples = new Object2ObjectOpenHashMap<>();
        private final ArrayList<String> activeBones = new ArrayList<>();
        private final Long2ObjectOpenHashMap<EvaluatedBonePose> resolvedPoses = new Long2ObjectOpenHashMap<>();
        private final HashMap<ClipPoseKey, Map<String, BoneSample>> sharedClipPoses = new HashMap<>();
        private final ClipPoseKey clipPoseLookup = new ClipPoseKey();

        private void begin() {
            this.orderedBlends.clear();
            for (String boneName : this.activeBones) {
                this.mixedSamples.get(boneName).reset();
            }
            this.activeBones.clear();
        }

        private MixedBoneSample acquire(String boneName) {
            MixedBoneSample mixed = this.mixedSamples.get(boneName);
            if (mixed == null) {
                mixed = new MixedBoneSample();
                this.mixedSamples.put(boneName, mixed);
            }
            if (!mixed.active) {
                mixed.active = true;
                this.activeBones.add(boneName);
            }
            return mixed;
        }

        private Map<String, BoneSample> sharedClipPose(BakedGeoModel model, GeoAnimationData animationData, String clipName, float timeSeconds) {
            long quantizedTick = Math.round(timeSeconds * 20.0d * POSE_TIME_QUANTIZATION);
            Map<String, BoneSample> cached = this.sharedClipPoses.get(this.clipPoseLookup.set(model, animationData, clipName, quantizedTick));
            if (cached != null) {
                return cached;
            }

            double animationTick = quantizedTick / POSE_TIME_QUANTIZATION;
            Map<String, BoneSample> pose = sampleClipPose(animationData, clipName, (float) (animationTick / 20.0d), animationTick, null, model.boneIndex()::get, null);
            if (this.sharedClipPoses.size() >= MAX_SHARED_CLIP_POSES) {
                this.sharedClipPoses.clear();
            }
            this.sharedClipPoses.put(new ClipPoseKey().set(model, animationData, clipName, quantizedTick), pose);
            return pose;
        }

        private EvaluatedBonePose intern(EvaluatedBonePose pose) {
            long hash = 1L;
            hash = hash * 31L + Float.floatToRawIntBits(pose.positionX());
            hash = hash * 31L + Float.floatToRawIntBits(pose.positionY());
            hash = hash * 31L + Float.floatToRawIntBits(pose.positionZ());
            hash = hash * 31L + Float.floatToRawIntBits(pose.rotationX());
            hash = hash * 31L + Float.floatToRawIntBits(pose.rotationY());
            hash = hash * 31L + Float.floatToRawIntBits(pose.rotationZ());
            hash = hash * 31L + Float.floatToRawIntBits(pose.scaleX());
            hash = hash * 31L + Float.floatToRawIntBits(pose.scaleY());
            hash = hash * 31L + Float.floatToRawIntBits(pose.scaleZ());
            EvaluatedBonePose cached = this.resolvedPoses.get(hash);
            if (pose.equals(cached)) {
                return cached;
            }
            if (this.resolvedPoses.size() >= 65_536) {
                this.resolvedPoses.clear();
            }
            this.resolvedPoses.put(hash, pose);
            return pose;
        }
    }

    private static final class ClipPoseKey {
        private BakedGeoModel model;
        private GeoAnimationData animationData;
        private String clipName;
        private long quantizedTick;
        private int hashCode;

        private ClipPoseKey set(BakedGeoModel model, GeoAnimationData animationData, String clipName, long quantizedTick) {
            this.model = model;
            this.animationData = animationData;
            this.clipName = clipName;
            this.quantizedTick = quantizedTick;
            int hash = System.identityHashCode(model);
            hash = 31 * hash + System.identityHashCode(animationData);
            hash = 31 * hash + clipName.hashCode();
            this.hashCode = 31 * hash + Long.hashCode(quantizedTick);
            return this;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof ClipPoseKey key && this.model == key.model
                    && this.animationData == key.animationData && this.quantizedTick == key.quantizedTick
                    && this.clipName.equals(key.clipName);
        }

        @Override
        public int hashCode() {
            return this.hashCode;
        }
    }

    private static final class SampleWorkspace {
        private final LinkedHashMap<String, RawBoneSample> rawSamples = new LinkedHashMap<>();
        private final HashMap<String, ResolvedBoneState> resolvedByName = new HashMap<>();
        private final IdentityHashMap<GeoBone, ResolvedBoneState> resolvedBones = new IdentityHashMap<>();
        private final ArrayList<Quaternionf> rotations = new ArrayList<>();
        private final Quaternionf inverseParent = new Quaternionf();
        private final Quaternionf baseRotation = new Quaternionf();
        private final Quaternionf deltaRotation = new Quaternionf();
        private final Quaternionf localRotation = new Quaternionf();
        private final Quaternionf normalized = new Quaternionf();
        private final Matrix4f rotationMatrix = new Matrix4f();
        private final Vector3f vector = new Vector3f();
        private int usedRotations;

        private void begin() {
            this.rawSamples.clear();
            this.resolvedByName.clear();
            this.resolvedBones.clear();
            this.usedRotations = 0;
        }

        private Quaternionf rotation() {
            if (this.usedRotations == this.rotations.size()) {
                this.rotations.add(new Quaternionf());
            }
            return this.rotations.get(this.usedRotations++);
        }
    }

    private static final class MixedBoneSample {
        private boolean active;

        private void reset() {
            this.positionX = 0.0f;
            this.positionY = 0.0f;
            this.positionZ = 0.0f;
            this.positionWeight = 0.0f;
            this.rotationX = 0.0f;
            this.rotationY = 0.0f;
            this.rotationZ = 0.0f;
            this.rotationWeight = 0.0f;
            this.scaleX = 0.0f;
            this.scaleY = 0.0f;
            this.scaleZ = 0.0f;
            this.scaleWeight = 0.0f;
            this.additivePositionX = 0.0f;
            this.additivePositionY = 0.0f;
            this.additivePositionZ = 0.0f;
            this.additiveRotationX = 0.0f;
            this.additiveRotationY = 0.0f;
            this.additiveRotationZ = 0.0f;
            this.additiveRotationWeight = 0.0f;
            this.additiveScaleX = 0.0f;
            this.additiveScaleY = 0.0f;
            this.additiveScaleZ = 0.0f;
            this.active = false;
        }
        private float positionX;
        private float positionY;
        private float positionZ;
        private float positionWeight;
        private float rotationX;
        private float rotationY;
        private float rotationZ;
        private float rotationWeight;
        private float scaleX;
        private float scaleY;
        private float scaleZ;
        private float scaleWeight;
        private float additivePositionX;
        private float additivePositionY;
        private float additivePositionZ;
        private float additiveRotationX;
        private float additiveRotationY;
        private float additiveRotationZ;
        private float additiveRotationWeight;
        private float additiveScaleX;
        private float additiveScaleY;
        private float additiveScaleZ;

        private void accumulateBlend(BoneSample sample, float weight) {
            if (weight <= 1.0e-4f) {
                return;
            }
            if (sample.position != null) {
                this.positionX += sample.position.x * weight;
                this.positionY += sample.position.y * weight;
                this.positionZ += sample.position.z * weight;
                this.positionWeight += weight;
            }
            if (sample.rotation != null) {
                this.rotationX += sample.rotation.x * weight;
                this.rotationY += sample.rotation.y * weight;
                this.rotationZ += sample.rotation.z * weight;
                this.rotationWeight += weight;
            }
            if (sample.scale != null) {
                this.scaleX += (sample.scale.x - 1.0f) * weight;
                this.scaleY += (sample.scale.y - 1.0f) * weight;
                this.scaleZ += (sample.scale.z - 1.0f) * weight;
                this.scaleWeight += weight;
            }
        }

        private void accumulateAdditive(BoneSample sample, float weight) {
            if (weight <= 1.0e-4f) {
                return;
            }
            if (sample.position != null) {
                this.additivePositionX += sample.position.x * weight;
                this.additivePositionY += sample.position.y * weight;
                this.additivePositionZ += sample.position.z * weight;
            }
            if (sample.rotation != null) {
                this.additiveRotationX += sample.rotation.x * weight;
                this.additiveRotationY += sample.rotation.y * weight;
                this.additiveRotationZ += sample.rotation.z * weight;
                this.additiveRotationWeight += weight;
            }
            if (sample.scale != null) {
                this.additiveScaleX += (sample.scale.x - 1.0f) * weight;
                this.additiveScaleY += (sample.scale.y - 1.0f) * weight;
                this.additiveScaleZ += (sample.scale.z - 1.0f) * weight;
            }
        }

        private void clearChannels(BoneSample sample) {
            if (sample.position != null) {
                this.positionX = 0.0f;
                this.positionY = 0.0f;
                this.positionZ = 0.0f;
                this.positionWeight = 0.0f;
                this.additivePositionX = 0.0f;
                this.additivePositionY = 0.0f;
                this.additivePositionZ = 0.0f;
            }
            if (sample.rotation != null) {
                this.rotationX = 0.0f;
                this.rotationY = 0.0f;
                this.rotationZ = 0.0f;
                this.rotationWeight = 0.0f;
                this.additiveRotationX = 0.0f;
                this.additiveRotationY = 0.0f;
                this.additiveRotationZ = 0.0f;
                this.additiveRotationWeight = 0.0f;
            }
            if (sample.scale != null) {
                this.scaleX = 0.0f;
                this.scaleY = 0.0f;
                this.scaleZ = 0.0f;
                this.scaleWeight = 0.0f;
                this.additiveScaleX = 0.0f;
                this.additiveScaleY = 0.0f;
                this.additiveScaleZ = 0.0f;
            }
        }

        private void apply(GeoBone bone) {
            EvaluatedBonePose resolved = this.resolve(bone);
            bone.setPosX(resolved.positionX());
            bone.setPosY(resolved.positionY());
            bone.setPosZ(resolved.positionZ());
            bone.setRotX(resolved.rotationX());
            bone.setRotY(resolved.rotationY());
            bone.setRotZ(resolved.rotationZ());
            bone.setScaleX(resolved.scaleX());
            bone.setScaleY(resolved.scaleY());
            bone.setScaleZ(resolved.scaleZ());
        }

        private EvaluatedBonePose resolve(@Nullable GeoBone bone) {
            float initialRotationX = bone == null ? 0.0f : bone.getInitialRotX();
            float initialRotationY = bone == null ? 0.0f : bone.getInitialRotY();
            float initialRotationZ = bone == null ? 0.0f : bone.getInitialRotZ();
            float resolvedPositionX = 0.0f;
            float resolvedPositionY = 0.0f;
            float resolvedPositionZ = 0.0f;
            float resolvedRotationX = initialRotationX;
            float resolvedRotationY = initialRotationY;
            float resolvedRotationZ = initialRotationZ;
            float resolvedScaleX = 1.0f;
            float resolvedScaleY = 1.0f;
            float resolvedScaleZ = 1.0f;
            if (this.positionWeight > 1.0e-4f || this.additivePositionX != 0.0f || this.additivePositionY != 0.0f || this.additivePositionZ != 0.0f) {
                resolvedPositionX = (this.positionWeight > 1.0e-4f ? this.positionX / this.positionWeight : 0.0f) + this.additivePositionX;
                resolvedPositionY = (this.positionWeight > 1.0e-4f ? this.positionY / this.positionWeight : 0.0f) + this.additivePositionY;
                resolvedPositionZ = (this.positionWeight > 1.0e-4f ? this.positionZ / this.positionWeight : 0.0f) + this.additivePositionZ;
            }
            if (this.rotationWeight > 1.0e-4f || this.additiveRotationWeight > 1.0e-4f) {
                float baseX = this.rotationWeight > 1.0e-4f ? this.rotationX / this.rotationWeight : initialRotationX;
                float baseY = this.rotationWeight > 1.0e-4f ? this.rotationY / this.rotationWeight : initialRotationY;
                float baseZ = this.rotationWeight > 1.0e-4f ? this.rotationZ / this.rotationWeight : initialRotationZ;
                resolvedRotationX = baseX + this.additiveRotationX - initialRotationX * this.additiveRotationWeight;
                resolvedRotationY = baseY + this.additiveRotationY - initialRotationY * this.additiveRotationWeight;
                resolvedRotationZ = baseZ + this.additiveRotationZ - initialRotationZ * this.additiveRotationWeight;
            }
            if (this.scaleWeight > 1.0e-4f || this.additiveScaleX != 0.0f || this.additiveScaleY != 0.0f || this.additiveScaleZ != 0.0f) {
                resolvedScaleX = 1.0f + (this.scaleWeight > 1.0e-4f ? this.scaleX / this.scaleWeight : 0.0f) + this.additiveScaleX;
                resolvedScaleY = 1.0f + (this.scaleWeight > 1.0e-4f ? this.scaleY / this.scaleWeight : 0.0f) + this.additiveScaleY;
                resolvedScaleZ = 1.0f + (this.scaleWeight > 1.0e-4f ? this.scaleZ / this.scaleWeight : 0.0f) + this.additiveScaleZ;
            }
            return new EvaluatedBonePose(
                    resolvedPositionX, resolvedPositionY, resolvedPositionZ,
                    resolvedRotationX, resolvedRotationY, resolvedRotationZ,
                    resolvedScaleX, resolvedScaleY, resolvedScaleZ
            );
        }
    }
}
