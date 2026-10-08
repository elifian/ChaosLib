package dev.elifian.chaoslib.common.gpu.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.model.GeoModel;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.client.texture.AnimatedTextureSupport;
//#if MC >= 1.21.1
import dev.elifian.chaoslib.common.compat.iris.ChaosIrisShaderPackProgramCompiler;
//#else
//$$ import dev.elifian.chaoslib.common.compat.iris.ChaosShaderPackPrograms;
//#endif
import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.common.config.ChaosAmdRenderingSafetyMode;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuAttributeType;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostGlobals;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPrimitive;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInput;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInputDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlInterop;
import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuAnimationPoseStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuBoneDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuBoneResolveDispatcher;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuDriverInfo;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuInstanceDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuInstancedPoseBatchStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuLightDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.renderer.block.ChaosBlockEntityRenderFrameClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.resources.ResourceLocation;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@ClientOnly
public final class ChaosGpuShaderPackRenderer {
    private static final Object REST_POSE_CPU_CACHE_KEY = new Object();
    private static final float[] EMPTY_EMISSIVE_MASK = new float[]{0.0f};
    private static final int[] EMPTY_BONE_LIGHT_DATA = new int[]{0};
    private static final Matrix4f PROJECTION_MATRIX_SCRATCH = new Matrix4f();
    private static final Matrix4f TEXTURE_MATRIX_SCRATCH = new Matrix4f();
    private static final int FLOAT_BYTES = Float.BYTES;
    private static final String TRANSFORM_FEEDBACK_VERTEX_SHADER = "assets/chaoslib/shaders/internal/transform_feedback/shaderpack/default.vsh";
    private static final String AMD_TRANSFORM_FEEDBACK_VERTEX_SHADER = "assets/chaoslib/shaders/internal/transform_feedback/shaderpack/amd.vsh";
    private static final String TRANSFORM_FEEDBACK_FRAGMENT_SHADER = "assets/chaoslib/shaders/internal/transform_feedback/passthrough_150.fsh";
    private static final Map<ChaosGpuGeoMesh, MeshTransformCache> TRANSFORMED_MESH_CACHE = Collections.synchronizedMap(new IdentityHashMap<>());
    private static final int MAX_TRANSFORMED_MESHES_PER_MESH = 32;
    private static final Map<ChaosGpuGeoMesh, InstancedSourceMesh> INSTANCED_SOURCE_MESH_CACHE =
            Collections.synchronizedMap(new IdentityHashMap<>());
    private static final Map<ChaosGpuGeoMesh, SourceMesh> SOURCE_MESH_CACHE = Collections.synchronizedMap(new IdentityHashMap<>());
    private static final Map<Integer, SkinningUniforms> SKINNING_UNIFORM_CACHE = new HashMap<>();
    private static final Map<Integer, ChaosGpuPipeline> HOST_PIPELINE_CACHE = new HashMap<>();
    private static final ChaosGpuBindings BINDINGS = new ChaosGpuBindings();
    private static final ChaosGpuHostState DRAW_HOST_STATE = new ChaosGpuHostState();
    private static final ChaosGpuHostState FEEDBACK_HOST_STATE = new ChaosGpuHostState();
    private static ChaosGpuPipeline transformFeedbackPipeline;
    private static int bonePoseSamplerUniformLocation = -1;
    private static int boneLightSamplerUniformLocation = -1;
    private static int lightUniformLocation = -1;
    private static int useBoneLightSamplerUniformLocation = -1;
    private static int boneDataResolvedUniformLocation = -1;
    private static int bonePoseBaseUniformLocation = -1;
    private static int modelWorldRelUniformLocation = -1;
    private static int useWorldLightVolumeUniformLocation = -1;
    private static int cameraWorldPosUniformLocation = -1;
    private static int lightVolumeBlockOriginUniformLocation = -1;
    private static int lightVolumeSizeUniformLocation = -1;
    private static int blockLightVolumeSamplerUniformLocation = -1;
    private static int skyLightVolumeSamplerUniformLocation = -1;

    private ChaosGpuShaderPackRenderer() {
    }

    public static void invalidateAll() {
        synchronized (TRANSFORMED_MESH_CACHE) {
            for (MeshTransformCache cache : TRANSFORMED_MESH_CACHE.values()) {
                cache.close();
            }
            TRANSFORMED_MESH_CACHE.clear();
        }

        synchronized (SOURCE_MESH_CACHE) {
            for (SourceMesh sourceMesh : SOURCE_MESH_CACHE.values()) {
                sourceMesh.close();
            }
            SOURCE_MESH_CACHE.clear();
        }

        synchronized (INSTANCED_SOURCE_MESH_CACHE) {
            for (InstancedSourceMesh instancedMesh : INSTANCED_SOURCE_MESH_CACHE.values()) {
                instancedMesh.close();
            }
            INSTANCED_SOURCE_MESH_CACHE.clear();
        }
        SKINNING_UNIFORM_CACHE.clear();
        HOST_PIPELINE_CACHE.clear();

        if (transformFeedbackPipeline != null) {
            transformFeedbackPipeline.close();
            ChaosGpu.executor().checkErrors("ChaosGpuShaderPackRenderer.invalidateAll.glDeleteProgram");
            transformFeedbackPipeline = null;
            bonePoseSamplerUniformLocation = -1;
            boneLightSamplerUniformLocation = -1;
            lightUniformLocation = -1;
            useBoneLightSamplerUniformLocation = -1;
            boneDataResolvedUniformLocation = -1;
        bonePoseBaseUniformLocation = -1;
            modelWorldRelUniformLocation = -1;
            useWorldLightVolumeUniformLocation = -1;
            cameraWorldPosUniformLocation = -1;
            lightVolumeBlockOriginUniformLocation = -1;
            lightVolumeSizeUniformLocation = -1;
            blockLightVolumeSamplerUniformLocation = -1;
            skyLightVolumeSamplerUniformLocation = -1;
        }

//#if MC >= 1.21.1
        ChaosIrisShaderPackProgramCompiler.invalidateAll();
//#else
        //$$ ChaosShaderPackPrograms.invalidateAll();
//#endif
    }

    public static <T extends GeoAnimatable> boolean render(
            PoseStack poseStack,
            T animatable,
            GeoModel<T> geoModel,
            AnimationState<T> animationState,
            ResourceLocation texture,
            ResourceLocation emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            RenderType renderType,
            RenderType emissiveRenderType
    ) {
        return render(
                poseStack,
                animatable,
                geoModel,
                animationState,
                texture,
                emissiveTexture,
                model,
                packedLight,
                boneLightData,
                includedBones,
                emissiveBones,
                emissiveStrength,
                OverlayTexture.NO_OVERLAY,
                renderType,
                emissiveRenderType,
                ChaosShaderRenderPhase.NONE,
                animatable.getPoseKey()
        );
    }

    public static <T extends GeoAnimatable> boolean render(
            PoseStack poseStack,
            T animatable,
            ResourceLocation texture,
            ResourceLocation emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            RenderType renderType,
            RenderType emissiveRenderType,
            ChaosShaderRenderPhase phase,
            Object poseCacheKey
    ) {
        return render(
                poseStack,
                animatable,
                texture,
                emissiveTexture,
                model,
                packedLight,
                boneLightData,
                includedBones,
                emissiveBones,
                emissiveStrength,
                OverlayTexture.NO_OVERLAY,
                renderType,
                emissiveRenderType,
                phase,
                poseCacheKey
        );
    }

    public static <T extends GeoAnimatable> boolean render(
            PoseStack poseStack,
            T animatable,
            ResourceLocation texture,
            ResourceLocation emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            int packedOverlay,
            RenderType renderType,
            RenderType emissiveRenderType,
            ChaosShaderRenderPhase phase,
            Object poseCacheKey
    ) {
        if (!ChaosGpuRenderRuntime.isShaderPackPipelineActive() || !ChaosGpuRenderRuntime.isGpuPathSupported(model)) {
            return false;
        }

        RenderType phasedRenderType = IrisCompatInternal.wrapRenderLayer(renderType, phase);
        RenderType phasedEmissiveRenderType = IrisCompatInternal.wrapRenderLayer(emissiveRenderType, phase);

        ChaosGpuGeoMesh baseMesh = ChaosGpuGeoMesh.getOrCreate(model, includedBones, shouldNormalizeAnimatedTextureUv(texture, includedBones));
        if (baseMesh.getInstancedVertexCount() <= 0) {
            return true;
        }

        ensureTransformFeedbackProgram();
        if (transformFeedbackPipeline == null || !ChaosGpuRenderRuntime.isGpuPathSupported()) {
            return false;
        }

        Object bonePoseData = ChaosGpuAnimationPoseStorage.prepareRestPoseToken(baseMesh);
        if (bonePoseData == null) {
            float[] poseData = ChaosGpuPoseDataCache.prepareBonePoseData(REST_POSE_CPU_CACHE_KEY, model, baseMesh);
            bonePoseData = ChaosGpuAnimationPoseStorage.prepareUploadedPoseToken(baseMesh, poseData, REST_POSE_CPU_CACHE_KEY, animatable);
            if (bonePoseData == null) {
                bonePoseData = poseData;
            }
        }
        if (!ChaosGpuWorldRenderDispatcher.enqueue(
                phasedRenderType,
                baseMesh,
                texture,
                null,
                poseStack.last().pose(),
                packedLight,
                boneLightData,
                bonePoseData,
                null,
                1.0f,
                packedOverlay,
                phase,
                1.0f
        )) {
            return false;
        }

        if (emissiveTexture == null || emissiveBones == null || emissiveBones.isEmpty() || phasedEmissiveRenderType == null) {
            return true;
        }

        ChaosGpuGeoMesh emissiveMesh = ChaosGpuGeoMesh.getOrCreate(model, emissiveBones, shouldNormalizeAnimatedTextureUv(emissiveTexture, emissiveBones));
        if (emissiveMesh.getInstancedVertexCount() <= 0) {
            return true;
        }

        float scaledEmissiveStrength = Math.max(0.0f, emissiveStrength);
        if (scaledEmissiveStrength <= 0.0f) {
            return true;
        }

        return ChaosGpuWorldRenderDispatcher.enqueue(
                phasedEmissiveRenderType,
                emissiveMesh,
                emissiveTexture,
                null,
                poseStack.last().pose(),
                LightTexture.FULL_BRIGHT,
                null,
                bonePoseData,
                null,
                scaledEmissiveStrength,
                OverlayTexture.NO_OVERLAY,
                phase,
                scaledEmissiveStrength
        );
    }

    public static <T extends GeoAnimatable> boolean render(
            PoseStack poseStack,
            T animatable,
            GeoModel<T> geoModel,
            AnimationState<T> animationState,
            ResourceLocation texture,
            ResourceLocation emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            RenderType renderType,
            RenderType emissiveRenderType,
            ChaosShaderRenderPhase phase,
            Object poseCacheKey
    ) {
        return render(
                poseStack,
                animatable,
                geoModel,
                animationState,
                texture,
                emissiveTexture,
                model,
                packedLight,
                boneLightData,
                includedBones,
                emissiveBones,
                emissiveStrength,
                OverlayTexture.NO_OVERLAY,
                renderType,
                emissiveRenderType,
                phase,
                poseCacheKey
        );
    }

    public static <T extends GeoAnimatable> boolean render(
            PoseStack poseStack,
            T animatable,
            GeoModel<T> geoModel,
            AnimationState<T> animationState,
            ResourceLocation texture,
            ResourceLocation emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            int packedOverlay,
            RenderType renderType,
            RenderType emissiveRenderType,
            ChaosShaderRenderPhase phase,
            Object poseCacheKey
    ) {
        return renderCapture(
                poseStack,
                animatable,
                geoModel,
                animationState,
                texture,
                emissiveTexture,
                model,
                packedLight,
                boneLightData,
                includedBones,
                emissiveBones,
                emissiveStrength,
                packedOverlay,
                renderType,
                emissiveRenderType,
                phase,
                poseCacheKey
        ) != null;
    }

    public static <T extends GeoAnimatable> ChaosGpuRenderCapture renderCapture(
            PoseStack poseStack,
            T animatable,
            GeoModel<T> geoModel,
            AnimationState<T> animationState,
            ResourceLocation texture,
            ResourceLocation emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            RenderType renderType,
            RenderType emissiveRenderType,
            ChaosShaderRenderPhase phase,
            Object poseCacheKey
    ) {
        return renderCapture(
                poseStack,
                animatable,
                geoModel,
                animationState,
                texture,
                emissiveTexture,
                model,
                packedLight,
                boneLightData,
                includedBones,
                emissiveBones,
                emissiveStrength,
                OverlayTexture.NO_OVERLAY,
                renderType,
                emissiveRenderType,
                phase,
                poseCacheKey
        );
    }

    public static <T extends GeoAnimatable> ChaosGpuRenderCapture renderCapture(
            PoseStack poseStack,
            T animatable,
            GeoModel<T> geoModel,
            AnimationState<T> animationState,
            ResourceLocation texture,
            ResourceLocation emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            int packedOverlay,
            RenderType renderType,
            RenderType emissiveRenderType,
            ChaosShaderRenderPhase phase,
            Object poseCacheKey
    ) {
        if (!ChaosGpuRenderRuntime.isShaderPackPipelineActive() || !ChaosGpuRenderRuntime.isGpuPathSupported(model)) {
            return null;
        }

        RenderType phasedRenderType = IrisCompatInternal.wrapRenderLayer(renderType, phase);
        RenderType phasedEmissiveRenderType = IrisCompatInternal.wrapRenderLayer(emissiveRenderType, phase);

        ChaosGpuGeoMesh baseMesh = ChaosGpuGeoMesh.getOrCreate(model, includedBones, shouldNormalizeAnimatedTextureUv(texture, includedBones));
        if (baseMesh.getInstancedVertexCount() <= 0) {
            return ChaosGpuRenderCapture.empty(includedBones);
        }

        ensureTransformFeedbackProgram();
        if (transformFeedbackPipeline == null || !ChaosGpuRenderRuntime.isGpuPathSupported()) {
            return null;
        }

        Object bonePoseData = geoModel.prepareGpuBonePoseData(animatable, poseMeshForAnimation(model, baseMesh, includedBones), animationState, poseCacheKey);
        if (!ChaosGpuWorldRenderDispatcher.enqueue(
                phasedRenderType,
                baseMesh,
                texture,
                null,
                poseStack.last().pose(),
                packedLight,
                boneLightData,
                bonePoseData,
                null,
                1.0f,
                packedOverlay,
                phase,
                1.0f
        )) {
            return null;
        }

        ChaosGpuRenderCapture capture = new ChaosGpuRenderCapture(baseMesh, bonePoseData, includedBones);

        if (emissiveTexture == null || emissiveBones == null || emissiveBones.isEmpty() || phasedEmissiveRenderType == null) {
            return capture;
        }

        ChaosGpuGeoMesh emissiveMesh = ChaosGpuGeoMesh.getOrCreate(model, emissiveBones, shouldNormalizeAnimatedTextureUv(emissiveTexture, emissiveBones));
        if (emissiveMesh.getInstancedVertexCount() <= 0) {
            return capture;
        }

        float scaledEmissiveStrength = Math.max(0.0f, emissiveStrength);
        if (scaledEmissiveStrength <= 0.0f) {
            return capture;
        }

        ChaosGpuWorldRenderDispatcher.enqueue(
                phasedEmissiveRenderType,
                emissiveMesh,
                emissiveTexture,
                null,
                poseStack.last().pose(),
                LightTexture.FULL_BRIGHT,
                null,
                bonePoseData,
                null,
                scaledEmissiveStrength,
                OverlayTexture.NO_OVERLAY,
                phase,
                scaledEmissiveStrength
        );
        return capture;
    }

    private static ChaosGpuGeoMesh poseMeshForAnimation(BakedGeoModel model, ChaosGpuGeoMesh renderMesh, Set<String> includedBones) {
        return includedBones == null ? renderMesh : ChaosGpuGeoMesh.getOrCreate(model);
    }

    private static boolean renderMeshPass(ChaosGpuGeoMesh mesh, Object bonePoseData, Matrix4f modelViewMatrix, int packedLight, int[] boneLightData, RenderType renderType) {
        float[] shaderColor = ChaosGpu.executor().hostGlobals().shaderColor();
        ChaosShaderRenderPhase phase = ChaosShaderRenderPhase.NONE;
        ShaderInstance shader = beginWorldQueuedBatch(renderType, phase);
        if (shader == null) {
            return false;
        }
        try {
            return renderMeshPass(
                    mesh,
                    bonePoseData,
                    modelViewMatrix,
                    packedLight,
                    boneLightData,
                    IrisCompatInternal.currentRenderedEntityId(),
                    IrisCompatInternal.currentRenderedBlockEntityId(),
                    IrisCompatInternal.currentRenderedItemId(),
                    renderType,
                    OverlayTexture.NO_OVERLAY,
                    shaderColor[0],
                    shaderColor[1],
                    shaderColor[2],
                    shaderColor[3],
                    shader,
                    IrisCompatInternal.isShadowPassActive(),
                    phase
            );
        } finally {
            endWorldQueuedBatch(renderType, shader);
        }
    }

    public static boolean renderPreparedMeshPass(
            PoseStack poseStack,
            ChaosGpuGeoMesh mesh,
            Object bonePoseData,
            int packedLight,
            int[] boneLightData,
            RenderType renderType,
            ChaosShaderRenderPhase phase
    ) {
        return renderPreparedMeshPass(poseStack, mesh, bonePoseData, packedLight, boneLightData, renderType, phase, 1.0f);
    }

    public static boolean renderPreparedMeshPass(
            PoseStack poseStack,
            ChaosGpuGeoMesh mesh,
            Object bonePoseData,
            int packedLight,
            int[] boneLightData,
            RenderType renderType,
            ChaosShaderRenderPhase phase,
            float colorScale
    ) {
        if (!ChaosGpuRenderRuntime.isShaderPackPipelineActive() || !ChaosGpuRenderRuntime.isGpuPathSupported()) {
            return false;
        }
        if (mesh == null || mesh.getInstancedVertexCount() <= 0) {
            return true;
        }

        ensureTransformFeedbackProgram();
        if (transformFeedbackPipeline == null) {
            return false;
        }

        return ChaosGpuWorldRenderDispatcher.enqueue(
                IrisCompatInternal.wrapRenderLayer(renderType, phase),
                mesh,
                null,
                null,
                poseStack.last().pose(),
                packedLight,
                boneLightData,
                bonePoseData,
                null,
                colorScale,
                phase,
                colorScale
        );
    }

    public static boolean renderWorldQueuedPass(
            ChaosGpuGeoMesh mesh,
            Object bonePoseData,
            Matrix4f modelViewMatrix,
            int packedLight,
            int[] boneLightData,
            int renderedEntityId,
            int renderedBlockEntityId,
            int renderedItemId,
            RenderType renderType,
            ChaosShaderRenderPhase phase,
            int packedOverlay,
            float shaderColorRed,
            float shaderColorGreen,
            float shaderColorBlue,
            float shaderColorAlpha,
            ShaderInstance shader
    ) {
        if (!ChaosGpuRenderRuntime.isShaderPackPipelineActive() || !ChaosGpuRenderRuntime.isGpuPathSupported()) {
            return false;
        }
        if (mesh == null || mesh.getInstancedVertexCount() <= 0) {
            return true;
        }

        ensureTransformFeedbackProgram();
        if (transformFeedbackPipeline == null || shader == null || renderType == null) {
            return false;
        }

        return renderMeshPass(
                mesh,
                bonePoseData,
                modelViewMatrix,
                packedLight,
                boneLightData,
                renderedEntityId,
                renderedBlockEntityId,
                renderedItemId,
                renderType,
                packedOverlay,
                shaderColorRed,
                shaderColorGreen,
                shaderColorBlue,
                shaderColorAlpha,
                shader,
                IrisCompatInternal.isShadowPassActive(),
                phase
        );
    }

    public static boolean renderWorldQueuedPass(
            ChaosGpuGeoMesh mesh,
            Object bonePoseData,
            Matrix4f modelViewMatrix,
            int packedLight,
            int[] boneLightData,
            int renderedEntityId,
            int renderedBlockEntityId,
            int renderedItemId,
            RenderType renderType,
            ChaosShaderRenderPhase phase,
            int packedOverlay,
            float shaderColorRed,
            float shaderColorGreen,
            float shaderColorBlue,
            float shaderColorAlpha,
            ShaderInstance shader,
            boolean shadowPass
    ) {
        if (!ChaosGpuRenderRuntime.isShaderPackPipelineActive() || !ChaosGpuRenderRuntime.isGpuPathSupported()) {
            return false;
        }
        if (mesh == null || mesh.getInstancedVertexCount() <= 0) {
            return true;
        }

        ensureTransformFeedbackProgram();
        if (transformFeedbackPipeline == null || shader == null || renderType == null) {
            return false;
        }

        return renderMeshPass(
                mesh,
                bonePoseData,
                modelViewMatrix,
                packedLight,
                boneLightData,
                renderedEntityId,
                renderedBlockEntityId,
                renderedItemId,
                renderType,
                packedOverlay,
                shaderColorRed,
                shaderColorGreen,
                shaderColorBlue,
                shaderColorAlpha,
                shader,
                shadowPass,
                phase
        );
    }

    public static @Nullable ShaderInstance beginWorldQueuedBatch(RenderType renderType, ChaosShaderRenderPhase phase) {
        if (!ChaosGpuRenderRuntime.isShaderPackPipelineActive() || !ChaosGpuRenderRuntime.isGpuPathSupported() || renderType == null) {
            return null;
        }

        renderType.setupRenderState();
//#if MC >= 1.21.1
        ShaderInstance shader = ChaosIrisShaderPackProgramCompiler.getShader(phase, renderType);
//#else
        //$$ ShaderInstance shader = ChaosShaderPackPrograms.getShader(phase, renderType);
//#endif
        if (shader == null) {
            shader = ChaosGpu.executor().hostGlobals().activeShader();
        }
        if (shader == null) {
            renderType.clearRenderState();
        }
        return shader;
    }

    public static void endWorldQueuedBatch(RenderType renderType, @Nullable ShaderInstance shader) {
        if (shader != null) {
            shader.clear();
        }
        if (renderType == null) {
            return;
        }

        renderType.clearRenderState();
    }

    private static boolean renderMeshPass(
            ChaosGpuGeoMesh mesh,
            Object bonePoseData,
            Matrix4f modelViewMatrix,
            int packedLight,
            int[] boneLightData,
            RenderType renderType,
            ChaosShaderRenderPhase phase) {
        float[] shaderColor = ChaosGpu.executor().hostGlobals().shaderColor();
        ShaderInstance shader = beginWorldQueuedBatch(renderType, phase);
        if (shader == null) {
            return false;
        }
        try {
            return renderMeshPass(
                    mesh,
                    bonePoseData,
                    modelViewMatrix,
                    packedLight,
                    boneLightData,
                    IrisCompatInternal.currentRenderedEntityId(),
                    IrisCompatInternal.currentRenderedBlockEntityId(),
                    IrisCompatInternal.currentRenderedItemId(),
                    renderType,
                    OverlayTexture.NO_OVERLAY,
                    shaderColor[0],
                    shaderColor[1],
                    shaderColor[2],
                    shaderColor[3],
                    shader,
                    IrisCompatInternal.isShadowPassActive(),
                    phase
            );
        } finally {
            endWorldQueuedBatch(renderType, shader);
        }
    }

    private static boolean renderMeshPass(
            ChaosGpuGeoMesh mesh,
            Object bonePoseData,
            Matrix4f modelViewMatrix,
            int packedLight,
            int[] boneLightData,
            int renderedEntityId,
            int renderedBlockEntityId,
            int renderedItemId,
            RenderType renderType,
            int packedOverlay,
            float shaderColorRed,
            float shaderColorGreen,
            float shaderColorBlue,
            float shaderColorAlpha,
            ShaderInstance shader,
            boolean shadowPass,
            ChaosShaderRenderPhase phase) {
        if (renderType == null) {
            return false;
        }

        Matrix4f worldRelMatrix = resolveWorldRelativeMatrix(modelViewMatrix);
        if (renderSkinnedMeshPass(
                mesh, bonePoseData, modelViewMatrix, worldRelMatrix, packedLight, boneLightData,
                renderedEntityId, renderedBlockEntityId, renderedItemId, renderType, phase, packedOverlay,
                shaderColorRed, shaderColorGreen, shaderColorBlue, shaderColorAlpha)) {
            return true;
        }

        ChaosGpuExecutor gpu = ChaosGpu.executor();
        gpu.captureHostState(DRAW_HOST_STATE, ChaosGpuHostState.VERTEX_INPUT);
        try {
            if (!(shadowPass
                    ? ChaosGpuBoneDataStorage.bindPoseForStandardShaders(mesh, bonePoseData)
                    : ChaosGpuBoneDataStorage.bindForStandardShaders(mesh, bonePoseData, EMPTY_EMISSIVE_MASK))) {
                return false;
            }
            if (gpu.failIfErrored("ChaosGpuShaderPackRenderer.renderMeshPass.bindForStandardShaders")) {
                return false;
            }

            TransformedMesh transformedMesh = acquireTransformedMesh(mesh, bonePoseData, worldRelMatrix, packedLight, boneLightData);
            if (transformedMesh == null) {
                return false;
            }

            RenderSystem.assertOnRenderThread();

            setupShader(shader, modelViewMatrix, shaderColorRed, shaderColorGreen, shaderColorBlue, shaderColorAlpha);
            if (gpu.failIfErrored("ChaosGpuShaderPackRenderer.renderMeshPass.setupShader")) {
                return false;
            }
            try (ChaosGpuRenderPass pass = gpu.beginRenderPass("ChaosGpuShaderPackRenderer.renderMeshPass")) {
                pass.setPipeline(hostPipeline(shader));
                if (gpu.failIfErrored("ChaosGpuShaderPackRenderer.renderMeshPass.forceUseShaderProgram")) {
                    return false;
                }
                shader.apply();
                if (gpu.failIfErrored("ChaosGpuShaderPackRenderer.renderMeshPass.shader.bind")) {
                    return false;
                }

                if (!transformedMesh.bind(pass, packedOverlay, renderedEntityId, renderedBlockEntityId, renderedItemId)) {
                    return false;
                }
                if (gpu.failIfErrored("ChaosGpuShaderPackRenderer.renderMeshPass.transformedMesh.bind")) {
                    return false;
                }

                pass.draw(ChaosGpuPrimitive.TRIANGLES, 0, transformedMesh.vertexCount());
                return !gpu.failIfErrored("ChaosGpuShaderPackRenderer.renderMeshPass.glDrawArrays");
            }
        } finally {
            gpu.restoreHostState(DRAW_HOST_STATE);
        }
    }

    public static boolean renderInstancedWorldQueuedBatch(
            ChaosGpuGeoMesh mesh,
            RenderType renderType,
            ChaosShaderRenderPhase phase,
            Object[] bonePoseData,
            Matrix4f[] modelViewMatrices,
            int[] packedLight,
            int[][] boneLightData,
            int[] packedOverlay,
            int[] renderedEntityIds,
            int[] renderedBlockEntityIds,
            int[] renderedItemIds,
            float[] shaderColor,
            int instanceCount) {
        if (instanceCount < 2
                || !ChaosGpuInstancedPoseBatchStorage.isSupported()
                || !ChaosGpuRenderRuntime.isInstancedWorldDrawSupported()) {
            return false;
        }

        ChaosGpuTexture boneIndexTexture = mesh.getBoneIndexTextureId();
        if (boneIndexTexture == null) {
            return false;
        }

//#if MC >= 1.21.1
        ShaderInstance shader = ChaosIrisShaderPackProgramCompiler.getShader(phase, renderType, true);
//#else
        //$$ ShaderInstance shader = ChaosShaderPackPrograms.getShader(phase, renderType, true);
//#endif
        if (shader == null) {
            return false;
        }

        SkinningUniforms uniforms = skinningUniforms(shader);
        if (!uniforms.supportsSkinning() || !uniforms.supportsInstancing()) {
            return false;
        }

        int[] poseBase = new int[instanceCount];
        if (!ChaosGpuInstancedPoseBatchStorage.buildLocalPoseBatch(mesh, bonePoseData, instanceCount, poseBase)) {
            return false;
        }

        BoneLightBatch boneLights = BoneLightBatch.of(boneLightData, instanceCount, mesh.getIndexedBones().size());
        float[] instanceMatrices = packWorldRelativeMatrices(modelViewMatrices, instanceCount);

        ChaosGpuInstanceDataStorage.InstanceTextures instanceTextures = ChaosGpuInstanceDataStorage.uploadForInstancedShaders(
                instanceCount,
                packedLight,
                poseBase,
                boneLights.boneLightData(),
                boneLights.boneLightCount(),
                boneLights.lightBase(),
                boneLights.lightBaseCount(),
                instanceMatrices
        );
        if (instanceTextures == null) {
            return false;
        }

        ChaosGpuExecutor gpu = ChaosGpu.executor();
        gpu.captureHostState(DRAW_HOST_STATE, ChaosGpuHostState.VERTEX_INPUT);
        try {
            InstancedSourceMesh instancedMesh = INSTANCED_SOURCE_MESH_CACHE.computeIfAbsent(mesh, InstancedSourceMesh::new);
            if (!instancedMesh.upload(packedOverlay, renderedEntityIds, renderedBlockEntityIds, renderedItemIds, instanceCount)) {
                return false;
            }
            if (ChaosGpuWorldLightVolumeStorage.shouldUseVolume(packedLight[0])) {
                ChaosGpuWorldLightVolumeStorage.ensureColorVolumeReady();
            }
            try (ChaosGpuRenderPass pass = gpu.beginRenderPass("ChaosGpuShaderPackRenderer.renderInstancedWorldQueuedBatch")) {
                try {
                    setupShader(shader, new Matrix4f(gpu.hostGlobals().modelViewMatrix()),
                            shaderColor[0], shaderColor[1], shaderColor[2], shaderColor[3]);
                    pass.setPipeline(hostPipeline(shader));
                    shader.apply();
                    if (gpu.failIfErrored("ChaosGpuShaderPackRenderer.renderInstancedWorldQueuedBatch.shader.bind")) {
                        return false;
                    }

                    pass.bind(BINDINGS.clear()
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_POSE, ChaosGpuInstancedPoseBatchStorage.getPoseTextureId())
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_INDEX, boneIndexTexture)
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_LIGHT, instanceTextures.boneLightTextureId())
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_INSTANCE_MATRIX, instanceTextures.instanceMatrixTextureId())
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_INSTANCE_POSE_BASE, instanceTextures.poseBaseTextureId())
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_INSTANCE_PACKED_LIGHT, instanceTextures.packedLightTextureId())
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_INSTANCE_LIGHT_BASE, instanceTextures.lightBaseTextureId()));

                    pass.uniformInt(uniforms.bonePoseSampler(), ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_POSE);
                    pass.uniformInt(uniforms.boneIndexSampler(), ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_INDEX);
                    pass.uniformInt(uniforms.boneDataResolved(), 0);
                    if (uniforms.poseBase() != -1) {
                        pass.uniformInt(uniforms.poseBase(), 0);
                    }
                    pass.uniformInt(uniforms.instanced(), 1);
                    pass.uniformInt(uniforms.instanceBase(), instanceTextures.instanceBase());
                    pass.uniformInt(uniforms.instanceMatrixSampler(), ChaosGpuLayout.UNIT_PACK_SKINNED_INSTANCE_MATRIX);
                    pass.uniformInt(uniforms.instancePoseBaseSampler(), ChaosGpuLayout.UNIT_PACK_SKINNED_INSTANCE_POSE_BASE);
                    pass.uniformInt(uniforms.instancePackedLightSampler(), ChaosGpuLayout.UNIT_PACK_SKINNED_INSTANCE_PACKED_LIGHT);
                    pass.uniformInt(uniforms.instanceLightBaseSampler(), ChaosGpuLayout.UNIT_PACK_SKINNED_INSTANCE_LIGHT_BASE);
                    pass.uniformMatrix4(uniforms.modelWorldRelMatrix(), new Matrix4f());
                    if (uniforms.boneLightSampler() != -1) {
                        pass.uniformInt(uniforms.boneLightSampler(), ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_LIGHT);
                    }
                    if (uniforms.useBoneLightSampler() != -1) {
                        pass.uniformInt(uniforms.useBoneLightSampler(), boneLights.complete() ? 1 : 0);
                    }
                    ChaosGpuWorldLightVolumeStorage.bindCurrentVolumeRaw(
                            pass,
                            packedLight[0],
                            uniforms.useWorldLightVolume(),
                            uniforms.lightVolumeBlockOrigin(),
                            uniforms.lightVolumeSize(),
                            uniforms.cameraWorldPos(),
                            uniforms.blockLightVolumeSampler(),
                            uniforms.skyLightVolumeSampler(),
                            ChaosGpuLayout.UNIT_PACK_SKINNED_BLOCK_LIGHT_VOLUME,
                            ChaosGpuLayout.UNIT_PACK_SKINNED_SKY_LIGHT_VOLUME
                    );
                    if (gpu.failIfErrored("ChaosGpuShaderPackRenderer.renderInstancedWorldQueuedBatch.uniforms")) {
                        return false;
                    }

                    instancedMesh.bind(pass);
                    pass.drawInstanced(ChaosGpuPrimitive.TRIANGLES, 0, mesh.getInstancedVertexCount(), instanceCount);
                    return !gpu.failIfErrored("ChaosGpuShaderPackRenderer.renderInstancedWorldQueuedBatch.glDrawArraysInstanced");
                } finally {
                    pass.uniformInt(uniforms.instanced(), 0);
                    pass.bind(BINDINGS.clear()
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_POSE, null)
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_INDEX, null)
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_LIGHT, null)
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_INSTANCE_MATRIX, null)
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_INSTANCE_POSE_BASE, null)
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_INSTANCE_PACKED_LIGHT, null)
                            .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_INSTANCE_LIGHT_BASE, null));
                    ChaosGpuWorldLightVolumeStorage.unbindSamplers(pass, ChaosGpuLayout.UNIT_PACK_SKINNED_BLOCK_LIGHT_VOLUME, ChaosGpuLayout.UNIT_PACK_SKINNED_SKY_LIGHT_VOLUME);
                }
            }
        } finally {
            gpu.restoreHostState(DRAW_HOST_STATE);
        }
    }

    private static float[] packWorldRelativeMatrices(Matrix4f[] modelViewMatrices, int instanceCount) {
        Matrix4f inverseView = new Matrix4f(ChaosGpu.executor().hostGlobals().modelViewMatrix()).invert();
        float[] matrices = new float[instanceCount * 16];
        Matrix4f worldRelative = new Matrix4f();
        for (int i = 0; i < instanceCount; i++) {
            inverseView.mul(modelViewMatrices[i], worldRelative).get(matrices, i * 16);
        }
        return matrices;
    }

    private static boolean renderSkinnedMeshPass(
            ChaosGpuGeoMesh mesh,
            Object bonePoseData,
            Matrix4f modelViewMatrix,
            Matrix4f worldRelMatrix,
            int packedLight,
            int[] boneLightData,
            int renderedEntityId,
            int renderedBlockEntityId,
            int renderedItemId,
            RenderType renderType,
            ChaosShaderRenderPhase phase,
            int packedOverlay,
            float shaderColorRed,
            float shaderColorGreen,
            float shaderColorBlue,
            float shaderColorAlpha) {
        ChaosGpuTexture boneIndexTexture = mesh.getBoneIndexTextureId();
        if (boneIndexTexture == null) {
            return false;
        }

//#if MC >= 1.21.1
        ShaderInstance shader = ChaosIrisShaderPackProgramCompiler.getShader(phase, renderType, true);
//#else
        //$$ ShaderInstance shader = ChaosShaderPackPrograms.getShader(phase, renderType, true);
//#endif
        if (shader == null) {
            return false;
        }

        SkinningUniforms uniforms = skinningUniforms(shader);
        if (!uniforms.supportsSkinning()) {
            return false;
        }

        boolean resolvedBoneBackend = ChaosGpuRenderRuntime.isResolvedBoneBackendActive();
        ChaosGpuTexture bonePoseTexture = resolvedBoneBackend
                ? ChaosGpuBoneResolveDispatcher.resolveAndBind(mesh, bonePoseData)
                : ChaosGpuAnimationPoseStorage.textureIdFor(bonePoseData);
        if (bonePoseTexture == null) {
            return false;
        }
        if (ChaosGpuWorldLightVolumeStorage.shouldUseVolume(packedLight)) {
            ChaosGpuWorldLightVolumeStorage.ensureColorVolumeReady();
        }

        ChaosGpuExecutor gpu = ChaosGpu.executor();
        gpu.captureHostState(DRAW_HOST_STATE, ChaosGpuHostState.VERTEX_INPUT);
        try (ChaosGpuRenderPass pass = gpu.beginRenderPass("ChaosGpuShaderPackRenderer.renderSkinnedMeshPass")) {
            try {
                setupShader(shader, modelViewMatrix, shaderColorRed, shaderColorGreen, shaderColorBlue, shaderColorAlpha);
                pass.setPipeline(hostPipeline(shader));
                shader.apply();
                if (gpu.failIfErrored("ChaosGpuShaderPackRenderer.renderSkinnedMeshPass.shader.bind")) {
                    return false;
                }

                pass.bind(BINDINGS.clear()
                        .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_POSE, bonePoseTexture)
                        .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_INDEX, boneIndexTexture));
                pass.uniformInt(uniforms.bonePoseSampler(), ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_POSE);
                pass.uniformInt(uniforms.boneIndexSampler(), ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_INDEX);
                pass.uniformInt(uniforms.boneDataResolved(), resolvedBoneBackend ? 1 : 0);
                if (uniforms.poseBase() != -1) {
                    pass.uniformInt(uniforms.poseBase(), resolvedBoneBackend
                            ? 0
                            : ChaosGpuAnimationPoseStorage.poseBaseFor(bonePoseData));
                }
                pass.uniformMatrix4(uniforms.modelWorldRelMatrix(), worldRelMatrix);

                if (uniforms.lightUv() != -1) {
                    pass.uniformInt2(uniforms.lightUv(), packedLight & 0xFFFF, packedLight >>> 16 & 0xFFFF);
                }
                if (uniforms.boneLightSampler() != -1) {
                    boolean useBoneLightSampler = ChaosGpuLightDataStorage.bindBoneLights(pass, boneLightData, ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_LIGHT);
                    pass.uniformInt(uniforms.boneLightSampler(), ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_LIGHT);
                    if (uniforms.useBoneLightSampler() != -1) {
                        pass.uniformInt(uniforms.useBoneLightSampler(), useBoneLightSampler ? 1 : 0);
                    }
                }
                ChaosGpuWorldLightVolumeStorage.bindCurrentVolumeRaw(
                        pass,
                        packedLight,
                        uniforms.useWorldLightVolume(),
                        uniforms.lightVolumeBlockOrigin(),
                        uniforms.lightVolumeSize(),
                        uniforms.cameraWorldPos(),
                        uniforms.blockLightVolumeSampler(),
                        uniforms.skyLightVolumeSampler(),
                        ChaosGpuLayout.UNIT_PACK_SKINNED_BLOCK_LIGHT_VOLUME,
                        ChaosGpuLayout.UNIT_PACK_SKINNED_SKY_LIGHT_VOLUME
                );
                if (gpu.failIfErrored("ChaosGpuShaderPackRenderer.renderSkinnedMeshPass.uniforms")) {
                    return false;
                }

                SourceMesh sourceMesh = SOURCE_MESH_CACHE.computeIfAbsent(mesh, SourceMesh::new);
                sourceMesh.bind(pass, packedLight, packedOverlay, renderedEntityId, renderedBlockEntityId, renderedItemId);
                pass.draw(ChaosGpuPrimitive.TRIANGLES, 0, mesh.getInstancedVertexCount());
                return !gpu.failIfErrored("ChaosGpuShaderPackRenderer.renderSkinnedMeshPass.glDrawArrays");
            } finally {
                pass.bind(BINDINGS.clear()
                        .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_POSE, null)
                        .textureBuffer(ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_INDEX, null));
                ChaosGpuLightDataStorage.unbindSampler(pass, ChaosGpuLayout.UNIT_PACK_SKINNED_BONE_LIGHT);
                ChaosGpuWorldLightVolumeStorage.unbindSamplers(pass, ChaosGpuLayout.UNIT_PACK_SKINNED_BLOCK_LIGHT_VOLUME, ChaosGpuLayout.UNIT_PACK_SKINNED_SKY_LIGHT_VOLUME);
                gpu.restoreHostState(DRAW_HOST_STATE);
            }
        }
    }

    private static SkinningUniforms skinningUniforms(ShaderInstance shader) {
        SkinningUniforms uniforms = SKINNING_UNIFORM_CACHE.get(shader.getId());
        if (uniforms == null) {
            uniforms = SkinningUniforms.of(hostPipeline(shader));
            SKINNING_UNIFORM_CACHE.put(shader.getId(), uniforms);
        }
        return uniforms;
    }

    private static ChaosGpuPipeline hostPipeline(ShaderInstance shader) {
        ChaosGpuPipeline pipeline = HOST_PIPELINE_CACHE.get(shader.getId());
        if (pipeline == null) {
            pipeline = ChaosGlInterop.wrapProgram(shader.getId(), shader.getName());
            HOST_PIPELINE_CACHE.put(shader.getId(), pipeline);
        }
        return pipeline;
    }

    private static @Nullable TransformedMesh acquireTransformedMesh(
            ChaosGpuGeoMesh mesh, Object bonePoseData, Matrix4f worldRelMatrix, int packedLight, int[] boneLightData) {
        TransformKey key = new TransformKey(bonePoseData, packedLight, boneLightData, worldRelMatrix);
        int frameId = ChaosBlockEntityRenderFrameClock.frameId();

        MeshTransformCache cache = TRANSFORMED_MESH_CACHE.computeIfAbsent(mesh, ignored -> new MeshTransformCache());
        TransformedMesh cached = cache.get(key, frameId);
        if (cached != null) {
            return cached;
        }

        TransformedMesh transformedMesh = cache.acquire(mesh, key, frameId);
        if (!runTransformFeedback(mesh, transformedMesh, bonePoseData, worldRelMatrix, packedLight, boneLightData)) {
            cache.discard(key);
            return null;
        }

        return transformedMesh;
    }

    private static Matrix4f resolveWorldRelativeMatrix(Matrix4f modelViewMatrix) {
        return new Matrix4f(ChaosGpu.executor().hostGlobals().modelViewMatrix()).invert().mul(modelViewMatrix);
    }

    private static boolean runTransformFeedback(ChaosGpuGeoMesh mesh, TransformedMesh transformedMesh, Object bonePoseData, Matrix4f worldRelMatrix, int packedLight, int[] boneLightData) {
        if (ChaosGpuWorldLightVolumeStorage.shouldUseVolume(packedLight)) {
            ChaosGpuWorldLightVolumeStorage.ensureColorVolumeReady();
        }
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        gpu.captureHostState(FEEDBACK_HOST_STATE, ChaosGpuHostState.PIPELINE | ChaosGpuHostState.VERTEX_INPUT);
        try (ChaosGpuRenderPass pass = gpu.beginRenderPass("ChaosGpuShaderPackRenderer.runTransformFeedback")) {
            pass.setPipeline(transformFeedbackPipeline);
            if (gpu.failIfErrored("ChaosGpuShaderPackRenderer.runTransformFeedback.glUseProgram")) {
                return false;
            }

            try {
                if (bonePoseSamplerUniformLocation != -1) {
                    pass.uniformInt(bonePoseSamplerUniformLocation, ChaosGpuLayout.UNIT_BONE_POSES);
                }
                if (boneLightSamplerUniformLocation != -1) {
                    pass.uniformInt(boneLightSamplerUniformLocation, ChaosGpuLayout.UNIT_BONE_LIGHT);
                }
                if (lightUniformLocation != -1) {
                    pass.uniformInt2(lightUniformLocation, packedLight & 0xFFFF, packedLight >>> 16 & 0xFFFF);
                }
                boolean useBoneLightSampler = ChaosGpuLightDataStorage.bindBoneLights(pass, boneLightData);
                if (useBoneLightSamplerUniformLocation != -1) {
                    pass.uniformInt(useBoneLightSamplerUniformLocation, useBoneLightSampler ? 1 : 0);
                }
                boolean resolvedBoneBackend = ChaosGpuRenderRuntime.isResolvedBoneBackendActive();
                if (boneDataResolvedUniformLocation != -1) {
                    pass.uniformInt(boneDataResolvedUniformLocation, resolvedBoneBackend ? 1 : 0);
                }
                if (bonePoseBaseUniformLocation != -1) {
                    pass.uniformInt(bonePoseBaseUniformLocation, resolvedBoneBackend
                            ? 0
                            : ChaosGpuAnimationPoseStorage.poseBaseFor(bonePoseData));
                }
                if (modelWorldRelUniformLocation != -1) {
                    pass.uniformMatrix4(modelWorldRelUniformLocation, worldRelMatrix);
                }
                if (useWorldLightVolumeUniformLocation != -1) {
                    ChaosGpuWorldLightVolumeStorage.bindCurrentVolumeRaw(
                            pass,
                            packedLight,
                            useWorldLightVolumeUniformLocation,
                            lightVolumeBlockOriginUniformLocation,
                            lightVolumeSizeUniformLocation,
                            cameraWorldPosUniformLocation,
                            blockLightVolumeSamplerUniformLocation,
                            skyLightVolumeSamplerUniformLocation
                    );
                }
                if (gpu.failIfErrored("ChaosGpuShaderPackRenderer.runTransformFeedback.uniforms")) {
                    return false;
                }

                pass.rasterizerDiscard(true);
                pass.bind(BINDINGS.clear().feedback(0, transformedMesh.vertexBuffer()));
                mesh.bindInstancedGeometry(pass);
                pass.beginFeedback(ChaosGpuPrimitive.TRIANGLES);
                pass.draw(ChaosGpuPrimitive.TRIANGLES, 0, mesh.getInstancedVertexCount());
                pass.endFeedback();
                return !gpu.failIfErrored("ChaosGpuShaderPackRenderer.runTransformFeedback.draw");
            } finally {
                pass.bind(BINDINGS.clear().feedback(0, null));
                pass.rasterizerDiscard(false);
                ChaosGpuBoneDataStorage.unbindSamplers(pass);
                ChaosGpuLightDataStorage.unbindSampler(pass);
                ChaosGpuWorldLightVolumeStorage.unbindSamplers(pass);
                gpu.restoreHostState(FEEDBACK_HOST_STATE);
                resetActiveShaderBindingState();
            }
        }
    }

    private static void resetActiveShaderBindingState() {
        ShaderInstance shader = ChaosGpu.executor().hostGlobals().activeShader();
        if (shader != null) {
            shader.clear();
        }
    }

    private static void setupShader(
            ShaderInstance shader,
            Matrix4f modelViewMatrix,
            float shaderColorRed,
            float shaderColorGreen,
            float shaderColorBlue,
            float shaderColorAlpha
    ) {
        ChaosGpuHostGlobals host = ChaosGpu.executor().hostGlobals();
        for (int i = 0; i < ChaosGpuLayout.HOST_SAMPLER_COUNT; i++) {
            shader.setSampler("Sampler" + i, ChaosGlInterop.id(host.shaderTexture(i)));
        }

        if (shader.MODEL_VIEW_MATRIX != null) {
            shader.MODEL_VIEW_MATRIX.set(modelViewMatrix);
        }
        if (shader.PROJECTION_MATRIX != null) {
            shader.PROJECTION_MATRIX.set(PROJECTION_MATRIX_SCRATCH.set(host.projectionMatrix()));
        }
        ChaosViewRotation.apply(shader);
        if (shader.TEXTURE_MATRIX != null) {
            shader.TEXTURE_MATRIX.set(TEXTURE_MATRIX_SCRATCH.set(host.textureMatrix()));
        }
        if (shader.COLOR_MODULATOR != null) {
            shader.COLOR_MODULATOR.set(shaderColorRed, shaderColorGreen, shaderColorBlue, shaderColorAlpha);
        }
        RenderSystem.setupShaderLights(shader);
        if (shader.FOG_START != null) {
            shader.FOG_START.set(host.fogStart());
        }
        if (shader.FOG_END != null) {
            shader.FOG_END.set(host.fogEnd());
        }
        if (shader.FOG_COLOR != null) {
            shader.FOG_COLOR.set(host.fogColor());
        }
        if (shader.FOG_SHAPE != null) {
            shader.FOG_SHAPE.set(host.fogShape());
        }
        if (shader.SCREEN_SIZE != null) {
            Minecraft client = Minecraft.getInstance();
            shader.SCREEN_SIZE.set(client.getWindow().getWidth(), client.getWindow().getHeight());
        }
        if (shader.GAME_TIME != null) {
            shader.GAME_TIME.set(host.gameTime());
        }
        if (shader.LINE_WIDTH != null) {
            shader.LINE_WIDTH.set(host.lineWidth());
        }
        if (shader.CHUNK_OFFSET != null) {
            shader.CHUNK_OFFSET.set(0.0f, 0.0f, 0.0f);
        }
    }

    private static void ensureTransformFeedbackProgram() {
        if (transformFeedbackPipeline != null) {
            return;
        }

        ChaosGpuPipeline pipeline = ChaosGpu.executor().createPipeline(ChaosGpuPipelineDescriptor.draw(
                        "ChaosGpuShaderPackRenderer.transformFeedback",
                        ChaosGpuShaderSource.resource(transformFeedbackVertexShader()),
                        ChaosGpuShaderSource.resource(TRANSFORM_FEEDBACK_FRAGMENT_SHADER))
                .attribute("Position", 0)
                .attribute("Color", 1)
                .attribute("UV0", 2)
                .attribute("BoneIndex", 3)
                .attribute("Normal", 4)
                .attribute("MidUV", 5)
                .attribute("Tangent", 6)
                .feedback("TfPosition", "TfUV2Packed", "TfNormalPacked", "TfTangentPacked"));

        transformFeedbackPipeline = pipeline;
        bonePoseSamplerUniformLocation = pipeline.uniform("BonePoseSampler");
        boneLightSamplerUniformLocation = pipeline.uniform("BoneLightSampler");
        lightUniformLocation = pipeline.uniform("LightUV");
        useBoneLightSamplerUniformLocation = pipeline.uniform("UseBoneLightSampler");
        boneDataResolvedUniformLocation = pipeline.uniform("BoneDataResolved");
        bonePoseBaseUniformLocation = pipeline.uniform("BonePoseBase");
        modelWorldRelUniformLocation = pipeline.uniform("ModelWorldRelMat");
        useWorldLightVolumeUniformLocation = pipeline.uniform("UseWorldLightVolume");
        cameraWorldPosUniformLocation = pipeline.uniform("CameraWorldPos");
        lightVolumeBlockOriginUniformLocation = pipeline.uniform("LightVolumeBlockOrigin");
        lightVolumeSizeUniformLocation = pipeline.uniform("LightVolumeSize");
        blockLightVolumeSamplerUniformLocation = pipeline.uniform("BlockLightVolumeSampler");
        skyLightVolumeSamplerUniformLocation = pipeline.uniform("SkyLightVolumeSampler");
    }

    private static String transformFeedbackVertexShader() {
        if (!ChaosGpuDriverInfo.isAmdAtiRadeon()) {
            return TRANSFORM_FEEDBACK_VERTEX_SHADER;
        }

        ChaosAmdRenderingSafetyMode mode = ChaosLibClientConfig.rendering().amdRenderingSafetyMode;
        return switch (mode) {
            case FORCE_DEFAULT -> TRANSFORM_FEEDBACK_VERTEX_SHADER;
            case AUTO, FORCE_AMD_SAFE -> AMD_TRANSFORM_FEEDBACK_VERTEX_SHADER;
        };
    }

    private record SkinningUniforms(
            int bonePoseSampler,
            int boneIndexSampler,
            int boneDataResolved,
            int modelWorldRelMatrix,
            int boneLightSampler,
            int useBoneLightSampler,
            int lightUv,
            int useWorldLightVolume,
            int lightVolumeBlockOrigin,
            int lightVolumeSize,
            int cameraWorldPos,
            int blockLightVolumeSampler,
            int skyLightVolumeSampler,
            int poseBase,
            int instanced,
            int instanceMatrixSampler,
            int instancePoseBaseSampler,
            int instancePackedLightSampler,
            int instanceLightBaseSampler,
            int instanceBase
    ) {
        private static SkinningUniforms of(ChaosGpuPipeline pipeline) {
            return new SkinningUniforms(
                    pipeline.uniform("chaos_BonePoseSampler"),
                    pipeline.uniform("chaos_BoneIndexSampler"),
                    pipeline.uniform("chaos_BoneDataResolved"),
                    pipeline.uniform("chaos_ModelWorldRelMat"),
                    pipeline.uniform("chaos_BoneLightSampler"),
                    pipeline.uniform("chaos_UseBoneLightSampler"),
                    pipeline.uniform("chaos_LightUV"),
                    pipeline.uniform("chaos_UseWorldLightVolume"),
                    pipeline.uniform("chaos_LightVolumeBlockOrigin"),
                    pipeline.uniform("chaos_LightVolumeSize"),
                    pipeline.uniform("chaos_CameraWorldPos"),
                    pipeline.uniform("chaos_BlockLightVolumeSampler"),
                    pipeline.uniform("chaos_SkyLightVolumeSampler"),
                    pipeline.uniform("chaos_PoseBase"),
                    pipeline.uniform("chaos_Instanced"),
                    pipeline.uniform("chaos_InstanceMatrixSampler"),
                    pipeline.uniform("chaos_InstancePoseBaseSampler"),
                    pipeline.uniform("chaos_InstancePackedLightSampler"),
                    pipeline.uniform("chaos_InstanceLightBaseSampler"),
                    pipeline.uniform("chaos_InstanceBase")
            );
        }

        private boolean supportsSkinning() {
            return this.bonePoseSampler != -1
                    && this.boneIndexSampler != -1
                    && this.boneDataResolved != -1
                    && this.modelWorldRelMatrix != -1;
        }

        private boolean supportsInstancing() {
            return this.instanced != -1
                    && this.instanceMatrixSampler != -1
                    && this.instancePoseBaseSampler != -1;
        }
    }

    private record BoneLightBatch(int[] boneLightData, int boneLightCount, int[] lightBase, int lightBaseCount, boolean complete) {
        private static BoneLightBatch of(int[][] boneLightData, int instanceCount, int boneCount) {
            for (int i = 0; i < instanceCount; i++) {
                if (boneLightData[i] == null || boneLightData[i].length < boneCount) {
                    return new BoneLightBatch(EMPTY_BONE_LIGHT_DATA, 1, EMPTY_BONE_LIGHT_DATA, 1, false);
                }
            }

            int[] batched = new int[instanceCount * boneCount];
            int[] lightBase = new int[instanceCount];
            for (int i = 0; i < instanceCount; i++) {
                lightBase[i] = i * boneCount;
                System.arraycopy(boneLightData[i], 0, batched, i * boneCount, boneCount);
            }
            return new BoneLightBatch(batched, batched.length, lightBase, instanceCount, true);
        }
    }

    private static final class InstancedSourceMesh implements AutoCloseable {
        private static final int INSTANCE_STRIDE = 5 * Integer.BYTES;
        private final ChaosGpuBuffer instanceBuffer;
        private final ChaosGpuVertexInput vertexInput;

        private InstancedSourceMesh(ChaosGpuGeoMesh mesh) {
            ChaosGpuExecutor gpu = ChaosGpu.executor();
            this.instanceBuffer = gpu.createBuffer("ChaosGpuShaderPackRenderer.instancedSourceMesh.instances", 0L, ChaosGpuBufferUsage.DYNAMIC);
            this.vertexInput = gpu.createVertexInput(sourceAttributes(ChaosGpuVertexInputDescriptor.create("ChaosGpuShaderPackRenderer.instancedSourceMesh"), mesh)
                    .integers(ChaosGpuLayout.ATTRIBUTE_PACK_OVERLAY, this.instanceBuffer, 2, ChaosGpuAttributeType.SHORT, INSTANCE_STRIDE, 0L)
                    .instanced(1)
                    .integers(ChaosGpuLayout.ATTRIBUTE_PACK_ENTITY_ID, this.instanceBuffer, 3, ChaosGpuAttributeType.SIGNED_INT, INSTANCE_STRIDE, 2L * Integer.BYTES)
                    .instanced(1));
        }

        private boolean upload(int[] packedOverlay, int[] entityIds, int[] blockEntityIds, int[] itemIds, int instanceCount) {
            IntBuffer instanceData = MemoryUtil.memAllocInt(instanceCount * 5);
            try {
                for (int i = 0; i < instanceCount; i++) {
                    instanceData.put(packedOverlay[i] & 0xFFFF | (packedOverlay[i] >>> 16 & 0xFFFF) << 16);
                    instanceData.put(0);
                    instanceData.put(entityIds[i]);
                    instanceData.put(blockEntityIds[i]);
                    instanceData.put(itemIds[i]);
                }
                instanceData.flip();

                ChaosGpuExecutor gpu = ChaosGpu.executor();
                if (!gpu.resizeBuffer(this.instanceBuffer, (long) instanceData.remaining() * Integer.BYTES, 0L)) {
                    return false;
                }
                gpu.writeBuffer(this.instanceBuffer, 0L, instanceData);
                return !gpu.failIfErrored("ChaosGpuShaderPackRenderer.instancedSourceMesh.upload");
            } finally {
                MemoryUtil.memFree(instanceData);
            }
        }

        private void bind(ChaosGpuRenderPass pass) {
            pass.setVertexInput(this.vertexInput);
        }

        @Override
        public void close() {
            this.vertexInput.close();
            this.instanceBuffer.close();
        }
    }

    private static final class SourceMesh implements AutoCloseable {
        private final ChaosGpuVertexInput vertexInput;

        private SourceMesh(ChaosGpuGeoMesh mesh) {
            this.vertexInput = ChaosGpu.executor().createVertexInput(
                    sourceAttributes(ChaosGpuVertexInputDescriptor.create("ChaosGpuShaderPackRenderer.sourceMesh"), mesh));
        }

        private void bind(ChaosGpuRenderPass pass, int packedLight, int packedOverlay, int renderedEntityId, int renderedBlockEntityId, int renderedItemId) {
            pass.setVertexInput(this.vertexInput);
            pass.constantIntegerAttribute(3, packedOverlay & 0xFFFF, packedOverlay >>> 16 & 0xFFFF);
            pass.constantIntegerAttribute(4, packedLight & 0xFFFF, packedLight >>> 16 & 0xFFFF);
            pass.constantIntegerAttribute(11, renderedEntityId, renderedBlockEntityId, renderedItemId);
        }

        @Override
        public void close() {
            this.vertexInput.close();
        }
    }

    private static final class MeshTransformCache implements AutoCloseable {
        private final Map<TransformKey, Entry> entries = new HashMap<>();
        private final ArrayDeque<TransformKey> order = new ArrayDeque<>();

        private @Nullable TransformedMesh get(TransformKey key, int frameId) {
            Entry entry = this.entries.get(key);
            if (entry == null) {
                return null;
            }

            entry.lastUsedFrame = frameId;
            this.order.remove(key);
            this.order.addLast(key);
            return entry.transformedMesh;
        }

        private TransformedMesh acquire(ChaosGpuGeoMesh mesh, TransformKey key, int frameId) {
            TransformedMesh reused = this.entries.size() < MAX_TRANSFORMED_MESHES_PER_MESH
                    ? null
                    : this.evictIdle(frameId);
            TransformedMesh transformedMesh = reused != null ? reused : new TransformedMesh(mesh);

            this.entries.put(key, new Entry(transformedMesh, frameId));
            this.order.addLast(key);
            return transformedMesh;
        }

        private void discard(TransformKey key) {
            Entry entry = this.entries.remove(key);
            if (entry != null) {
                this.order.remove(key);
                entry.transformedMesh.close();
            }
        }

        private @Nullable TransformedMesh evictIdle(int frameId) {
            for (Iterator<TransformKey> iterator = this.order.iterator(); iterator.hasNext(); ) {
                TransformKey candidateKey = iterator.next();
                Entry candidate = this.entries.get(candidateKey);
                if (candidate == null) {
                    iterator.remove();
                    continue;
                }
                if (candidate.lastUsedFrame == frameId) {
                    continue;
                }

                iterator.remove();
                this.entries.remove(candidateKey);
                return candidate.transformedMesh;
            }

            return null;
        }

        @Override
        public void close() {
            for (Entry entry : this.entries.values()) {
                entry.transformedMesh.close();
            }
            this.entries.clear();
            this.order.clear();
        }

        private static final class Entry {
            private final TransformedMesh transformedMesh;
            private int lastUsedFrame;

            private Entry(TransformedMesh transformedMesh, int lastUsedFrame) {
                this.transformedMesh = transformedMesh;
                this.lastUsedFrame = lastUsedFrame;
            }
        }
    }

    private static final class TransformKey {
        private final Object poseHandle;
        private final float @Nullable [] poseValues;
        private final int packedLight;
        private final int @Nullable [] boneLightData;
        private final float[] worldRelMatrix;
        private final int hash;

        private TransformKey(Object bonePoseData, int packedLight, int @Nullable [] boneLightData, Matrix4f worldRelMatrix) {
            this.poseHandle = bonePoseData;
            this.poseValues = bonePoseData instanceof float[] values ? values.clone() : null;
            this.packedLight = packedLight;
            this.boneLightData = boneLightData == null ? null : boneLightData.clone();
            this.worldRelMatrix = worldRelMatrix.get(new float[16]);
            this.hash = Objects.hash(
                    this.poseValues != null ? Arrays.hashCode(this.poseValues) : System.identityHashCode(this.poseHandle),
                    this.packedLight,
                    Arrays.hashCode(this.boneLightData),
                    Arrays.hashCode(this.worldRelMatrix)
            );
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof TransformKey key) || this.hash != key.hash) {
                return false;
            }

            boolean samePose = this.poseValues != null
                    ? Arrays.equals(this.poseValues, key.poseValues)
                    : this.poseHandle == key.poseHandle;
            return samePose
                    && this.packedLight == key.packedLight
                    && Arrays.equals(this.boneLightData, key.boneLightData)
                    && Arrays.equals(this.worldRelMatrix, key.worldRelMatrix);
        }

        @Override
        public int hashCode() {
            return this.hash;
        }
    }

    private static final class TransformedMesh implements AutoCloseable {
        private final ChaosGpuBuffer vertexBuffer;
        private final ChaosGpuVertexInput vertexInput;
        private final int vertexCount;

        private TransformedMesh(ChaosGpuGeoMesh mesh) {
            this.vertexCount = mesh.getInstancedVertexCount();
            ChaosGpuExecutor gpu = ChaosGpu.executor();
            this.vertexBuffer = gpu.createBuffer("ChaosGpuShaderPackRenderer.transformedMesh",
                    (long) this.vertexCount * ChaosGpuLayout.TRANSFORMED_VERTEX_STRIDE, ChaosGpuBufferUsage.DYNAMIC);
            ChaosGpuBuffer sourceBuffer = mesh.getVertexBufferId();
            this.vertexInput = gpu.createVertexInput(ChaosGpuVertexInputDescriptor.create("ChaosGpuShaderPackRenderer.transformedMesh")
                    .floats(0, this.vertexBuffer, 3, ChaosGpuAttributeType.FLOAT, ChaosGpuLayout.TRANSFORMED_VERTEX_STRIDE, ChaosGpuLayout.TRANSFORMED_VERTEX_POSITION_OFFSET)
                    .integers(4, this.vertexBuffer, 2, ChaosGpuAttributeType.SHORT, ChaosGpuLayout.TRANSFORMED_VERTEX_STRIDE, ChaosGpuLayout.TRANSFORMED_VERTEX_UV2_OFFSET)
                    .normalized(5, this.vertexBuffer, 4, ChaosGpuAttributeType.BYTE, ChaosGpuLayout.TRANSFORMED_VERTEX_STRIDE, ChaosGpuLayout.TRANSFORMED_VERTEX_NORMAL_OFFSET)
                    .normalized(13, this.vertexBuffer, 4, ChaosGpuAttributeType.BYTE, ChaosGpuLayout.TRANSFORMED_VERTEX_STRIDE, ChaosGpuLayout.TRANSFORMED_VERTEX_TANGENT_OFFSET)
                    .normalized(1, sourceBuffer, 4, ChaosGpuAttributeType.UNSIGNED_BYTE, ChaosGpuLayout.MESH_VERTEX_STRIDE, ChaosGpuLayout.MESH_VERTEX_COLOR_OFFSET)
                    .floats(2, sourceBuffer, 2, ChaosGpuAttributeType.FLOAT, ChaosGpuLayout.MESH_VERTEX_STRIDE, ChaosGpuLayout.MESH_VERTEX_UV0_OFFSET)
                    .floats(12, sourceBuffer, 2, ChaosGpuAttributeType.FLOAT, ChaosGpuLayout.MESH_VERTEX_STRIDE, ChaosGpuLayout.MESH_VERTEX_MID_TEX_COORD_OFFSET));
        }

        private ChaosGpuBuffer vertexBuffer() {
            return this.vertexBuffer;
        }

        private int vertexCount() {
            return this.vertexCount;
        }

        private boolean bind(ChaosGpuRenderPass pass, int packedOverlay, int renderedEntityId, int renderedBlockEntityId, int renderedItemId) {
            pass.setVertexInput(this.vertexInput);
            pass.constantIntegerAttribute(3, packedOverlay & 0xFFFF, packedOverlay >>> 16 & 0xFFFF);
            pass.constantIntegerAttribute(11, renderedEntityId, renderedBlockEntityId, renderedItemId);
            return true;
        }

        @Override
        public void close() {
            this.vertexInput.close();
            this.vertexBuffer.close();
        }
    }

    private static ChaosGpuVertexInputDescriptor sourceAttributes(ChaosGpuVertexInputDescriptor descriptor, ChaosGpuGeoMesh mesh) {
        ChaosGpuBuffer vertexBuffer = mesh.getVertexBufferId();
        int stride = mesh.getVertexStride();
        return descriptor
                .floats(0, vertexBuffer, 3, ChaosGpuAttributeType.FLOAT, stride, ChaosGpuLayout.MESH_VERTEX_POSITION_OFFSET)
                .normalized(1, vertexBuffer, 4, ChaosGpuAttributeType.UNSIGNED_BYTE, stride, ChaosGpuLayout.MESH_VERTEX_COLOR_OFFSET)
                .floats(2, vertexBuffer, 2, ChaosGpuAttributeType.FLOAT, stride, ChaosGpuLayout.MESH_VERTEX_UV0_OFFSET)
                .normalized(5, vertexBuffer, 4, ChaosGpuAttributeType.BYTE, stride, ChaosGpuLayout.MESH_VERTEX_NORMAL_OFFSET)
                .floats(12, vertexBuffer, 2, ChaosGpuAttributeType.FLOAT, stride, ChaosGpuLayout.MESH_VERTEX_MID_TEX_COORD_OFFSET)
                .normalized(13, vertexBuffer, 4, ChaosGpuAttributeType.BYTE, stride, ChaosGpuLayout.MESH_VERTEX_TANGENT_OFFSET);
    }

    private static boolean shouldNormalizeAnimatedTextureUv(ResourceLocation texture, Set<String> includedBones) {
        return includedBones != null && !includedBones.isEmpty() && AnimatedTextureSupport.requiresUvNormalization(texture);
    }
}
