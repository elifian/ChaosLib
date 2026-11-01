package dev.elifian.chaoslib.common.engine.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.elifian.chaoslib.common.animatable.cache.AnimationRuntimeSide;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimationPlaybackController;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.locomotion.GeoFootPlantingEntity;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerEntity;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.api.tick.ChaosTickSpreading;
import dev.elifian.chaoslib.common.cache.ChaosLibCacheRegistry;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationLoader;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.client.multipart.GeoMultipartClientPoseStore;
import dev.elifian.chaoslib.common.client.multipart.GeoMultipartClientThrottle;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.engine.ChaosEnginePhase;
import dev.elifian.chaoslib.common.engine.ChaosEngineSectionVisibility;
import dev.elifian.chaoslib.common.engine.render.ChaosMaterial;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedDefinition;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedEntityRenderer;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedRenderer;
import dev.elifian.chaoslib.common.engine.render.ChaosTints;
import dev.elifian.chaoslib.common.locomotion.GeoFootPlanting;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartClientAnimationRuntime;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartServerAnimationRuntime;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import dev.elifian.chaoslib.common.tick.ChaosTickSpreadEntity;
import dev.elifian.chaoslib.common.util.RenderUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.FrustumIntersection;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
//#if MC < 26.3
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.common.api.render.ChaosShaderPackRenderer;
import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import net.minecraft.client.renderer.ShaderInstance;
//#endif
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.util.GeoSubmitRenderer;
//$$ import net.minecraft.client.renderer.LightTexture;
//$$ import net.minecraft.client.renderer.rendertype.RenderTypes;
//#else
import dev.elifian.chaoslib.common.util.GeoImmediateRenderer;
//#endif

@ClientOnly
public final class ChaosRetainedEntityManager {
    public interface RegisteredEntity {
        @Nullable
        Registration chaoslib$retainedRegistration();

        void chaoslib$setRetainedRegistration(@Nullable Registration registration);
    }

    private record DrawSlotBinding(int drawSlot, float clipLengthSeconds) {
    }

    private static final class InstanceRegistration {
        private final Entity entity;
        private final int drawSlot;
        private final int instanceSlot;
        private float clipAnchorSeconds;
        private double anchoredAnimationTick = Double.NaN;
        private final float phaseFraction;
        private final float clipLengthSeconds;
        private final ChaosRetainedEntityAppearance appearance;
        private @Nullable Blend blend;
        private boolean planted;
        private int transientPoseBase = -1;
        private @Nullable BakedGeoModel transientModel;
        private float transientPoseSeconds;

        private InstanceRegistration(Entity entity, int drawSlot, int instanceSlot, float clipAnchorSeconds, float phaseFraction, float clipLengthSeconds, ChaosRetainedEntityAppearance appearance) {
            this.entity = entity;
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

    private record Blend(GeoAnimationData animations, String fromClip, float fromAnchorSeconds, float fromPhaseFraction, float fromClipLengthSeconds, float fromAnimationSpeed, float startSeconds, float durationSeconds) {
    }

    public static final class Registration {
        private final Entity entity;
        private final Object state;
        private final boolean translucent;
        private final @Nullable ChaosShaderEffect effect;
        private final List<InstanceRegistration> passes;
        private int index = -1;

        private Registration(Entity entity, Object state, boolean translucent, @Nullable ChaosShaderEffect effect, List<InstanceRegistration> passes) {
            this.entity = entity;
            this.state = state;
            this.translucent = translucent;
            this.effect = effect;
            this.passes = List.copyOf(passes);
        }

        private InstanceRegistration primary() {
            return this.passes.get(0);
        }
    }

    private static final List<InstanceRegistration> TRANSIENT = new ArrayList<>();
    private static final Map<DrawSlotKey, DrawSlotBinding> DRAW_SLOTS = new HashMap<>();
    private static final FrustumIntersection BLEND_FRUSTUM = new FrustumIntersection();
    private static final Matrix4f BLEND_VIEW_PROJECTION = new Matrix4f();
    private static final Matrix4f FOOT_ROOT = new Matrix4f();

    private static final double MOTION_MARGIN_BLOCKS = 1.0;
    private static final float BLEND_POSE_INTERVAL_SECONDS = 1.0f / 25.0f;
    private static final int BOUNDS_STRIDE = 4;

    private static Registration[] registered = new Registration[64];
    private static double[] registeredBounds = new double[64 * BOUNDS_STRIDE];
    private static int registeredCount;

    private ChaosRetainedEntityManager() {
    }

    public static void ensureRegistered(Entity entity) {
        if (registration(entity) == null) tick(entity);
    }

    public static void tick(Entity entity) {
        ChaosRetainedRenderer<Entity, Object> renderer = ChaosRetainedEntityRenderers.resolve(entity.getType());
        if (!(entity instanceof ChaosRetainedEntity) && renderer == null) return;
        if (renderer == null) {
            remove(entity);
            return;
        }

        ChaosEngineEntityScene scene = ChaosEngine.getEntityScene();
        if (scene == null) return;

        ChaosRetainedDefinition<Entity, Object> definition = renderer.definition();
        Object state = definition.state().apply(entity);

        int blockX = (int) Math.floor(entity.getX());
        int blockY = (int) Math.floor(entity.getY());
        int blockZ = (int) Math.floor(entity.getZ());
        float offsetX = (float) (entity.getX() - blockX);
        float offsetY = (float) (entity.getY() - blockY);
        float offsetZ = (float) (entity.getZ() - blockZ);
        float yaw = instanceYaw(entity);
        float pitch = instancePitch(entity);
        int packedLight = LevelRenderer.getLightColor(entity.level(), BlockPos.containing(entity.getX(), entity.getY(), entity.getZ()));

        ChaosShaderEffect.Applied applied = shaderEffect(entity, renderer);
        ChaosShaderEffect effect = applied == null ? null : applied.effect();
        int opacity = opacityPercent(entity, renderer);
        boolean translucent = opacity < 100 || effect != null && effect.translucent();
        float tickPhase = Math.max(((ChaosTickSpreadEntity) entity).chaoslib$tickPhase(), 0.0f);
        Registration registration = registration(entity);
        if (registration != null && Objects.equals(registration.state, state) && registration.translucent == translucent && registration.effect == effect) {
            AnimationPlaybackController<?> hitboxController = hitboxController(entity);
            for (InstanceRegistration pass : registration.passes) {
                scene.tick(pass.instanceSlot(), blockX, blockY, blockZ, offsetX, offsetY, offsetZ, yaw, pitch);
                scene.updateTickPhase(pass.instanceSlot(), tickPhase);
                scene.updateInstanceLight(pass.instanceSlot(), packedLight);
                if (hitboxController != null) reanchorMultipartPhase(scene, entity, hitboxController, pass);
            }
            writeBounds(registration);
            writeEffects(scene, entity, renderer, registration, applied);
            updatePlanting(scene, entity, registration);
            publishMultipartPoses(entity, registration.primary());
            return;
        }

        List<InstanceRegistration> previousPasses = registration == null ? List.of() : registration.passes;
        if (registration != null) {
            unregister(registration);
            release(scene, registration);
        }
        List<ChaosRetainedEntityAppearance> appearances = ChaosRetainedEntityAppearanceRegistry.resolveAll(definition, state);
        if (appearances.isEmpty()) return;

        AnimationPlaybackController<?> hitboxController = hitboxController(entity);
        float clipAnchorSeconds = clipAnchorSeconds(entity, hitboxController, ChaosEngineConfig.currentAnimationSeconds());
        double anchoredAnimationTick = hitboxController == null ? Double.NaN : hitboxController.getAccumulatedAnimationTick();
        ArrayList<InstanceRegistration> admittedPasses = new ArrayList<>(appearances.size());
        for (ChaosRetainedEntityAppearance resolved : appearances) {
            ChaosRetainedEntityAppearance appearance = translucent ? asTranslucent(resolved) : resolved;
            DrawSlotBinding binding = resolveDrawSlot(scene, appearance, effect, dynamicBones(entity));
            float clipLengthSeconds = binding.clipLengthSeconds();
            float phaseFraction = appearance.phaseByPosition() ? ChaosEnginePhase.forPosition(blockX, blockY, blockZ) : 0.0f;
            float gpuSpeed = clipLengthSeconds > 1.0e-4f ? appearance.animationSpeed() / clipLengthSeconds : 0.0f;
            float gpuPhase = -clipAnchorSeconds * gpuSpeed + phaseFraction;
            int instanceSlot = scene.addInstance(binding.drawSlot(), blockX, blockY, blockZ, offsetX, offsetY, offsetZ, yaw, pitch, gpuPhase, gpuSpeed, appearance.tint(), packedLight);
            scene.updateTickPhase(instanceSlot, tickPhase);
            InstanceRegistration pass = new InstanceRegistration(entity, binding.drawSlot(), instanceSlot, clipAnchorSeconds, phaseFraction, clipLengthSeconds, appearance);
            pass.anchoredAnimationTick = anchoredAnimationTick;
            admittedPasses.add(pass);
        }
        for (int i = 0; i < admittedPasses.size() && i < previousPasses.size(); i++) {
            beginBlend(scene, entity, previousPasses.get(i), admittedPasses.get(i));
        }
        Registration admitted = new Registration(entity, state, translucent, effect, admittedPasses);
        register(admitted);
        writeEffects(scene, entity, renderer, admitted, applied);
        updatePlanting(scene, entity, admitted);
        publishMultipartPoses(entity, admitted.primary());
    }

    private static @Nullable Registration registration(Entity entity) {
        return ((RegisteredEntity) entity).chaoslib$retainedRegistration();
    }

    private static void register(Registration registration) {
        if (registeredCount == registered.length) {
            registered = Arrays.copyOf(registered, registeredCount * 2);
            registeredBounds = Arrays.copyOf(registeredBounds, registeredCount * 2 * BOUNDS_STRIDE);
        }
        registration.index = registeredCount;
        registered[registeredCount++] = registration;
        writeBounds(registration);
        ((RegisteredEntity) registration.entity).chaoslib$setRetainedRegistration(registration);
    }

    private static void unregister(Registration registration) {
        ((RegisteredEntity) registration.entity).chaoslib$setRetainedRegistration(null);
        int index = registration.index;
        int last = --registeredCount;
        if (index != last) {
            Registration moved = registered[last];
            registered[index] = moved;
            moved.index = index;
            System.arraycopy(registeredBounds, last * BOUNDS_STRIDE, registeredBounds, index * BOUNDS_STRIDE, BOUNDS_STRIDE);
        }
        registered[last] = null;
        registration.index = -1;
    }

    private static void writeBounds(Registration registration) {
        int offset = registration.index * BOUNDS_STRIDE;
        registeredBounds[offset] = registration.entity.getX();
        registeredBounds[offset + 1] = registration.entity.getY();
        registeredBounds[offset + 2] = registration.entity.getZ();
        registeredBounds[offset + 3] = registration.primary().appearance().boundingRadius() + MOTION_MARGIN_BLOCKS;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void writeEffects(ChaosEngineEntityScene scene, Entity entity, ChaosRetainedRenderer<Entity, Object> renderer, Registration registration, ChaosShaderEffect.@Nullable Applied applied) {
        int damageTint = 0;
        float deathRoll = 0.0f;
        float deathStartSeconds = 0.0f;
        if (entity instanceof LivingEntity living && renderer instanceof ChaosRetainedEntityRenderer entityRenderer) {
            if (living.hurtTime > 0 || living.deathTime > 0) damageTint = entityRenderer.damageTint(living);
            if (living.deathTime > 0) {
                deathRoll = entityRenderer.deathRotation(living) * ((float) Math.PI / 180.0f);
                deathStartSeconds = ChaosEngineConfig.currentAnimationSeconds() - (living.deathTime - 1) / 20.0f;
            }
        }
        float transparency = 1.0f - opacityPercent(entity, renderer) / 100.0f;
        for (InstanceRegistration pass : registration.passes) {
            scene.updateInstanceEffects(pass.instanceSlot(), damageTint, deathRoll, deathStartSeconds, transparency);
            if (applied != null) {
                scene.updateInstanceEffectParams(pass.instanceSlot(), applied.x(), applied.y(), applied.z(), applied.w());
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static ChaosShaderEffect.@Nullable Applied shaderEffect(Entity entity, ChaosRetainedRenderer<Entity, Object> renderer) {
        return renderer instanceof ChaosRetainedEntityRenderer entityRenderer ? entityRenderer.shaderEffect(entity) : null;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int opacityPercent(Entity entity, ChaosRetainedRenderer<Entity, Object> renderer) {
        return renderer instanceof ChaosRetainedEntityRenderer entityRenderer ? Mth.clamp(entityRenderer.opacity(entity), 0, 100) : 100;
    }

    private static ChaosRetainedEntityAppearance asTranslucent(ChaosRetainedEntityAppearance appearance) {
        if (appearance.materialMode() == ChaosMaterial.Mode.TRANSLUCENT) return appearance;
        return new ChaosRetainedEntityAppearance(appearance.model(), appearance.texture(), ChaosMaterial.Mode.TRANSLUCENT, appearance.animation(), appearance.clip(), appearance.animationSpeed(), appearance.boundingRadius(), appearance.tint(), appearance.phaseByPosition(), appearance.transitionTicks());
    }

    private static void release(ChaosEngineEntityScene scene, Registration registration) {
        for (InstanceRegistration pass : registration.passes) {
            if (pass.transientPoseBase >= 0) {
                scene.releaseTransientPoseSlot(pass.transientPoseBase, pass.transientModel);
                pass.transientPoseBase = -1;
                TRANSIENT.remove(pass);
            }
            pass.blend = null;
            scene.removeInstance(pass.drawSlot(), pass.instanceSlot());
        }
    }

    private static void beginBlend(ChaosEngineEntityScene scene, Entity entity, InstanceRegistration from, InstanceRegistration to) {
        ChaosRetainedEntityAppearance source = from.appearance();
        ChaosRetainedEntityAppearance target = to.appearance();
        if (target.transitionTicks() <= 0 || source.clip() == null || target.clip() == null || target.animation() == null || source.clip().equals(target.clip()) || !source.model().equals(target.model()) || !target.animation().equals(source.animation())) {
            return;
        }

        to.blend = new Blend(GeoAnimationLoader.load(target.animation()), source.clip(), from.clipAnchorSeconds(), from.phaseFraction(), from.clipLengthSeconds(), source.animationSpeed(), ChaosEngineConfig.currentAnimationSeconds(), target.transitionTicks() / 20.0f);
        acquireTransientPose(scene, to);
        writeTransientPose(scene, to, to.blend.startSeconds());
    }

    private static void updatePlanting(ChaosEngineEntityScene scene, Entity entity, Registration registration) {
        if (!(entity instanceof GeoFootPlantingEntity)) return;
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 cameraPosition = positionOf(camera);
        boolean near = entity instanceof GeoWalkerEntity || cameraPosition.distanceToSqr(entity.position()) < ChaosEngineConfig.footPlantingDistanceSquared();
        for (InstanceRegistration pass : registration.passes) {
            boolean planted = near && GeoFootPlanting.needsLivePose(entity, ChaosLibCacheRegistry.getInstance().modelCache().get(pass.appearance().model()), footRoot(entity, 1.0f));
            if (planted == pass.planted) continue;
            pass.planted = planted;
            if (planted) {
                acquireTransientPose(scene, pass);
                writeTransientPose(scene, pass, ChaosEngineConfig.currentAnimationSeconds());
            } else if (pass.blend == null) {
                releaseTransientPose(scene, pass);
            }
        }
    }

    private static void acquireTransientPose(ChaosEngineEntityScene scene, InstanceRegistration pass) {
        if (pass.transientPoseBase >= 0) return;
        BakedGeoModel model = ChaosLibCacheRegistry.getInstance().modelCache().get(pass.appearance().model());
        pass.transientModel = model;
        pass.transientPoseBase = scene.acquireTransientPoseSlot(model);
        scene.updateInstancePose(pass.instanceSlot(), pass.transientPoseBase, 1, scene.transientPoseBoneCount(model));
        TRANSIENT.add(pass);
    }

    private static void releaseTransientPose(ChaosEngineEntityScene scene, InstanceRegistration pass) {
        if (pass.transientPoseBase < 0) return;
        scene.restoreInstancePose(pass.instanceSlot(), pass.drawSlot());
        scene.releaseTransientPoseSlot(pass.transientPoseBase, pass.transientModel);
        pass.transientPoseBase = -1;
        pass.transientModel = null;
        TRANSIENT.remove(pass);
    }

    private static Matrix4f footRoot(Entity entity, float partialTick) {
        return FOOT_ROOT.translation((float) Mth.lerp(partialTick, entity.xo, entity.getX()), (float) Mth.lerp(partialTick, entity.yo, entity.getY()), (float) Mth.lerp(partialTick, entity.zo, entity.getZ())).rotateY(instanceYaw(entity)).rotateX(instancePitch(entity));
    }

    private static float instanceYaw(Entity entity) {
        return entity instanceof GeoMultipartEntity multipart ? multipart.getMultipartRenderYawDegrees(1.0f) * ((float) Math.PI / 180.0f) : (float) Math.PI - GeoMultipartServerAnimationRuntime.resolveBodyYaw(entity) * ((float) Math.PI / 180.0f);
    }

    private static float instancePitch(Entity entity) {
        return entity instanceof GeoMultipartEntity multipart ? multipart.getMultipartRootPitchDegrees() * ((float) Math.PI / 180.0f) : 0.0f;
    }

    public static void updateTransientPoses(ChaosEngineEntityScene scene, ChaosWorldRenderContext context) {
        if (TRANSIENT.isEmpty()) return;

        float now = ChaosEngineConfig.currentAnimationSeconds();
        Camera camera = context.camera();
        double cameraX = 0.0d;
        double cameraY = 0.0d;
        double cameraZ = 0.0d;
        double maxDistanceSquared = 0.0d;
        if (camera != null) {
            BLEND_FRUSTUM.set(BLEND_VIEW_PROJECTION.set(context.projectionMatrix()).mul(context.viewMatrix()));
            Vec3 position = positionOf(camera);
            cameraX = position.x;
            cameraY = position.y;
            cameraZ = position.z;
            double maxDistance = ChaosEngineConfig.getMaxRenderDistanceBlocks();
            maxDistanceSquared = maxDistance * maxDistance;
        }
        for (int i = TRANSIENT.size() - 1; i >= 0; i--) {
            InstanceRegistration pass = TRANSIENT.get(i);
            Blend blend = pass.blend;
            if (blend != null && now - blend.startSeconds() >= blend.durationSeconds()) {
                pass.blend = null;
                if (!pass.planted) {
                    releaseTransientPose(scene, pass);
                    continue;
                }
            }
            if (!pass.planted && now - pass.transientPoseSeconds < BLEND_POSE_INTERVAL_SECONDS) continue;
            if (camera != null) {
                double x = pass.entity.getX() - cameraX;
                double y = pass.entity.getY() - cameraY;
                double z = pass.entity.getZ() - cameraZ;
                float radius = (float) (pass.appearance().boundingRadius() + MOTION_MARGIN_BLOCKS);
                if (x * x + y * y + z * z > maxDistanceSquared || !BLEND_FRUSTUM.testSphere((float) x, (float) y, (float) z, radius)) {
                    continue;
                }
            }
            writeTransientPose(scene, pass, now);
        }
    }

    private static void writeTransientPose(ChaosEngineEntityScene scene, InstanceRegistration pass, float now) {
        BakedGeoModel model = pass.transientModel;
        ChaosRetainedEntityAppearance appearance = pass.appearance();
        float time = clipTime(now, pass.clipAnchorSeconds(), appearance.animationSpeed(), pass.phaseFraction(), pass.clipLengthSeconds());
        Blend blend = pass.blend;
        if (blend != null) {
            float blendFraction = Mth.clamp((now - blend.startSeconds()) / blend.durationSeconds(), 0.0f, 1.0f);
            float weight = blendFraction * blendFraction * (3.0f - 2.0f * blendFraction);
            GeoAnimationRuntime.applyBlendedClipPose(blend.animations(), blend.fromClip(), clipTime(now, blend.fromAnchorSeconds(), blend.fromAnimationSpeed(), blend.fromPhaseFraction(), blend.fromClipLengthSeconds()), 1.0f - weight, appearance.clip(), time, weight, model);
        } else if (appearance.animation() != null && appearance.clip() != null) {
            GeoAnimationRuntime.applyClipPose(GeoAnimationLoader.load(appearance.animation()), appearance.clip(), time, model.boneIndex()::get);
        }
        if (pass.planted) {
            float partialTick = ChaosTickSpreading.partialTick(pass.entity, RenderUtils.partialTick(Minecraft.getInstance()));
            GeoFootPlanting.applyLive(pass.entity, model, footRoot(pass.entity, partialTick));
        }
        scene.writeTransientPose(pass.transientPoseBase, model);
        pass.transientPoseSeconds = now;
    }

    private static float clipTime(float now, float anchorSeconds, float speed, float phaseFraction, float length) {
        if (length <= 1.0e-4f) return 0.0f;
        float elapsed = (now - anchorSeconds) * speed + phaseFraction * length;
        return ((elapsed % length) + length) % length;
    }

    private static @Nullable AnimationPlaybackController<?> hitboxController(Entity entity) {
        if (!(entity instanceof GeoMultipartEntity) || !(entity instanceof GeoAnimatable animatable)) return null;

        List<? extends AnimationPlaybackController<?>> controllers = animatable.getAnimatableInstanceCache().getManager(AnimationRuntimeSide.CLIENT_PREDICTED_HITBOX).getPlaybackControllers();
        return controllers.isEmpty() ? null : controllers.get(0);
    }

    private static float clipAnchorSeconds(Entity entity, @Nullable AnimationPlaybackController<?> controller, float renderFrameAnchorSeconds) {
        if (controller == null) return renderFrameAnchorSeconds;

        double elapsedTicks = controller.getAccumulatedAnimationTick() - controller.getAnimationStartedTick();
        float framePartialTick = RenderUtils.partialTick(Minecraft.getInstance());
        float visualPartialTick = ChaosTickSpreading.partialTick(entity, framePartialTick);
        double visualTicks = Math.max(0.0d, elapsedTicks - (1.0f - visualPartialTick) * controller.getAnimationSpeed());
        return renderFrameAnchorSeconds - (float) (visualTicks / 20.0d);
    }

    private static void reanchorMultipartPhase(ChaosEngineEntityScene scene, Entity entity, AnimationPlaybackController<?> controller, InstanceRegistration pass) {
        double animationTick = controller.getAccumulatedAnimationTick();
        if (animationTick == pass.anchoredAnimationTick) return;
        float clipAnchorSeconds = clipAnchorSeconds(entity, controller, ChaosEngineConfig.currentAnimationSeconds());
        float clipLengthSeconds = pass.clipLengthSeconds();
        float gpuSpeed = clipLengthSeconds > 1.0e-4f ? pass.appearance().animationSpeed() / clipLengthSeconds : 0.0f;
        float gpuPhase = -clipAnchorSeconds * gpuSpeed + pass.phaseFraction();
        scene.updateInstancePhase(pass.instanceSlot(), gpuPhase, gpuSpeed);
        pass.clipAnchorSeconds = clipAnchorSeconds;
        pass.anchoredAnimationTick = animationTick;
    }

    private static void publishMultipartPoses(Entity entity, InstanceRegistration registration) {
        if (!(entity instanceof GeoMultipartEntity multipart)) return;

        if (GeoMultipartClientPoseStore.hasCurrentPredictedPose(entity) || !GeoMultipartClientThrottle.isUpdateDue(entity, multipart)) {
            return;
        }

        ChaosRetainedEntityAppearance appearance = registration.appearance();
        if (appearance.animation() == null || appearance.clip() == null || multipart.getTrackedBones().isEmpty()) {
            return;
        }

        float animationTime = clipTime(ChaosEngineConfig.currentAnimationSeconds(), registration.clipAnchorSeconds(), appearance.animationSpeed(), registration.phaseFraction(), registration.clipLengthSeconds());
        GeoMultipartClientAnimationRuntime.publishVisualClipPose(entity, multipart, appearance.model(), ChaosLibCacheRegistry.getInstance().modelCache().get(appearance.model()), GeoAnimationLoader.load(appearance.animation()), appearance.clip(), animationTime);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static boolean renderImmediate(Entity entity, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        Registration registration = registration(entity);
        if (registration == null) return false;
        ChaosRetainedRenderer<Entity, Object> renderer = ChaosRetainedEntityRenderers.resolve(entity.getType());

        ChaosEngineEntityScene scene = ChaosEngine.getEntityScene();
        if (scene == null) return false;
        float renderYaw = entity instanceof GeoMultipartEntity multipart ? multipart.getMultipartRenderYawDegrees(partialTick) : 180.0f - (entity instanceof LivingEntity living ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot) : entity.getViewYRot(partialTick));
        float pitch = scene.interpolatedPitch(registration.primary().instanceSlot(), partialTick);
        boolean damaged = false;
        float deathRoll = 0.0f;
        if (entity instanceof LivingEntity living && renderer instanceof ChaosRetainedEntityRenderer entityRenderer) {
            boolean hurt = living.hurtTime > 0 || living.deathTime > 0;
            damaged = hurt && entityRenderer.damageTint(living) != 0;
            if (living.deathTime > 0) {
                float progress = (float) Math.sqrt((living.deathTime + partialTick - 1.0f) / 20.0f * 1.6f);
                deathRoll = Math.min(progress, 1.0f) * entityRenderer.deathRotation(living);
            }
        }
        int overlay = damaged ? OverlayTexture.pack(OverlayTexture.u(0.0f), true) : OverlayTexture.NO_OVERLAY;

        poseStack.pushPose();
        rotate(poseStack, Axis.YP.rotationDegrees(renderYaw));
        if (pitch != 0.0f) rotate(poseStack, Axis.XP.rotation(pitch));
        if (deathRoll != 0.0f) rotate(poseStack, Axis.ZP.rotationDegrees(deathRoll));
        int opacity = opacityPercent(entity, renderer);
        ChaosShaderEffect.Applied applied = shaderEffect(entity, renderer);
        float now = ChaosEngineConfig.currentAnimationSeconds();
        int fallbackTint = applied == null ? ChaosShaderEffect.NO_TINT : applied.effect().fallbackTint(applied, now);
        for (InstanceRegistration pass : registration.passes) {
            ChaosRetainedEntityAppearance appearance = pass.appearance();
            if (opacity == 0) break;
            BakedGeoModel model = posedModel(entity, pass, now, partialTick);
            RenderType renderType = passRenderType(appearance.texture(), opacity);
            if (submitWithShaderPack(poseStack, renderType, appearance, model, applied, opacity, packedLight, overlay)) {
                continue;
            }
            int tint = scaleAlpha(ChaosTints.multiply(appearance.tint(), fallbackTint), opacity);
            submitModel(bufferSource, poseStack, renderType, model, packedLight, overlay, tint);
        }
        poseStack.popPose();
        return true;
    }

    private static Vec3 positionOf(Camera camera) {
//#if MC >= 26.3
        //$$ return camera.position();
//#else
        return camera.getPosition();
//#endif
    }

    private static void rotate(PoseStack poseStack, Quaternionf rotation) {
//#if MC >= 26.3
        //$$ poseStack.rotate(rotation);
//#else
        poseStack.mulPose(rotation);
//#endif
    }

    private static BakedGeoModel posedModel(Entity entity, InstanceRegistration pass, float now, float partialTick) {
        ChaosRetainedEntityAppearance appearance = pass.appearance();
        BakedGeoModel model = ChaosLibCacheRegistry.getInstance().modelCache().get(appearance.model());
        model.resetPose();
        float time = clipTime(now, pass.clipAnchorSeconds(), appearance.animationSpeed(), pass.phaseFraction(), pass.clipLengthSeconds());
        Blend blend = pass.blend;
        if (blend != null) {
            float blendFraction = Mth.clamp((now - blend.startSeconds()) / blend.durationSeconds(), 0.0f, 1.0f);
            float weight = blendFraction * blendFraction * (3.0f - 2.0f * blendFraction);
            GeoAnimationRuntime.applyBlendedClipPose(blend.animations(), blend.fromClip(), clipTime(now, blend.fromAnchorSeconds(), blend.fromAnimationSpeed(), blend.fromPhaseFraction(), blend.fromClipLengthSeconds()), 1.0f - weight, appearance.clip(), time, weight, model);
        } else if (appearance.animation() != null && appearance.clip() != null) {
            GeoAnimationRuntime.applyClipPose(GeoAnimationLoader.load(appearance.animation()), appearance.clip(), time, model.boneIndex()::get);
        }
        if (pass.planted) GeoFootPlanting.applyLive(entity, model, footRoot(entity, partialTick));
        return model;
    }

    private static RenderType passRenderType(ResourceLocation texture, int opacity) {
//#if MC >= 26.3
        //$$ return opacity < 100 ? RenderTypes.entityTranslucent(texture) : RenderTypes.entityCutout(texture);
//#else
        return opacity < 100 ? RenderType.entityTranslucent(texture) : RenderType.entityCutoutNoCull(texture);
//#endif
    }

    private static int scaleAlpha(int tint, int opacityPercent) {
        return opacityPercent >= 100 ? tint : (tint & 0xFFFFFF00) | ((tint & 0xFF) * opacityPercent / 100);
    }

    public static void remove(Entity entity) {
        Registration registration = registration(entity);
        if (registration == null) return;

        unregister(registration);
        ChaosEngineEntityScene scene = ChaosEngine.getEntityScene();
        if (scene != null) release(scene, registration);
    }

    static boolean drawsWithShaderPack(Entity entity) {
        Registration registration = registration(entity);
        ChaosEngineEntityScene scene = ChaosEngine.getEntityScene();
        return registration != null && scene != null && ChaosEngineConfig.isEnabled() && scene.drawsWithShaderPack() && ChaosEngineEntityScene.drawsEffectInShaderPack(registration.effect);
    }

    static void markOccupiedSections(ChaosEngineSectionVisibility visibility) {
        double[] bounds = registeredBounds;
        for (int offset = 0, end = registeredCount * BOUNDS_STRIDE; offset < end; offset += BOUNDS_STRIDE) {
            visibility.markSphere(bounds[offset], bounds[offset + 1], bounds[offset + 2], bounds[offset + 3]);
        }
    }

    static @Nullable ChaosRetainedEntityAppearance currentAppearance(Entity entity) {
        Registration registration = registration(entity);
        return registration == null ? null : registration.primary().appearance();
    }

    public static void clear() {
        for (int i = 0; i < registeredCount; i++) {
            ((RegisteredEntity) registered[i].entity).chaoslib$setRetainedRegistration(null);
            registered[i] = null;
        }
        registeredCount = 0;
        TRANSIENT.clear();
        DRAW_SLOTS.clear();
    }

    private record DrawSlotKey(ChaosRetainedEntityAppearance appearance, @Nullable ChaosShaderEffect effect, Set<String> dynamicBones) {
    }

    private static DrawSlotBinding resolveDrawSlot(ChaosEngineEntityScene scene, ChaosRetainedEntityAppearance appearance, @Nullable ChaosShaderEffect effect, Set<String> dynamicBones) {
        DrawSlotKey key = new DrawSlotKey(appearance, effect, dynamicBones);
        DrawSlotBinding existing = DRAW_SLOTS.get(key);
        if (existing != null) return existing;

        GeoAnimationData animationData = appearance.animation() == null ? null : GeoAnimationLoader.load(appearance.animation());
        int drawSlot = scene.registerDraw(ChaosLibCacheRegistry.getInstance().modelCache().get(appearance.model()), animationData, appearance.clip(), appearance.texture(), new ChaosMaterial(appearance.texture(), appearance.materialMode()).renderType(), effect, appearance.boundingRadius(), appearance.model(), dynamicBones, ChaosRetainedAppearance.IDENTITY_ROOT);

        GeoAnimationData.AnimationClip clip = animationData == null || appearance.clip() == null ? null : animationData.get(appearance.clip());
        float clipLengthSeconds = clip == null ? 0.0f : Math.max(clip.lengthSeconds(), 0.0f);

        DrawSlotBinding binding = new DrawSlotBinding(drawSlot, clipLengthSeconds);
        DRAW_SLOTS.put(key, binding);
        return binding;
    }

    private static Set<String> dynamicBones(Entity entity) {
        return entity instanceof GeoFootPlantingEntity planting ? GeoFootPlanting.rigBones(planting.getFootRig()) : Set.of();
    }

    public static RenderType retainedRenderType(ResourceLocation texture) {
//#if MC >= 26.3
        //$$ return RenderTypes.entityCutoutCull(texture);
//#else
        return RenderType.entityCutout(texture);
//#endif
    }

//#if MC < 26.3
    private static boolean submitWithShaderPack(PoseStack poseStack, RenderType renderType, ChaosRetainedEntityAppearance appearance, BakedGeoModel model, ChaosShaderEffect.@Nullable Applied applied, int opacity, int packedLight, int overlay) {
        if (applied == null) return false;
        ChaosShaderPackRenderer packRenderer = ChaosShaderPackRendering.activeRenderer();
        int packTint = scaleAlpha(appearance.tint(), opacity);
        if (packRenderer != null && !packRenderer.isRenderingShadow()) {
            PoseStack.Pose last = poseStack.last();
            ChaosShaderPackEffectDraw.submitToRenderer(renderType, model, new Matrix4f(last.pose()), new Matrix3f(last.normal()), applied, packedLight, overlay, packTint);
            return true;
        }
        ShaderInstance effectShader = IrisCompatInternal.getEffectShader(renderType, applied.effect(), false);
        if (effectShader == null) return false;
        PoseStack.Pose last = poseStack.last();
        Matrix4f modelMatrix = new Matrix4f(last.pose());
        Matrix3f normalMatrix = new Matrix3f(last.normal());
        boolean drawn = ChaosShaderPackEffectDraw.submit(effectShader, renderType, model, modelMatrix, normalMatrix, applied, packedLight, overlay, packTint);
        if (!drawn) return false;
        ShaderInstance glowShader = !applied.effect().emissive() ? null : IrisCompatInternal.getEffectShader(renderType, applied.effect(), true);
        if (glowShader != null) {
            ChaosShaderPackEffectDraw.submit(glowShader, RenderType.eyes(appearance.texture()), model, modelMatrix, normalMatrix, applied, packedLight, overlay, packTint);
        }
        return true;
    }
//#else
    //$$ private static boolean submitWithShaderPack(PoseStack poseStack, RenderType renderType, ChaosRetainedEntityAppearance appearance, BakedGeoModel model, ChaosShaderEffect.@Nullable Applied applied, int opacity, int packedLight, int overlay) {
        //$$ return false;
    //$$ }
//#endif

//#if MC >= 26.3
    //$$ private static void submitModel(MultiBufferSource bufferSource, PoseStack poseStack, RenderType renderType, BakedGeoModel model, int packedLight, int overlay, int tint) {
        //$$ GeoSubmitRenderer.submitModel(bufferSource, poseStack, renderType, model, packedLight, overlay, tint);
    //$$ }
//#else
    private static void submitModel(MultiBufferSource bufferSource, PoseStack poseStack, RenderType renderType, BakedGeoModel model, int packedLight, int overlay, int tint) {
        VertexConsumer buffer = bufferSource.getBuffer(renderType);
        GeoImmediateRenderer.renderModel(model, poseStack, buffer, packedLight, overlay, tint);
    }
//#endif
}