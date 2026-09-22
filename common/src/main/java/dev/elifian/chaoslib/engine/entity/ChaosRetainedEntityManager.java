package dev.elifian.chaoslib.engine.entity;

import dev.elifian.chaoslib.animatable.cache.AnimationRuntimeSide;
import dev.elifian.chaoslib.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.api.animation.AnimatableManager;
import dev.elifian.chaoslib.api.animation.AnimationPlaybackController;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.client.multipart.GeoMultipartClientPoseStore;
import dev.elifian.chaoslib.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.engine.ChaosEngine;
import dev.elifian.chaoslib.engine.ChaosEnginePhase;
import dev.elifian.chaoslib.cache.ChaosLibCacheRegistry;
import dev.elifian.chaoslib.engine.render.ChaosMaterial;
import dev.elifian.chaoslib.engine.render.ChaosRetainedDefinition;
import dev.elifian.chaoslib.engine.render.ChaosRetainedRenderer;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.multipart.runtime.GeoMultipartServerAnimationRuntime;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jetbrains.annotations.Nullable;

/**
 * Client-side population index for retained entities.
 *
 * <p>Entities register from their client tick and thereafter update only their compact transform/light record.
 * Model drawing and multipart pose publication never depend on Minecraft invoking an individual model renderer.
 */
@ClientOnly
public final class ChaosRetainedEntityManager {
    private record DrawSlotBinding(int drawSlot, float clipLengthSeconds) {
    }

    /**
     * Mutable, not a record: {@link #clipAnchorSeconds} is re-derived and updated in place every tick for a
     * multipart entity (see {@link #reanchorMultipartPhase}), so re-anchoring never allocates a new instance,
     * a new pass list or a new {@link Registration} - important because a world can carry many multipart
     * mobs, and this runs once per mob per client tick.
     */
    private static final class InstanceRegistration {
        private final int drawSlot;
        private final int instanceSlot;
        private float clipAnchorSeconds;
        private final float phaseFraction;
        private final float clipLengthSeconds;
        private final ChaosRetainedEntityAppearance appearance;

        private InstanceRegistration(
                int drawSlot,
                int instanceSlot,
                float clipAnchorSeconds,
                float phaseFraction,
                float clipLengthSeconds,
                ChaosRetainedEntityAppearance appearance
        ) {
            this.drawSlot = drawSlot;
            this.instanceSlot = instanceSlot;
            this.clipAnchorSeconds = clipAnchorSeconds;
            this.phaseFraction = phaseFraction;
            this.clipLengthSeconds = clipLengthSeconds;
            this.appearance = appearance;
        }

        private int drawSlot() {
            return this.drawSlot;
        }

        private int instanceSlot() {
            return this.instanceSlot;
        }

        private float clipAnchorSeconds() {
            return this.clipAnchorSeconds;
        }

        private float phaseFraction() {
            return this.phaseFraction;
        }

        private float clipLengthSeconds() {
            return this.clipLengthSeconds;
        }

        private ChaosRetainedEntityAppearance appearance() {
            return this.appearance;
        }
    }

    private record Registration(
            Object state,
            List<InstanceRegistration> passes
    ) {
        private Registration {
            passes = List.copyOf(passes);
        }

        private InstanceRegistration primary() {
            return this.passes.get(0);
        }
    }

    /**
     * {@code Entity.onClientRemoval()} fires for both the server-side and client-side copies of an entity
     * under an integrated server - two distinct Java objects on two distinct threads (see {@link
     * dev.elifian.chaoslib.mixin.render.client.EntityRemovalLifecycleMixin}). {@link #remove} is therefore
     * reachable from the integrated-server thread concurrently with {@link #tick} on the render thread, so
     * this map needs synchronized single-operation access even though every touch site is a plain
     * get/put/remove/clear (no external iteration, no compound check-then-act across two different entities).
     */
    private static final Map<Entity, Registration> INSTANCES = Collections.synchronizedMap(new IdentityHashMap<>());
    private static final Map<ChaosRetainedEntityAppearance, DrawSlotBinding> DRAW_SLOTS_BY_APPEARANCE = new HashMap<>();

    private ChaosRetainedEntityManager() {
    }

    /**
     * Called from the entity's own tick. Registers the instance on first admission; on later ticks pushes
     * the new position/yaw/light, re-registering under a new draw slot only when the entity's declared
     * appearance actually changed (e.g. a state-driven clip swap).
     */
    public static void tick(Entity entity) {
        ChaosRetainedRenderer<Entity, Object> renderer =
                ChaosRetainedEntityRenderers.resolve(entity.getType());
        if (!(entity instanceof ChaosRetainedEntity) && renderer == null) {
            return;
        }
        if (renderer == null) {
            remove(entity);
            return;
        }

        ChaosEngineEntityScene scene = ChaosEngine.getEntityScene();
        if (scene == null) {
            return;
        }

        ChaosRetainedDefinition<Entity, Object> definition = renderer.definition();
        Object state = definition.state().apply(entity);

        int blockX = (int) Math.floor(entity.getX());
        int blockY = (int) Math.floor(entity.getY());
        int blockZ = (int) Math.floor(entity.getZ());
        float offsetX = (float) (entity.getX() - blockX);
        float offsetY = (float) (entity.getY() - blockY);
        float offsetZ = (float) (entity.getZ() - blockZ);
        // Matches GeoMultipartServerAnimationRuntime.resolveBodyYaw so the mesh and any hitbox parts share
        // one yaw source; a LivingEntity's raw getYRot() leads its damped yBodyRot during turns and the two
        // would otherwise visibly diverge. The PI-minus-angle flip matches rootTransform's/rotateEntity's
        // `180 - bodyYaw` convention (models face north by default); entity_draw.vsh's rigid yaw rotation
        // is a generic rotateY-equivalent, so it must receive that same already-flipped angle, not the raw
        // body yaw, or the mesh spins opposite and 180 degrees off from the tracked multipart hitboxes.
        float yaw = (float) Math.PI
                - GeoMultipartServerAnimationRuntime.resolveBodyYaw(entity) * ((float) Math.PI / 180.0f);
        // Root pitch has no analogous "flip" the way yaw does: rootTransform/buildWorldPoses apply it as a
        // plain rotateX(toRadians(pitchDegrees)) with no adjustment, so the raw degrees-to-radians
        // conversion is enough. Only GeoMultipartEntity exposes a root pitch; plain retained entities have
        // none and stay level, matching buildWorldPoses' 0-degree default for non-multipart callers.
        float pitch = entity instanceof GeoMultipartEntity multipart
                ? multipart.getMultipartRootPitchDegrees() * ((float) Math.PI / 180.0f)
                : 0.0f;
        int packedLight =
                LevelRenderer.getLightColor(entity.level(), BlockPos.containing(entity.getX(), entity.getY(), entity.getZ()));

        Registration registration = INSTANCES.get(entity);
        if (registration != null && Objects.equals(registration.state(), state)) {
            boolean multipart = entity instanceof GeoMultipartEntity;
            for (InstanceRegistration pass : registration.passes()) {
                scene.tick(pass.instanceSlot(), blockX, blockY, blockZ, offsetX, offsetY, offsetZ, yaw, pitch);
                scene.updateInstanceLight(pass.instanceSlot(), packedLight);
                if (multipart) {
                    reanchorMultipartPhase(scene, entity, pass);
                }
            }
            publishMultipartPoses(entity, registration.primary());
            return;
        }

        if (registration != null) {
            release(scene, registration);
        }
        List<ChaosRetainedEntityAppearance> appearances =
                ChaosRetainedEntityAppearanceRegistry.resolveAll(definition, state);
        if (appearances.isEmpty()) {
            INSTANCES.remove(entity);
            return;
        }


        float clipAnchorSeconds = resolveClipAnchorSeconds(entity, ChaosEngineConfig.currentAnimationSeconds());
        ArrayList<InstanceRegistration> admittedPasses = new ArrayList<>(appearances.size());
        for (ChaosRetainedEntityAppearance appearance : appearances) {
            DrawSlotBinding binding = resolveDrawSlot(scene, appearance);
            float clipLengthSeconds = binding.clipLengthSeconds();
            float phaseFraction = appearance.phaseByPosition()
                    ? ChaosEnginePhase.forPosition(blockX, blockY, blockZ) : 0.0f;
            float gpuSpeed =
                    clipLengthSeconds > 1.0e-4f ? appearance.animationSpeed() / clipLengthSeconds : 0.0f;
            float gpuPhase = -clipAnchorSeconds * gpuSpeed + phaseFraction;
            int instanceSlot = scene.addInstance(
                    binding.drawSlot(), blockX, blockY, blockZ, offsetX, offsetY, offsetZ, yaw, pitch,
                    gpuPhase, gpuSpeed, appearance.tint(), packedLight);
            admittedPasses.add(new InstanceRegistration(
                    binding.drawSlot(), instanceSlot, clipAnchorSeconds, phaseFraction,
                    clipLengthSeconds, appearance));
        }
        Registration admitted = new Registration(state, admittedPasses);
        INSTANCES.put(entity, admitted);
        publishMultipartPoses(entity, admitted.primary());
    }

    private static void release(ChaosEngineEntityScene scene, Registration registration) {
        for (InstanceRegistration pass : registration.passes()) {
            scene.removeInstance(pass.drawSlot(), pass.instanceSlot());
        }
    }

    /**
     * A multipart entity's collision hitbox is driven by {@link AnimationRuntimeSide#CLIENT_PREDICTED_HITBOX},
     * a tick-clocked {@link AnimationController} that independently decides "elapsed time in this clip" from
     * game ticks, while the GPU mesh's own clock ({@link ChaosEngineConfig#currentAnimationSeconds()}) free-runs
     * on wall-clock seconds. Real tick rate is never exactly 20/s (GC pauses, tick catch-up, server load), so
     * anchoring the GPU clock to the hitbox controller only once - at admission - lets the two drift apart
     * without bound the longer the clip keeps looping. {@link #tick} therefore calls {@link
     * #reanchorMultipartPhase} every tick to re-derive this anchor from the hitbox controller's latest
     * decided elapsed time, bounding the drift to under one tick instead of letting it grow forever. Falls
     * back to the render-frame anchor when there is no such controller yet (first tick after admission, or a
     * non-multipart retained entity, which has nothing to synchronize with).
     */
    private static float resolveClipAnchorSeconds(Entity entity, float renderFrameAnchorSeconds) {
        if (!(entity instanceof GeoMultipartEntity) || !(entity instanceof GeoAnimatable animatable)) {
            return renderFrameAnchorSeconds;
        }

        AnimatableManager<?> manager =
                animatable.getAnimatableInstanceCache().getManager(AnimationRuntimeSide.CLIENT_PREDICTED_HITBOX);
        List<? extends AnimationPlaybackController<?>> controllers = manager.getPlaybackControllers();
        if (controllers.isEmpty()) {
            return renderFrameAnchorSeconds;
        }

        AnimationPlaybackController<?> primary = controllers.get(0);
        double elapsedTicks = primary.getAccumulatedAnimationTick() - primary.getAnimationStartedTick();
        if (elapsedTicks < 0.0d) {
            return renderFrameAnchorSeconds;
        }
        return renderFrameAnchorSeconds - (float) (elapsedTicks / 20.0d);
    }

    /**
     * Re-derives {@code pass}'s GPU clip anchor from the hitbox controller's current elapsed time and pushes
     * it to the GPU record, replacing the frozen admission-time anchor. See {@link #resolveClipAnchorSeconds}.
     */
    private static void reanchorMultipartPhase(
            ChaosEngineEntityScene scene, Entity entity, InstanceRegistration pass) {
        float clipAnchorSeconds = resolveClipAnchorSeconds(entity, ChaosEngineConfig.currentAnimationSeconds());
        float clipLengthSeconds = pass.clipLengthSeconds();
        float gpuSpeed = clipLengthSeconds > 1.0e-4f
                ? pass.appearance().animationSpeed() / clipLengthSeconds : 0.0f;
        float gpuPhase = -clipAnchorSeconds * gpuSpeed + pass.phaseFraction();
        scene.updateInstancePhase(pass.instanceSlot(), gpuPhase, gpuSpeed);
        pass.clipAnchorSeconds = clipAnchorSeconds;
    }

    private static void publishMultipartPoses(Entity entity, InstanceRegistration registration) {
        if (!(entity instanceof GeoMultipartEntity multipart)) {
            return;
        }

        // GeoMultipartClientAnimationRuntime has already evaluated and published this exact tick's
        // controller-driven pose from LivingEntity.tick's tail. Re-evaluating the retained appearance clip
        // here duplicates the dominant client-tick cost for every multipart entity. Keep the direct path
        // below only as fallback for retained multipart entities without local prediction.
        if (GeoMultipartClientPoseStore.hasCurrentPredictedPose(entity)) {
            return;
        }

        ChaosRetainedEntityAppearance appearance = registration.appearance();
        if (appearance.animation() == null || appearance.clip() == null || multipart.getTrackedBones().isEmpty()) {
            return;
        }

        float clipLengthSeconds = registration.clipLengthSeconds();
        float animationTime;
        if (clipLengthSeconds > 1.0e-4f) {
            float elapsed = (ChaosEngineConfig.currentAnimationSeconds() - registration.clipAnchorSeconds())
                    * appearance.animationSpeed()
                    + registration.phaseFraction() * clipLengthSeconds;
            animationTime = (float) (((elapsed % clipLengthSeconds) + clipLengthSeconds) % clipLengthSeconds);
        } else {
            animationTime = 0.0f;
        }

        BakedGeoModel model = ChaosLibCacheRegistry.getInstance().modelCache().get(appearance.model());
        GeoAnimationData animations = GeoAnimationLoader.load(appearance.animation());
        Map<String, GeoAnimationRuntime.EvaluatedBonePose> evaluated = GeoAnimationRuntime.evaluateClipPose(
                animations, appearance.clip(), animationTime, model::getBone);
        GeoMultipartClientPoseStore.updateVisual(entity, GeoMultipartServerAnimationRuntime.buildWorldPoses(
                model,
                evaluated,
                multipart.getTrackedBones(),
                entity.getX(),
                entity.getY(),
                entity.getZ(),
                GeoMultipartServerAnimationRuntime.resolveBodyYaw(entity),
                multipart.getMultipartRootPitchDegrees()));
    }

    /** Called from the entity's client-side removal. Releases its table slot, if it had one. */
    public static void remove(Entity entity) {
        Registration registration = INSTANCES.remove(entity);
        if (registration == null) {
            return;
        }

        ChaosEngineEntityScene scene = ChaosEngine.getEntityScene();
        if (scene != null) {
            release(scene, registration);
        }
    }

    @Nullable
    static ChaosRetainedEntityAppearance currentAppearance(Entity entity) {
        Registration registration = INSTANCES.get(entity);
        return registration == null ? null : registration.primary().appearance();
    }

    /** Drops every tracked entity without releasing GPU storage; called when the scene itself is torn down. */
    public static void clear() {
        INSTANCES.clear();
        DRAW_SLOTS_BY_APPEARANCE.clear();
    }

    private static DrawSlotBinding resolveDrawSlot(ChaosEngineEntityScene scene, ChaosRetainedEntityAppearance appearance) {
        DrawSlotBinding existing = DRAW_SLOTS_BY_APPEARANCE.get(appearance);
        if (existing != null) {
            return existing;
        }

        GeoAnimationData animationData =
                appearance.animation() == null ? null : GeoAnimationLoader.load(appearance.animation());
        int drawSlot = scene.registerDraw(
                ChaosLibCacheRegistry.getInstance().modelCache().get(appearance.model()),
                animationData,
                appearance.clip(),
                appearance.texture(),
                new ChaosMaterial(appearance.texture(), appearance.materialMode()).renderType(),
                appearance.boundingRadius());

        GeoAnimationData.AnimationClip clip =
                animationData == null || appearance.clip() == null ? null : animationData.get(appearance.clip());
        float clipLengthSeconds = clip == null ? 0.0f : Math.max(clip.lengthSeconds(), 0.0f);

        DrawSlotBinding binding = new DrawSlotBinding(drawSlot, clipLengthSeconds);
        DRAW_SLOTS_BY_APPEARANCE.put(appearance, binding);
        return binding;
    }
    /**
     * Retained entities are closed cuboid meshes. Back-face culling prevents the two opposite faces at a
     * coplanar voxel joint from competing in the depth buffer; the immediate item path uses the same state.
     */
    public static RenderType retainedRenderType(ResourceLocation texture) {
        return RenderType.entityCutout(texture);
    }

}
