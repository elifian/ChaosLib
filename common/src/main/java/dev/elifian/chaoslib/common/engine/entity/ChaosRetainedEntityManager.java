package dev.elifian.chaoslib.common.engine.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.elifian.chaoslib.common.animatable.cache.AnimationRuntimeSide;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimatableManager;
import dev.elifian.chaoslib.common.api.animation.AnimationPlaybackController;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.render.ChaosShaderPackRenderer;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.client.multipart.GeoMultipartClientPoseStore;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.ChaosEngineSectionVisibility;
import dev.elifian.chaoslib.common.engine.ChaosEnginePhase;
import dev.elifian.chaoslib.common.cache.ChaosLibCacheRegistry;
import dev.elifian.chaoslib.common.engine.render.ChaosMaterial;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedDefinition;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedEntityRenderer;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedRenderer;
import dev.elifian.chaoslib.common.engine.render.ChaosTints;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartServerAnimationRuntime;
import dev.elifian.chaoslib.common.util.GeoImmediateRenderer;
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

@ClientOnly
public final class ChaosRetainedEntityManager {
    private record DrawSlotBinding(int drawSlot, float clipLengthSeconds) {
    }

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

    private static final Map<Entity, Registration> INSTANCES = Collections.synchronizedMap(new IdentityHashMap<>());
    private static final List<InstanceRegistration> BLENDING = new ArrayList<>();
    private static final Map<DrawSlotKey, DrawSlotBinding> DRAW_SLOTS = new HashMap<>();

    private static final double MOTION_MARGIN_BLOCKS = 1.0;

    private ChaosRetainedEntityManager() {
    }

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
        float yaw = entity instanceof GeoMultipartEntity multipart
                ? multipart.getMultipartRenderYawDegrees(1.0f) * ((float) Math.PI / 180.0f)
                : (float) Math.PI - GeoMultipartServerAnimationRuntime.resolveBodyYaw(entity)
                        * ((float) Math.PI / 180.0f);
        float pitch = entity instanceof GeoMultipartEntity multipart
                ? multipart.getMultipartRootPitchDegrees() * ((float) Math.PI / 180.0f)
                : 0.0f;
        int packedLight =
                LevelRenderer.getLightColor(entity.level(), BlockPos.containing(entity.getX(), entity.getY(),
                        entity.getZ()));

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

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static ChaosShaderEffect.@Nullable Applied shaderEffect(
            Entity entity, ChaosRetainedRenderer<Entity, Object> renderer) {
        return renderer instanceof ChaosRetainedEntityRenderer entityRenderer
                ? entityRenderer.shaderEffect(entity)
                : null;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int opacityPercent(Entity entity, ChaosRetainedRenderer<Entity, Object> renderer) {
        return renderer instanceof ChaosRetainedEntityRenderer entityRenderer
                ? Math.max(0, Math.min(100, entityRenderer.opacity(entity)))
                : 100;
    }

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
        float renderYaw = entity instanceof GeoMultipartEntity multipart
                ? multipart.getMultipartRenderYawDegrees(partialTick)
                : 180.0f - (entity instanceof LivingEntity living
                        ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot)
                        : entity.getViewYRot(partialTick));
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
        poseStack.mulPose(Axis.YP.rotationDegrees(renderYaw));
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
        ChaosShaderPackRenderer packRenderer = ChaosShaderPackRendering.activeRenderer();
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
            int packTint = scaleAlpha(appearance.tint(), opacity);
            if (applied != null && packRenderer != null && !packRenderer.isRenderingShadow()) {
                PoseStack.Pose last = poseStack.last();
                ChaosShaderPackEffectDraw.submitToRenderer(renderType, model, new Matrix4f(last.pose()),
                        new Matrix3f(last.normal()), applied, packedLight, overlay, packTint);
                continue;
            }
            ShaderInstance effectShader = applied == null
                    ? null
                    : IrisCompatInternal.getEffectShader(renderType, applied.effect(), false);
            if (effectShader != null) {
                PoseStack.Pose last = poseStack.last();
                Matrix4f modelMatrix = new Matrix4f(last.pose());
                Matrix3f normalMatrix = new Matrix3f(last.normal());
                if (ChaosShaderPackEffectDraw.submit(effectShader, renderType, model, modelMatrix, normalMatrix,
                        applied, packedLight, overlay, packTint)) {
                    ShaderInstance glowShader = !applied.effect().emissive()
                            ? null
                            : IrisCompatInternal.getEffectShader(renderType, applied.effect(), true);
                    if (glowShader != null) {
                        ChaosShaderPackEffectDraw.submit(glowShader, RenderType.eyes(appearance.texture()), model,
                                modelMatrix, normalMatrix, applied, packedLight, overlay, packTint);
                    }
                    continue;
                }
            }
            int tint = scaleAlpha(ChaosTints.multiply(appearance.tint(), fallbackTint), opacity);
            VertexConsumer buffer = bufferSource.getBuffer(renderType);
            GeoImmediateRenderer.renderModel(model, poseStack, buffer, packedLight, overlay, tint);
        }
        poseStack.popPose();
        return true;
    }

    private static int scaleAlpha(int tint, int opacityPercent) {
        return opacityPercent >= 100 ? tint : (tint & 0xFFFFFF00) | ((tint & 0xFF) * opacityPercent / 100);
    }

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

    static boolean drawsWithShaderPack(Entity entity) {
        Registration registration = INSTANCES.get(entity);
        ChaosEngineEntityScene scene = ChaosEngine.getEntityScene();
        return registration != null && scene != null && ChaosEngineConfig.isEnabled() && scene.drawsWithShaderPack()
                && ChaosEngineEntityScene.drawsEffectInShaderPack(registration.effect());
    }

    @Nullable
    static void markOccupiedSections(ChaosEngineSectionVisibility visibility) {
        synchronized (INSTANCES) {
            for (Map.Entry<Entity, Registration> entry : INSTANCES.entrySet()) {
                Entity entity = entry.getKey();
                double radius = entry.getValue().primary().appearance().boundingRadius() + MOTION_MARGIN_BLOCKS;
                visibility.markSphere(entity.getX(), entity.getY(), entity.getZ(), radius);
            }
        }
    }

    static ChaosRetainedEntityAppearance currentAppearance(Entity entity) {
        Registration registration = INSTANCES.get(entity);
        return registration == null ? null : registration.primary().appearance();
    }

    public static void clear() {
        INSTANCES.clear();
        BLENDING.clear();
        DRAW_SLOTS.clear();
    }

    private record DrawSlotKey(ChaosRetainedEntityAppearance appearance, @Nullable ChaosShaderEffect effect) {
    }

    private static DrawSlotBinding resolveDrawSlot(
            ChaosEngineEntityScene scene, ChaosRetainedEntityAppearance appearance,
            @Nullable ChaosShaderEffect effect) {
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
                appearance.boundingRadius(), appearance.model());

        GeoAnimationData.AnimationClip clip =
                animationData == null || appearance.clip() == null ? null : animationData.get(appearance.clip());
        float clipLengthSeconds = clip == null ? 0.0f : Math.max(clip.lengthSeconds(), 0.0f);

        DrawSlotBinding binding = new DrawSlotBinding(drawSlot, clipLengthSeconds);
        DRAW_SLOTS.put(key, binding);
        return binding;
    }
    public static RenderType retainedRenderType(ResourceLocation texture) {
        return RenderType.entityCutout(texture);
    }

}
