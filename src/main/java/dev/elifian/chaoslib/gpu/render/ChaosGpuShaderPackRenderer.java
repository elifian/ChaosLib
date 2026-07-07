package dev.elifian.chaoslib.gpu.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.api.animation.AnimationState;
import dev.elifian.chaoslib.api.model.GeoModel;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.client.texture.AnimatedTextureSupport;
import dev.elifian.chaoslib.compat.oculus.ChaosIrisShaderPackProgramCompiler;
import dev.elifian.chaoslib.compat.oculus.OculusCompat;
import dev.elifian.chaoslib.config.ChaosAmdRenderingSafetyMode;
import dev.elifian.chaoslib.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.gpu.backend.*;
import dev.elifian.chaoslib.gpu.debug.ChaosGlDebug;
import dev.elifian.chaoslib.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.gpu.shader.ChaosGpuShaderSources;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

@OnlyIn(Dist.CLIENT)
public final class ChaosGpuShaderPackRenderer {
    private static final Object REST_POSE_CPU_CACHE_KEY = new Object();
    private static final float[] EMPTY_EMISSIVE_MASK = new float[]{0.0f};
    private static final int FLOAT_BYTES = Float.BYTES;
    private static final int SOURCE_COLOR_OFFSET = 3 * FLOAT_BYTES;
    private static final int SOURCE_UV0_OFFSET = SOURCE_COLOR_OFFSET + Integer.BYTES;
    private static final int SOURCE_BONE_INDEX_OFFSET = SOURCE_UV0_OFFSET + 2 * FLOAT_BYTES;
    private static final int SOURCE_NORMAL_OFFSET = SOURCE_BONE_INDEX_OFFSET + Integer.BYTES;
    private static final int SOURCE_MID_TEX_COORD_OFFSET = SOURCE_NORMAL_OFFSET + Integer.BYTES;
    private static final int SOURCE_VERTEX_STRIDE = SOURCE_MID_TEX_COORD_OFFSET + 2 * FLOAT_BYTES + Integer.BYTES;
    private static final int TRANSFORMED_POSITION_OFFSET = 0;
    private static final int TRANSFORMED_UV2_OFFSET = TRANSFORMED_POSITION_OFFSET + 3 * FLOAT_BYTES;
    private static final int TRANSFORMED_NORMAL_OFFSET = TRANSFORMED_UV2_OFFSET + Integer.BYTES;
    private static final int TRANSFORMED_TANGENT_OFFSET = TRANSFORMED_NORMAL_OFFSET + Integer.BYTES;
    private static final int TRANSFORMED_VERTEX_STRIDE = TRANSFORMED_TANGENT_OFFSET + Integer.BYTES;
    private static final String TRANSFORM_FEEDBACK_VERTEX_SHADER = ChaosGpuShaderSources.load("assets/chaoslib/shaders/internal/transform_feedback/shaderpack/default.vsh");
    private static final String AMD_TRANSFORM_FEEDBACK_VERTEX_SHADER = ChaosGpuShaderSources.load("assets/chaoslib/shaders/internal/transform_feedback/shaderpack/amd.vsh");
    private static final String TRANSFORM_FEEDBACK_FRAGMENT_SHADER = ChaosGpuShaderSources.load("assets/chaoslib/shaders/internal/transform_feedback/passthrough_150.fsh");
    private static final Map<ChaosGpuGeoMesh, TransformedMesh> TRANSFORMED_MESH_CACHE = Collections.synchronizedMap(new IdentityHashMap<>());
    private static final ThreadLocal<float[]> MATRIX4_UNIFORM = ThreadLocal.withInitial(() -> new float[16]);
    private static final ThreadLocal<float[]> MATRIX3_UNIFORM = ThreadLocal.withInitial(() -> new float[9]);
    private static int transformFeedbackProgram = -1;
    private static int bonePoseSamplerUniformLocation = -1;
    private static int boneLightSamplerUniformLocation = -1;
    private static int lightUniformLocation = -1;
    private static int useBoneLightSamplerUniformLocation = -1;
    private static int boneDataResolvedUniformLocation = -1;
    private static int modelViewUniformLocation = -1;
    private static int inverseViewRotationUniformLocation = -1;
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
            for (TransformedMesh mesh : TRANSFORMED_MESH_CACHE.values()) {
                mesh.close();
            }
            TRANSFORMED_MESH_CACHE.clear();
        }

        if (transformFeedbackProgram != -1) {
            GL20.glDeleteProgram(transformFeedbackProgram);
            ChaosGlDebug.check("ChaosGpuShaderPackRenderer.invalidateAll.glDeleteProgram");
            transformFeedbackProgram = -1;
            bonePoseSamplerUniformLocation = -1;
            boneLightSamplerUniformLocation = -1;
            lightUniformLocation = -1;
            useBoneLightSamplerUniformLocation = -1;
            boneDataResolvedUniformLocation = -1;
            modelViewUniformLocation = -1;
            inverseViewRotationUniformLocation = -1;
            useWorldLightVolumeUniformLocation = -1;
            cameraWorldPosUniformLocation = -1;
            lightVolumeBlockOriginUniformLocation = -1;
            lightVolumeSizeUniformLocation = -1;
            blockLightVolumeSamplerUniformLocation = -1;
            skyLightVolumeSamplerUniformLocation = -1;
        }

        ChaosIrisShaderPackProgramCompiler.invalidateAll();
    }

    public static <T extends GeoAnimatable> boolean render(
            MatrixStack poseStack,
            T animatable,
            GeoModel<T> geoModel,
            AnimationState<T> animationState,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            RenderLayer renderType,
            RenderLayer emissiveRenderType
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
                OverlayTexture.DEFAULT_UV,
                renderType,
                emissiveRenderType,
                ChaosShaderRenderPhase.NONE,
                animatable.getPoseKey()
        );
    }

    public static <T extends GeoAnimatable> boolean render(
            MatrixStack poseStack,
            T animatable,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            RenderLayer renderType,
            RenderLayer emissiveRenderType,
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
                OverlayTexture.DEFAULT_UV,
                renderType,
                emissiveRenderType,
                phase,
                poseCacheKey
        );
    }

    public static <T extends GeoAnimatable> boolean render(
            MatrixStack poseStack,
            T animatable,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            int packedOverlay,
            RenderLayer renderType,
            RenderLayer emissiveRenderType,
            ChaosShaderRenderPhase phase,
            Object poseCacheKey
    ) {
        if (!ChaosGpuRenderRuntime.isShaderPackPipelineActive() || !ChaosGpuRenderRuntime.isGpuPathSupported(model)) {
            return false;
        }

        RenderLayer phasedRenderType = OculusCompat.wrapRenderLayer(renderType, phase);
        RenderLayer phasedEmissiveRenderType = OculusCompat.wrapRenderLayer(emissiveRenderType, phase);

        ChaosGpuGeoMesh baseMesh = ChaosGpuGeoMesh.getOrCreate(model, includedBones, shouldNormalizeAnimatedTextureUv(texture, includedBones));
        if (baseMesh.getInstancedVertexCount() <= 0) {
            return true;
        }

        ensureTransformFeedbackProgram();
        if (transformFeedbackProgram == -1 || !ChaosGpuRenderRuntime.isGpuPathSupported()) {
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
                poseStack.peek().getPositionMatrix(),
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
                poseStack.peek().getPositionMatrix(),
                LightmapTextureManager.MAX_LIGHT_COORDINATE,
                null,
                bonePoseData,
                null,
                scaledEmissiveStrength,
                OverlayTexture.DEFAULT_UV,
                phase,
                scaledEmissiveStrength
        );
    }

    public static <T extends GeoAnimatable> boolean render(
            MatrixStack poseStack,
            T animatable,
            GeoModel<T> geoModel,
            AnimationState<T> animationState,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            RenderLayer renderType,
            RenderLayer emissiveRenderType,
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
                OverlayTexture.DEFAULT_UV,
                renderType,
                emissiveRenderType,
                phase,
                poseCacheKey
        );
    }

    public static <T extends GeoAnimatable> boolean render(
            MatrixStack poseStack,
            T animatable,
            GeoModel<T> geoModel,
            AnimationState<T> animationState,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            int packedOverlay,
            RenderLayer renderType,
            RenderLayer emissiveRenderType,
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
            MatrixStack poseStack,
            T animatable,
            GeoModel<T> geoModel,
            AnimationState<T> animationState,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            RenderLayer renderType,
            RenderLayer emissiveRenderType,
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
                OverlayTexture.DEFAULT_UV,
                renderType,
                emissiveRenderType,
                phase,
                poseCacheKey
        );
    }

    public static <T extends GeoAnimatable> ChaosGpuRenderCapture renderCapture(
            MatrixStack poseStack,
            T animatable,
            GeoModel<T> geoModel,
            AnimationState<T> animationState,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            int packedOverlay,
            RenderLayer renderType,
            RenderLayer emissiveRenderType,
            ChaosShaderRenderPhase phase,
            Object poseCacheKey
    ) {
        if (!ChaosGpuRenderRuntime.isShaderPackPipelineActive() || !ChaosGpuRenderRuntime.isGpuPathSupported(model)) {
            return null;
        }

        RenderLayer phasedRenderType = OculusCompat.wrapRenderLayer(renderType, phase);
        RenderLayer phasedEmissiveRenderType = OculusCompat.wrapRenderLayer(emissiveRenderType, phase);

        ChaosGpuGeoMesh baseMesh = ChaosGpuGeoMesh.getOrCreate(model, includedBones, shouldNormalizeAnimatedTextureUv(texture, includedBones));
        if (baseMesh.getInstancedVertexCount() <= 0) {
            return ChaosGpuRenderCapture.empty(includedBones);
        }

        ensureTransformFeedbackProgram();
        if (transformFeedbackProgram == -1 || !ChaosGpuRenderRuntime.isGpuPathSupported()) {
            return null;
        }

        Object bonePoseData = geoModel.prepareGpuBonePoseData(animatable, poseMeshForAnimation(model, baseMesh, includedBones), animationState, poseCacheKey);
        if (!ChaosGpuWorldRenderDispatcher.enqueue(
                phasedRenderType,
                baseMesh,
                texture,
                null,
                poseStack.peek().getPositionMatrix(),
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
                poseStack.peek().getPositionMatrix(),
                LightmapTextureManager.MAX_LIGHT_COORDINATE,
                null,
                bonePoseData,
                null,
                scaledEmissiveStrength,
                OverlayTexture.DEFAULT_UV,
                phase,
                scaledEmissiveStrength
        );
        return capture;
    }

    private static ChaosGpuGeoMesh poseMeshForAnimation(BakedGeoModel model, ChaosGpuGeoMesh renderMesh, Set<String> includedBones) {
        return includedBones == null ? renderMesh : ChaosGpuGeoMesh.getOrCreate(model);
    }

    private static boolean renderMeshPass(ChaosGpuGeoMesh mesh, Object bonePoseData, Matrix4f modelViewMatrix, int packedLight, int[] boneLightData, RenderLayer renderType) {
        float[] shaderColor = RenderSystem.getShaderColor();
        ShaderProgram shader = beginWorldQueuedBatch(renderType, ChaosShaderRenderPhase.NONE);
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
                    OculusCompat.currentRenderedEntityId(),
                    OculusCompat.currentRenderedBlockEntityId(),
                    OculusCompat.currentRenderedItemId(),
                    renderType,
                    OverlayTexture.DEFAULT_UV,
                    shaderColor[0],
                    shaderColor[1],
                    shaderColor[2],
                    shaderColor[3],
                    shader,
                    OculusCompat.isShadowPassActive()
            );
        } finally {
            endWorldQueuedBatch(renderType, shader);
        }
    }

    public static boolean renderPreparedMeshPass(
            MatrixStack poseStack,
            ChaosGpuGeoMesh mesh,
            Object bonePoseData,
            int packedLight,
            int[] boneLightData,
            RenderLayer renderType,
            ChaosShaderRenderPhase phase
    ) {
        return renderPreparedMeshPass(poseStack, mesh, bonePoseData, packedLight, boneLightData, renderType, phase, 1.0f);
    }

    public static boolean renderPreparedMeshPass(
            MatrixStack poseStack,
            ChaosGpuGeoMesh mesh,
            Object bonePoseData,
            int packedLight,
            int[] boneLightData,
            RenderLayer renderType,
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
        if (transformFeedbackProgram == -1) {
            return false;
        }

        return ChaosGpuWorldRenderDispatcher.enqueue(
                OculusCompat.wrapRenderLayer(renderType, phase),
                mesh,
                null,
                null,
                poseStack.peek().getPositionMatrix(),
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
            RenderLayer renderType,
            ChaosShaderRenderPhase phase,
            int packedOverlay,
            float shaderColorRed,
            float shaderColorGreen,
            float shaderColorBlue,
            float shaderColorAlpha,
            ShaderProgram shader
    ) {
        if (!ChaosGpuRenderRuntime.isShaderPackPipelineActive() || !ChaosGpuRenderRuntime.isGpuPathSupported()) {
            return false;
        }
        if (mesh == null || mesh.getInstancedVertexCount() <= 0) {
            return true;
        }

        ensureTransformFeedbackProgram();
        if (transformFeedbackProgram == -1 || shader == null || renderType == null) {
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
                OculusCompat.isShadowPassActive()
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
            RenderLayer renderType,
            ChaosShaderRenderPhase phase,
            int packedOverlay,
            float shaderColorRed,
            float shaderColorGreen,
            float shaderColorBlue,
            float shaderColorAlpha,
            ShaderProgram shader,
            boolean shadowPass
    ) {
        if (!ChaosGpuRenderRuntime.isShaderPackPipelineActive() || !ChaosGpuRenderRuntime.isGpuPathSupported()) {
            return false;
        }
        if (mesh == null || mesh.getInstancedVertexCount() <= 0) {
            return true;
        }

        ensureTransformFeedbackProgram();
        if (transformFeedbackProgram == -1 || shader == null || renderType == null) {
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
                shadowPass
        );
    }

    public static @Nullable ShaderProgram beginWorldQueuedBatch(RenderLayer renderType, ChaosShaderRenderPhase phase) {
        if (!ChaosGpuRenderRuntime.isShaderPackPipelineActive() || !ChaosGpuRenderRuntime.isGpuPathSupported() || renderType == null) {
            return null;
        }

        renderType.startDrawing();
        ShaderProgram shader = ChaosIrisShaderPackProgramCompiler.getShader(phase, renderType);
        if (shader == null) {
            shader = RenderSystem.getShader();
        }
        if (shader == null) {
            renderType.endDrawing();
        }
        return shader;
    }

    public static void endWorldQueuedBatch(RenderLayer renderType, @Nullable ShaderProgram shader) {
        if (shader != null) {
            shader.unbind();
        }
        if (renderType == null) {
            return;
        }

        renderType.endDrawing();
    }

    private static boolean renderMeshPass(
            ChaosGpuGeoMesh mesh,
            Object bonePoseData,
            Matrix4f modelViewMatrix,
            int packedLight,
            int[] boneLightData,
            RenderLayer renderType,
            ChaosShaderRenderPhase phase) {
        float[] shaderColor = RenderSystem.getShaderColor();
        ShaderProgram shader = beginWorldQueuedBatch(renderType, phase);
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
                    OculusCompat.currentRenderedEntityId(),
                    OculusCompat.currentRenderedBlockEntityId(),
                    OculusCompat.currentRenderedItemId(),
                    renderType,
                    OverlayTexture.DEFAULT_UV,
                    shaderColor[0],
                    shaderColor[1],
                    shaderColor[2],
                    shaderColor[3],
                    shader,
                    OculusCompat.isShadowPassActive()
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
            RenderLayer renderType,
            int packedOverlay,
            float shaderColorRed,
            float shaderColorGreen,
            float shaderColorBlue,
            float shaderColorAlpha,
            ShaderProgram shader,
            boolean shadowPass) {
        if (renderType == null) {
            return false;
        }

        int previousVertexArray = ChaosGlDebug.captureVertexArrayBinding("ChaosGpuShaderPackRenderer.renderMeshPass.captureVertexArray");
        try {
            if (!(shadowPass
                    ? ChaosGpuBoneDataStorage.bindPoseForStandardShaders(mesh, bonePoseData)
                    : ChaosGpuBoneDataStorage.bindForStandardShaders(mesh, bonePoseData, EMPTY_EMISSIVE_MASK))) {
                return false;
            }
            if (ChaosGlDebug.failIfErrored("ChaosGpuShaderPackRenderer.renderMeshPass.bindForStandardShaders")) {
                return false;
            }

            TransformedMesh transformedMesh = TRANSFORMED_MESH_CACHE.computeIfAbsent(
                    mesh, TransformedMesh::new);

            if (!runTransformFeedback(mesh, transformedMesh, bonePoseData, modelViewMatrix, packedLight, boneLightData, shadowPass)) {
                return false;
            }

            RenderSystem.assertOnRenderThread();

            setupShader(shader, modelViewMatrix, shaderColorRed, shaderColorGreen, shaderColorBlue, shaderColorAlpha);
            if (ChaosGlDebug.failIfErrored("ChaosGpuShaderPackRenderer.renderMeshPass.setupShader")) {
                return false;
            }
            forceUseShaderProgram(shader);
            if (ChaosGlDebug.failIfErrored("ChaosGpuShaderPackRenderer.renderMeshPass.forceUseShaderProgram")) {
                return false;
            }
            shader.bind();
            if (ChaosGlDebug.failIfErrored("ChaosGpuShaderPackRenderer.renderMeshPass.shader.bind")) {
                return false;
            }

            if (!transformedMesh.bind(packedOverlay, renderedEntityId, renderedBlockEntityId, renderedItemId)) {
                return false;
            }
            if (ChaosGlDebug.failIfErrored("ChaosGpuShaderPackRenderer.renderMeshPass.transformedMesh.bind")) {
                return false;
            }

            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, transformedMesh.vertexCount());
            return !ChaosGlDebug.failIfErrored("ChaosGpuShaderPackRenderer.renderMeshPass.glDrawArrays");
        } finally {
            ChaosGlDebug.restoreVertexArrayBinding(previousVertexArray, "ChaosGpuShaderPackRenderer.renderMeshPass.restoreVertexArray");
        }
    }

    private static boolean runTransformFeedback(ChaosGpuGeoMesh mesh, TransformedMesh transformedMesh, Object bonePoseData, Matrix4f modelViewMatrix, int packedLight, int[] boneLightData, boolean shadowPass) {
        int previousVertexArray = ChaosGlDebug.captureVertexArrayBinding("ChaosGpuShaderPackRenderer.runTransformFeedback.captureVertexArray");
        GL20.glUseProgram(transformFeedbackProgram);
        if (ChaosGlDebug.failIfErrored("ChaosGpuShaderPackRenderer.runTransformFeedback.glUseProgram")) {
            return false;
        }

        try {
            if (bonePoseSamplerUniformLocation != -1) {
                GL20.glUniform1i(bonePoseSamplerUniformLocation, ChaosGpuBoneDataStorage.BONE_TEXTURE_UNIT);
            }
            if (boneLightSamplerUniformLocation != -1) {
                GL20.glUniform1i(boneLightSamplerUniformLocation, ChaosGpuLightDataStorage.BONE_LIGHT_TEXTURE_UNIT);
            }
            if (lightUniformLocation != -1) {
                GL20.glUniform2i(lightUniformLocation, packedLight & 0xFFFF, packedLight >>> 16 & 0xFFFF);
            }
            boolean useBoneLightSampler = !shadowPass && ChaosGpuLightDataStorage.bindBoneLights(boneLightData);
            if (useBoneLightSamplerUniformLocation != -1) {
                GL20.glUniform1i(useBoneLightSamplerUniformLocation, useBoneLightSampler ? 1 : 0);
            }
            if (boneDataResolvedUniformLocation != -1) {
                GL20.glUniform1i(boneDataResolvedUniformLocation, ChaosGpuRenderRuntime.isResolvedBoneBackendActive() ? 1 : 0);
            }
            if (modelViewUniformLocation != -1) {
                GL20.glUniformMatrix4fv(modelViewUniformLocation, false, modelViewMatrix.get(MATRIX4_UNIFORM.get()));
            }
            if (inverseViewRotationUniformLocation != -1) {
                Matrix3f inverseViewRotation = RenderSystem.getInverseViewRotationMatrix();
                GL20.glUniformMatrix3fv(inverseViewRotationUniformLocation, false, inverseViewRotation.get(MATRIX3_UNIFORM.get()));
            }
            if (shadowPass || useWorldLightVolumeUniformLocation == -1) {
                if (useWorldLightVolumeUniformLocation != -1) {
                    GL20.glUniform1i(useWorldLightVolumeUniformLocation, 0);
                }
            } else {
                ChaosGpuWorldLightVolumeStorage.bindCurrentVolumeRaw(
                        packedLight,
                        useWorldLightVolumeUniformLocation,
                        lightVolumeBlockOriginUniformLocation,
                        lightVolumeSizeUniformLocation,
                        cameraWorldPosUniformLocation,
                        blockLightVolumeSamplerUniformLocation,
                        skyLightVolumeSamplerUniformLocation
                );
            }
            if (ChaosGlDebug.failIfErrored("ChaosGpuShaderPackRenderer.runTransformFeedback.uniforms")) {
                return false;
            }

            GL11.glEnable(GL30.GL_RASTERIZER_DISCARD);
            GL30.glBindBufferBase(GL30.GL_TRANSFORM_FEEDBACK_BUFFER, 0, transformedMesh.vertexBufferId());
            mesh.bindInstancedGeometry();
            GL30.glBeginTransformFeedback(GL11.GL_TRIANGLES);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, mesh.getInstancedVertexCount());
            GL30.glEndTransformFeedback();
            return !ChaosGlDebug.failIfErrored("ChaosGpuShaderPackRenderer.runTransformFeedback.draw");
        } finally {
            GL30.glBindBufferBase(GL30.GL_TRANSFORM_FEEDBACK_BUFFER, 0, 0);
            ChaosGlDebug.restoreVertexArrayBinding(previousVertexArray, "ChaosGpuShaderPackRenderer.runTransformFeedback.restoreVertexArray");
            GL11.glDisable(GL30.GL_RASTERIZER_DISCARD);
            ChaosGpuBoneDataStorage.unbindSamplers();
            if (!shadowPass) {
                ChaosGpuLightDataStorage.unbindSampler();
                ChaosGpuWorldLightVolumeStorage.unbindSamplers();
            }
            GL20.glUseProgram(0);
            resetActiveShaderBindingState();
        }
    }

    private static void resetActiveShaderBindingState() {
        ShaderProgram shader = RenderSystem.getShader();
        if (shader != null) {
            shader.unbind();
        }
    }

    private static void setupShader(
            ShaderProgram shader,
            Matrix4f modelViewMatrix,
            float shaderColorRed,
            float shaderColorGreen,
            float shaderColorBlue,
            float shaderColorAlpha
    ) {
        for (int i = 0; i < 12; i++) {
            shader.addSampler("Sampler" + i, RenderSystem.getShaderTexture(i));
        }

        if (shader.modelViewMat != null) {
            shader.modelViewMat.set(modelViewMatrix);
        }
        if (shader.projectionMat != null) {
            shader.projectionMat.set(RenderSystem.getProjectionMatrix());
        }
        if (shader.viewRotationMat != null) {
            shader.viewRotationMat.set(RenderSystem.getInverseViewRotationMatrix());
        }
        if (shader.textureMat != null) {
            shader.textureMat.set(RenderSystem.getTextureMatrix());
        }
        if (shader.colorModulator != null) {
            shader.colorModulator.set(shaderColorRed, shaderColorGreen, shaderColorBlue, shaderColorAlpha);
        }
        RenderSystem.setupShaderLights(shader);
        if (shader.fogStart != null) {
            shader.fogStart.set(RenderSystem.getShaderFogStart());
        }
        if (shader.fogEnd != null) {
            shader.fogEnd.set(RenderSystem.getShaderFogEnd());
        }
        if (shader.fogColor != null) {
            shader.fogColor.set(RenderSystem.getShaderFogColor());
        }
        if (shader.fogShape != null) {
            shader.fogShape.set(RenderSystem.getShaderFogShape().getId());
        }
        if (shader.screenSize != null) {
            MinecraftClient client = MinecraftClient.getInstance();
            shader.screenSize.set(client.getWindow().getFramebufferWidth(), client.getWindow().getFramebufferHeight());
        }
        if (shader.gameTime != null) {
            shader.gameTime.set(RenderSystem.getShaderGameTime());
        }
        if (shader.lineWidth != null) {
            shader.lineWidth.set(RenderSystem.getShaderLineWidth());
        }
        if (shader.chunkOffset != null) {
            shader.chunkOffset.set(0.0f, 0.0f, 0.0f);
        }
    }

    private static void ensureTransformFeedbackProgram() {
        if (transformFeedbackProgram != -1) {
            return;
        }

        int vertexShader = GL20.glCreateShader(GL20.GL_VERTEX_SHADER);
        GL20.glShaderSource(vertexShader, transformFeedbackVertexShaderSource());
        GL20.glCompileShader(vertexShader);
        if (GL20.glGetShaderi(vertexShader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(vertexShader);
            GL20.glDeleteShader(vertexShader);
            throw new IllegalStateException("Failed to compile Chaos transform feedback shader: " + log);
        }

        int fragmentShader = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);
        GL20.glShaderSource(fragmentShader, TRANSFORM_FEEDBACK_FRAGMENT_SHADER);
        GL20.glCompileShader(fragmentShader);
        if (GL20.glGetShaderi(fragmentShader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(fragmentShader);
            GL20.glDeleteShader(vertexShader);
            GL20.glDeleteShader(fragmentShader);
            throw new IllegalStateException("Failed to compile Chaos transform feedback fragment shader: " + log);
        }

        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vertexShader);
        GL20.glAttachShader(program, fragmentShader);
        GL20.glBindAttribLocation(program, 0, "Position");
        GL20.glBindAttribLocation(program, 1, "Color");
        GL20.glBindAttribLocation(program, 2, "UV0");
        GL20.glBindAttribLocation(program, 3, "BoneIndex");
        GL20.glBindAttribLocation(program, 4, "Normal");
        GL20.glBindAttribLocation(program, 5, "MidUV");
        GL20.glBindAttribLocation(program, 6, "Tangent");
        GL30.glTransformFeedbackVaryings(
                program,
                new CharSequence[]{"TfPosition", "TfUV2Packed", "TfNormalPacked", "TfTangentPacked"},
                GL30.GL_INTERLEAVED_ATTRIBS
        );
        GL20.glLinkProgram(program);
        GL20.glDetachShader(program, vertexShader);
        GL20.glDetachShader(program, fragmentShader);
        GL20.glDeleteShader(vertexShader);
        GL20.glDeleteShader(fragmentShader);

        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetProgramInfoLog(program);
            GL20.glDeleteProgram(program);
            throw new IllegalStateException("Failed to link Chaos transform feedback program: " + log);
        }

        transformFeedbackProgram = program;
        bonePoseSamplerUniformLocation = GL20.glGetUniformLocation(program, "BonePoseSampler");
        boneLightSamplerUniformLocation = GL20.glGetUniformLocation(program, "BoneLightSampler");
        lightUniformLocation = GL20.glGetUniformLocation(program, "LightUV");
        useBoneLightSamplerUniformLocation = GL20.glGetUniformLocation(program, "UseBoneLightSampler");
        boneDataResolvedUniformLocation = GL20.glGetUniformLocation(program, "BoneDataResolved");
        modelViewUniformLocation = GL20.glGetUniformLocation(program, "ModelViewMat");
        inverseViewRotationUniformLocation = GL20.glGetUniformLocation(program, "IViewRotMat");
        useWorldLightVolumeUniformLocation = GL20.glGetUniformLocation(program, "UseWorldLightVolume");
        cameraWorldPosUniformLocation = GL20.glGetUniformLocation(program, "CameraWorldPos");
        lightVolumeBlockOriginUniformLocation = GL20.glGetUniformLocation(program, "LightVolumeBlockOrigin");
        lightVolumeSizeUniformLocation = GL20.glGetUniformLocation(program, "LightVolumeSize");
        blockLightVolumeSamplerUniformLocation = GL20.glGetUniformLocation(program, "BlockLightVolumeSampler");
        skyLightVolumeSamplerUniformLocation = GL20.glGetUniformLocation(program, "SkyLightVolumeSampler");
    }

    private static String transformFeedbackVertexShaderSource() {
        if (!ChaosGpuDriverInfo.isAmdAtiRadeon()) {
            return TRANSFORM_FEEDBACK_VERTEX_SHADER;
        }

        ChaosAmdRenderingSafetyMode mode = ChaosLibClientConfig.rendering().amdRenderingSafetyMode;
        return switch (mode) {
            case FORCE_DEFAULT -> TRANSFORM_FEEDBACK_VERTEX_SHADER;
            case AUTO, FORCE_AMD_SAFE -> AMD_TRANSFORM_FEEDBACK_VERTEX_SHADER;
        };
    }

    private static final class TransformedMesh implements AutoCloseable {
        private final int vertexArrayId;
        private final int vertexBufferId;
        private final int vertexCount;

        private TransformedMesh(ChaosGpuGeoMesh mesh) {
            this.vertexCount = mesh.getInstancedVertexCount();
            this.vertexArrayId = GL30.glGenVertexArrays();
            this.vertexBufferId = GL15.glGenBuffers();

            GL30.glBindVertexArray(this.vertexArrayId);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.vertexBufferId);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long) this.vertexCount * TRANSFORMED_VERTEX_STRIDE, GL15.GL_DYNAMIC_DRAW);
            configureFloatAttribute(0, 3, TRANSFORMED_VERTEX_STRIDE, TRANSFORMED_POSITION_OFFSET);
            configureShortIntegerAttribute(4, 2, TRANSFORMED_VERTEX_STRIDE, TRANSFORMED_UV2_OFFSET);
            configureNormalizedByteAttribute(5, 4, TRANSFORMED_VERTEX_STRIDE, TRANSFORMED_NORMAL_OFFSET);
            configureNormalizedByteAttribute(13, 4, TRANSFORMED_VERTEX_STRIDE, TRANSFORMED_TANGENT_OFFSET);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, mesh.getVertexBufferId());
            configureNormalizedUnsignedByteAttribute(1, 4, SOURCE_VERTEX_STRIDE, SOURCE_COLOR_OFFSET);
            configureFloatAttribute(2, 2, SOURCE_VERTEX_STRIDE, SOURCE_UV0_OFFSET);
            configureFloatAttribute(12, 2, SOURCE_VERTEX_STRIDE, SOURCE_MID_TEX_COORD_OFFSET);

            GL20.glDisableVertexAttribArray(3);
            GL20.glDisableVertexAttribArray(11);

            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            GL30.glBindVertexArray(0);
        }

        private int vertexBufferId() {
            return this.vertexBufferId;
        }

        private int vertexCount() {
            return this.vertexCount;
        }

        private boolean bind(int packedOverlay, int renderedEntityId, int renderedBlockEntityId, int renderedItemId) {
            GL30.glBindVertexArray(this.vertexArrayId);
            bindConstantShort2Attribute(3, packedOverlay & 0xFFFF, packedOverlay >>> 16 & 0xFFFF);
            bindConstantEntityInfoAttribute(11, renderedEntityId, renderedBlockEntityId, renderedItemId);
            return true;
        }

        @Override
        public void close() {
            GL15.glDeleteBuffers(this.vertexBufferId);
            GL30.glDeleteVertexArrays(this.vertexArrayId);
        }
    }

    private static void configureFloatAttribute(int location, int size, int stride, int offset) {
        if (location < 0) {
            return;
        }

        GL20.glEnableVertexAttribArray(location);
        GL20.glVertexAttribPointer(location, size, GL11.GL_FLOAT, false, stride, offset);
    }

    private static void configureNormalizedUnsignedByteAttribute(int location, int size, int stride, int offset) {
        if (location < 0) {
            return;
        }
        GL20.glEnableVertexAttribArray(location);
        GL20.glVertexAttribPointer(location, size, GL11.GL_UNSIGNED_BYTE, true, stride, offset);
    }

    private static void configureNormalizedByteAttribute(int location, int size, int stride, int offset) {
        if (location < 0) {
            return;
        }

        GL20.glEnableVertexAttribArray(location);
        GL20.glVertexAttribPointer(location, size, GL11.GL_BYTE, true, stride, offset);
    }

    private static void configureShortIntegerAttribute(int location, int size, int stride, int offset) {
        if (location < 0) {
            return;
        }
        GL20.glEnableVertexAttribArray(location);
        GL30.glVertexAttribIPointer(location, size, GL11.GL_SHORT, stride, offset);
    }

    private static void bindConstantShort2Attribute(int location, int x, int y) {
        if (location < 0) {
            return;
        }

        GL20.glDisableVertexAttribArray(location);
        GL30.glVertexAttribI2i(location, x, y);
    }

    private static void bindConstantEntityInfoAttribute(int location, int entityId, int blockEntityId, int itemId) {
        if (location < 0) {
            return;
        }

        GL20.glDisableVertexAttribArray(location);
        GL30.glVertexAttribI3i(location, entityId, blockEntityId, itemId);
    }

    private static boolean shouldNormalizeAnimatedTextureUv(Identifier texture, Set<String> includedBones) {
        return includedBones != null && !includedBones.isEmpty() && AnimatedTextureSupport.requiresUvNormalization(texture);
    }

    private static void forceUseShaderProgram(ShaderProgram shader) {
        GL20.glUseProgram(shader.getGlRef());
    }
}
