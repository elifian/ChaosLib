package dev.elifian.chaoslib.engine.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.elifian.chaoslib.animatable.cache.AnimationRuntimeSide;
import dev.elifian.chaoslib.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.api.animation.AnimatableManager;
import dev.elifian.chaoslib.api.animation.AnimationPlaybackController;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.compat.iris.IrisCompatInternal;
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
import dev.elifian.chaoslib.engine.render.ChaosRetainedEntityRenderer;
import dev.elifian.chaoslib.engine.render.ChaosRetainedRenderer;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.multipart.runtime.GeoMultipartServerAnimationRuntime;
import dev.elifian.chaoslib.util.GeoImmediateRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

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
        private @Nullable Blend blend;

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

    /** Cross-fade of one instance from the clip it left, sampled on the CPU into a transient pose slot. */
    private record Blend(
            BakedGeoModel model,
            GeoAnimationData animations,
            String fromClip,
            float fromAnchorSeconds,
            float fromPhaseFraction,
            float fromClipLengthSeconds,
            float fromAnimationSpeed,
            float startSeconds,
            float durationSeconds,
            int poseBase
    ) {
    }

    private record Registration(
            Object state,
            boolean translucent,
            @Nullable ChaosShaderEffect effect,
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
    /** Passes currently cross-fading; touched only on the client thread (entity tick and frame). */
    private static final List<InstanceRegistration> BLENDING = new ArrayList<>();
    private static final Map<DrawSlotKey, DrawSlotBinding> DRAW_SLOTS = new HashMap<>();

    private ChaosRetainedEntityManager() {
    }

    /**
     * Called from the entity's own tick. Registers the instance on first admission; on later ticks pushes
     * the new position/yaw/light, re-registering under a new draw slot only when the entity's declared
     * appearance actually changed (e.g. a state-driven clip swap).
     */
    /**
     * Re-admits {@code entity} from its render call when it has no registration: a renderer reload (e.g.
     * toggling a shader pack) drops every instance, and while the game is paused no tick would bring it back.
     */
    public static void ensureRegistered(Entity entity) {
        if (!INSTANCES.containsKey(entity)) {
            tick(entity);
        }
    }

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

        ChaosShaderEffect.Applied applied = shaderEffect(entity, renderer);
        ChaosShaderEffect effect = applied == null ? null : applied.effect();
        int opacity = opacityPercent(entity, renderer);
        boolean translucent = opacity < 100 || effect != null && effect.translucent();
        Registration registration = INSTANCES.get(entity);
        if (registration != null && Objects.equals(registration.state(), state)
                && registration.translucent() == translucent && registration.effect() == effect) {
            boolean multipart = entity instanceof GeoMultipartEntity;
            for (InstanceRegistration pass : registration.passes()) {
                scene.tick(pass.instanceSlot(), blockX, blockY, blockZ, offsetX, offsetY, offsetZ, yaw, pitch);
                scene.updateInstanceLight(pass.instanceSlot(), packedLight);
                if (multipart) {
                    reanchorMultipartPhase(scene, entity, pass);
                }
            }
            writeEffects(scene, entity, renderer, registration, applied);
            publishMultipartPoses(entity, registration.primary());
            return;
        }

        List<InstanceRegistration> previousPasses = registration == null ? List.of() : registration.passes();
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
        for (ChaosRetainedEntityAppearance resolved : appearances) {
            ChaosRetainedEntityAppearance appearance = translucent ? asTranslucent(resolved) : resolved;
            DrawSlotBinding binding = resolveDrawSlot(scene, appearance, effect);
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
        for (int i = 0; i < admittedPasses.size() && i < previousPasses.size(); i++) {
            beginBlend(scene, previousPasses.get(i), admittedPasses.get(i));
        }
        Registration admitted = new Registration(state, translucent, effect, admittedPasses);
        INSTANCES.put(entity, admitted);
        writeEffects(scene, entity, renderer, admitted, applied);
        publishMultipartPoses(entity, admitted.primary());
    }

    /**
     * Mirrors vanilla's hurt overlay ({@code hurtTime} or {@code deathTime} above zero) and death tip-over
     * onto every pass, with colour and angle taken from the renderer. Only living entities get either.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void writeEffects(
            ChaosEngineEntityScene scene, Entity entity, ChaosRetainedRenderer<Entity, Object> renderer,
            Registration registration, ChaosShaderEffect.@Nullable Applied applied) {
        int damageTint = 0;
        float deathRoll = 0.0f;
        float deathStartSeconds = 0.0f;
        if (entity instanceof LivingEntity living && renderer instanceof ChaosRetainedEntityRenderer entityRenderer) {
            if (living.hurtTime > 0 || living.deathTime > 0) {
                damageTint = entityRenderer.damageTint(living);
            }
            if (living.deathTime > 0) {
                deathRoll = entityRenderer.deathRotation(living) * ((float) Math.PI / 180.0f);
                // Vanilla eases from (deathTime - 1 + partialTick), so the fall starts at the first dying tick.
                deathStartSeconds = ChaosEngineConfig.currentAnimationSeconds() - (living.deathTime - 1) / 20.0f;
            }
        }
        float transparency = 1.0f - opacityPercent(entity, renderer) / 100.0f;
        for (InstanceRegistration pass : registration.passes()) {
            scene.updateInstanceEffects(
                    pass.instanceSlot(), damageTint, deathRoll, deathStartSeconds, transparency);
            if (applied != null) {
                scene.updateInstanceEffectParams(
                        pass.instanceSlot(), applied.x(), applied.y(), applied.z(), applied.w());
            }
        }
    }

    /** The renderer's {@link ChaosRetainedEntityRenderer#shaderEffect}; {@code null} for other renderers. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static ChaosShaderEffect.@Nullable Applied shaderEffect(
            Entity entity, ChaosRetainedRenderer<Entity, Object> renderer) {
        return renderer instanceof ChaosRetainedEntityRenderer entityRenderer
                ? entityRenderer.shaderEffect(entity)
                : null;
    }

    /** The renderer's {@link ChaosRetainedEntityRenderer#opacity}, clamped to 0-100; 100 for other renderers. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int opacityPercent(Entity entity, ChaosRetainedRenderer<Entity, Object> renderer) {
        return renderer instanceof ChaosRetainedEntityRenderer entityRenderer
                ? Math.max(0, Math.min(100, entityRenderer.opacity(entity)))
                : 100;
    }

    /** Same appearance drawn with blending, so a per-instance alpha below 1 shows through. */
    private static ChaosRetainedEntityAppearance asTranslucent(ChaosRetainedEntityAppearance appearance) {
        if (appearance.materialMode() == ChaosMaterial.Mode.TRANSLUCENT) {
            return appearance;
        }
        return new ChaosRetainedEntityAppearance(
                appearance.model(), appearance.texture(), ChaosMaterial.Mode.TRANSLUCENT, appearance.animation(),
                appearance.clip(), appearance.animationSpeed(), appearance.boundingRadius(), appearance.tint(),
                appearance.phaseByPosition(), appearance.transitionTicks());
    }

    private static void release(ChaosEngineEntityScene scene, Registration registration) {
        for (InstanceRegistration pass : registration.passes()) {
            if (pass.blend != null) {
                scene.releaseTransientPoseSlot(pass.blend.poseBase(), pass.blend.model());
                pass.blend = null;
                BLENDING.remove(pass);
            }
            scene.removeInstance(pass.drawSlot(), pass.instanceSlot());
        }
    }

    private static void beginBlend(ChaosEngineEntityScene scene, InstanceRegistration from, InstanceRegistration to) {
        ChaosRetainedEntityAppearance source = from.appearance();
        ChaosRetainedEntityAppearance target = to.appearance();
        if (target.transitionTicks() <= 0
                || source.clip() == null
                || target.clip() == null
                || target.animation() == null
                || source.clip().equals(target.clip())
                || !source.model().equals(target.model())
                || !target.animation().equals(source.animation())) {
            return;
        }

        BakedGeoModel model = ChaosLibCacheRegistry.getInstance().modelCache().get(target.model());
        to.blend = new Blend(
                model,
                GeoAnimationLoader.load(target.animation()),
                source.clip(),
                from.clipAnchorSeconds(),
                from.phaseFraction(),
                from.clipLengthSeconds(),
                source.animationSpeed(),
                ChaosEngineConfig.currentAnimationSeconds(),
                target.transitionTicks() / 20.0f,
                scene.acquireTransientPoseSlot(model));
        scene.updateInstancePose(to.instanceSlot(), to.blend.poseBase(), 1, scene.transientPoseBoneCount(model));
        BLENDING.add(to);
        writeBlendPose(scene, to, to.blend.startSeconds());
    }

    /** Re-samples every cross-fading instance's pose for this frame; finished blends return to baked buckets. */
    public static void updateBlends(ChaosEngineEntityScene scene) {
        if (BLENDING.isEmpty()) {
            return;
        }

        float now = ChaosEngineConfig.currentAnimationSeconds();
        for (int i = BLENDING.size() - 1; i >= 0; i--) {
            InstanceRegistration pass = BLENDING.get(i);
            Blend blend = pass.blend;
            if (now - blend.startSeconds() >= blend.durationSeconds()) {
                scene.restoreInstancePose(pass.instanceSlot(), pass.drawSlot());
                scene.releaseTransientPoseSlot(blend.poseBase(), blend.model());
                pass.blend = null;
                BLENDING.remove(i);
            } else {
                writeBlendPose(scene, pass, now);
            }
        }
    }

    private static void writeBlendPose(ChaosEngineEntityScene scene, InstanceRegistration pass, float now) {
        Blend blend = pass.blend;
        float t = Math.max(0.0f, Math.min(1.0f, (now - blend.startSeconds()) / blend.durationSeconds()));
        float weight = t * t * (3.0f - 2.0f * t);
        GeoAnimationRuntime.applyBlendedClipPose(
                blend.animations(),
                blend.fromClip(),
                clipTime(now, blend.fromAnchorSeconds(), blend.fromAnimationSpeed(),
                        blend.fromPhaseFraction(), blend.fromClipLengthSeconds()),
                1.0f - weight,
                pass.appearance().clip(),
                clipTime(now, pass.clipAnchorSeconds(), pass.appearance().animationSpeed(),
                        pass.phaseFraction(), pass.clipLengthSeconds()),
                weight,
                blend.model()::getBone);
        scene.writeTransientPose(blend.poseBase(), blend.model());
    }

    private static float clipTime(float now, float anchorSeconds, float speed, float phaseFraction, float length) {
        if (length <= 1.0e-4f) {
            return 0.0f;
        }
        float elapsed = (now - anchorSeconds) * speed + phaseFraction * length;
        return ((elapsed % length) + length) % length;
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

    /**
     * Draws a retained entity through ordinary {@code MultiBufferSource} geometry, posed on the CPU. Used
     * while a shader pack is active: the pack must see entities in its own gbuffer and shadow passes, which
     * the engine's core-program draw bypasses. Pose, blend, hurt overlay and death roll mirror the GPU path;
     * a custom {@link ChaosRetainedEntityRenderer#damageTint} colour falls back to vanilla's red overlay,
     * since shader packs only read the vanilla overlay texture.
     *
     * @return whether the entity had a registration to draw
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static boolean renderImmediate(
            Entity entity, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        Registration registration = INSTANCES.get(entity);
        if (registration == null) {
            return false;
        }
        ChaosRetainedRenderer<Entity, Object> renderer = ChaosRetainedEntityRenderers.resolve(entity.getType());

        ChaosEngineEntityScene scene = ChaosEngine.getEntityScene();
        if (scene == null) {
            return false;
        }
        // Same sources as the GPU record: yaw from resolveBodyYaw, pitch from the tick-to-tick pair the
        // table keeps, both interpolated by partialTick so movement stays smooth between ticks.
        float bodyYaw = entity instanceof LivingEntity living
                ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot)
                : entity.getViewYRot(partialTick);
        float pitch = scene.interpolatedPitch(registration.primary().instanceSlot(), partialTick);
        int overlay = OverlayTexture.NO_OVERLAY;
        float deathRoll = 0.0f;
        if (entity instanceof LivingEntity living && renderer instanceof ChaosRetainedEntityRenderer entityRenderer) {
            boolean hurt = living.hurtTime > 0 || living.deathTime > 0;
            if (hurt && entityRenderer.damageTint(living) != 0) {
                overlay = OverlayTexture.pack(OverlayTexture.u(0.0f), true);
            }
            if (living.deathTime > 0) {
                float progress = (float) Math.sqrt((living.deathTime + partialTick - 1.0f) / 20.0f * 1.6f);
                deathRoll = Math.min(progress, 1.0f) * entityRenderer.deathRotation(living);
            }
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - bodyYaw));
        if (pitch != 0.0f) {
            poseStack.mulPose(Axis.XP.rotation(pitch));
        }
        if (deathRoll != 0.0f) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(deathRoll));
        }
        int opacity = opacityPercent(entity, renderer);
        ChaosShaderEffect.Applied applied = shaderEffect(entity, renderer);
        float now = ChaosEngineConfig.currentAnimationSeconds();
        int fallbackTint = applied == null ? ChaosShaderEffect.NO_TINT : applied.effect().fallbackTint(applied, now);
        for (InstanceRegistration pass : registration.passes()) {
            ChaosRetainedEntityAppearance appearance = pass.appearance();
            if (opacity == 0) {
                break;
            }
            BakedGeoModel model = ChaosLibCacheRegistry.getInstance().modelCache().get(appearance.model());
            model.resetPose();
            float time = clipTime(now, pass.clipAnchorSeconds(), appearance.animationSpeed(),
                    pass.phaseFraction(), pass.clipLengthSeconds());
            Blend blend = pass.blend;
            if (blend != null) {
                float t = Math.max(0.0f, Math.min(1.0f, (now - blend.startSeconds()) / blend.durationSeconds()));
                float weight = t * t * (3.0f - 2.0f * t);
                GeoAnimationRuntime.applyBlendedClipPose(
                        blend.animations(),
                        blend.fromClip(),
                        clipTime(now, blend.fromAnchorSeconds(), blend.fromAnimationSpeed(),
                                blend.fromPhaseFraction(), blend.fromClipLengthSeconds()),
                        1.0f - weight,
                        appearance.clip(),
                        time,
                        weight,
                        model::getBone);
            } else if (appearance.animation() != null && appearance.clip() != null) {
                GeoAnimationRuntime.applyClipPose(
                        GeoAnimationLoader.load(appearance.animation()), appearance.clip(), time, model::getBone);
            }
            RenderType renderType;
            if (opacity < 100) {
                renderType = RenderType.entityTranslucent(appearance.texture());
            } else {
                renderType = RenderType.entityCutoutNoCull(appearance.texture());
            }
            ShaderInstance effectShader = applied == null
                    ? null
                    : IrisCompatInternal.getEffectShader(renderType, applied.effect(), false);
            // The pack program runs the effect's own GLSL, so the approximation tint is not stacked on it.
            int tint = effectShader == null ? multiplyTint(appearance.tint(), fallbackTint) : appearance.tint();
            if (opacity < 100) {
                tint = (tint & 0xFFFFFF00) | ((tint & 0xFF) * opacity / 100);
            }
            if (effectShader != null) {
                PoseStack.Pose last = poseStack.last();
                ChaosShaderPackEffectDraw.draw(effectShader, renderType, model,
                        new Matrix4f(last.pose()), new Matrix3f(last.normal()), applied, now,
                        packedLight, overlay, tint);
                // The pack lights the ordinary program itself; emissive pixels are drawn again through
                // its glowing-entity program, which the pack renders unlit and feeds to its bloom.
                ShaderInstance glowShader = !applied.effect().emissive()
                        ? null
                        : IrisCompatInternal.getEffectShader(renderType, applied.effect(), true);
                if (glowShader != null) {
                    ChaosShaderPackEffectDraw.draw(glowShader, RenderType.eyes(appearance.texture()), model,
                            new Matrix4f(last.pose()), new Matrix3f(last.normal()), applied, now,
                            packedLight, overlay, tint);
                }
                continue;
            }
            VertexConsumer buffer = bufferSource.getBuffer(renderType);
            GeoImmediateRenderer.renderModel(model, poseStack, buffer, packedLight, overlay, tint);
        }
        poseStack.popPose();
        return true;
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

    /** Component-wise product of two RGBA8 colours. */
    private static int multiplyTint(int a, int b) {
        if (b == ChaosShaderEffect.NO_TINT) {
            return a;
        }
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int product = ((a >>> shift) & 0xFF) * ((b >>> shift) & 0xFF) / 255;
            result |= product << shift;
        }
        return result;
    }

    /** Drops every tracked entity without releasing GPU storage; called when the scene itself is torn down. */
    public static void clear() {
        INSTANCES.clear();
        BLENDING.clear();
        DRAW_SLOTS.clear();
    }

    private record DrawSlotKey(ChaosRetainedEntityAppearance appearance, @Nullable ChaosShaderEffect effect) {
    }

    private static DrawSlotBinding resolveDrawSlot(
            ChaosEngineEntityScene scene, ChaosRetainedEntityAppearance appearance, @Nullable ChaosShaderEffect effect) {
        DrawSlotKey key = new DrawSlotKey(appearance, effect);
        DrawSlotBinding existing = DRAW_SLOTS.get(key);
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
                effect,
                appearance.boundingRadius());

        GeoAnimationData.AnimationClip clip =
                animationData == null || appearance.clip() == null ? null : animationData.get(appearance.clip());
        float clipLengthSeconds = clip == null ? 0.0f : Math.max(clip.lengthSeconds(), 0.0f);

        DrawSlotBinding binding = new DrawSlotBinding(drawSlot, clipLengthSeconds);
        DRAW_SLOTS.put(key, binding);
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
