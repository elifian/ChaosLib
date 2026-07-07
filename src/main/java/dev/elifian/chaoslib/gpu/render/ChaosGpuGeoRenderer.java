package dev.elifian.chaoslib.gpu.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.api.animation.AnimationState;
import dev.elifian.chaoslib.api.model.GeoModel;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.client.texture.AnimatedTextureSupport;
import dev.elifian.chaoslib.gpu.backend.*;
import dev.elifian.chaoslib.gpu.debug.ChaosGlDebug;
import dev.elifian.chaoslib.gpu.mesh.ChaosGpuGeoMesh;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

@OnlyIn(Dist.CLIENT)
public final class ChaosGpuGeoRenderer {
    private static final Object REST_POSE_CPU_CACHE_KEY = new Object();
    private static final Map<ShaderProgram, StandardShaderBindings> STANDARD_SHADER_BINDINGS = new IdentityHashMap<>();
    private static final Map<Identifier, Boolean> UV_NORMALIZATION_CACHE = new HashMap<>();

    private ChaosGpuGeoRenderer() {
    }

    public static <T extends GeoAnimatable> boolean render(
            MatrixStack poseStack,
            T animatable,
            VertexConsumerProvider bufferSource,
            Identifier texture,
            BakedGeoModel model,
            int packedLight) {
        return render(poseStack, animatable, bufferSource, RenderLayer.getEntityCutoutNoCull(texture), texture, null, model, packedLight, null, null, null, 1.0f);
    }

    public static <T extends GeoAnimatable> boolean render(
            MatrixStack poseStack,
            T animatable,
            VertexConsumerProvider bufferSource,
            Identifier texture,
            BakedGeoModel model,
            int packedLight,
            Set<String> includedBones) {
        return render(poseStack, animatable, bufferSource, RenderLayer.getEntityCutoutNoCull(texture), texture, null, model, packedLight, null, includedBones, null, 1.0f);
    }

    public static <T extends GeoAnimatable> boolean render(
            MatrixStack poseStack,
            T animatable,
            GeoModel<T> geoModel,
            AnimationState<T> animationState,
            VertexConsumerProvider bufferSource,
            RenderLayer renderType,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            int packedLight) {
        return render(poseStack, animatable, geoModel, animationState, bufferSource, renderType, texture, emissiveTexture, model, packedLight, null, null, null, 1.0f, animatable.getPoseKey());
    }

    public static <T extends GeoAnimatable> boolean render(
            MatrixStack poseStack,
            T animatable,
            VertexConsumerProvider bufferSource,
            RenderLayer renderType,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            Set<String> includedBones) {
        return render(poseStack, animatable, bufferSource, renderType, texture, emissiveTexture, model, packedLight, null, includedBones, null, 1.0f);
    }

    public static <T extends GeoAnimatable> boolean render(
            MatrixStack poseStack,
            T animatable,
            VertexConsumerProvider bufferSource,
            RenderLayer renderType,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength) {
        return render(poseStack, animatable, bufferSource, renderType, texture, emissiveTexture, model, packedLight, boneLightData, includedBones, emissiveBones, emissiveStrength, animatable.getPoseKey());
    }

    public static <T extends GeoAnimatable> boolean render(
            MatrixStack poseStack,
            T animatable,
            VertexConsumerProvider bufferSource,
            RenderLayer renderType,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            Object poseCacheKey) {
        if (!ChaosGpuRenderRuntime.isGpuPathSupported(model)) {
            return false;
        }

        ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(model, includedBones, shouldNormalizeAnimatedTextureUv(texture, includedBones));
        if (mesh.getInstancedVertexCount() <= 0) {
            return true;
        }
        ChaosGpuGeoMesh poseMesh = poseMeshForAnimation(model, mesh, includedBones);
        Object bonePoseData = ChaosGpuAnimationPoseStorage.prepareRestPoseToken(poseMesh);
        if (bonePoseData == null) {
            float[] poseData = ChaosGpuPoseDataCache.prepareBonePoseData(REST_POSE_CPU_CACHE_KEY, model, poseMesh);
            bonePoseData = ChaosGpuAnimationPoseStorage.prepareUploadedPoseToken(poseMesh, poseData, REST_POSE_CPU_CACHE_KEY, animatable);
            if (bonePoseData == null) {
                bonePoseData = poseData;
            }
        }
        float[] emissiveMaskData = ChaosGpuPoseDataCache.prepareEmissiveMaskData(mesh, emissiveBones);

        return ChaosGpuWorldRenderDispatcher.enqueue(renderType, mesh, texture, emissiveTexture, poseStack.peek().getPositionMatrix(), packedLight, boneLightData, bonePoseData, emissiveMaskData, emissiveStrength);
    }

    private static boolean shouldNormalizeAnimatedTextureUv(Identifier texture, Set<String> includedBones) {
        return includedBones != null
                && !includedBones.isEmpty()
                && UV_NORMALIZATION_CACHE.computeIfAbsent(texture, AnimatedTextureSupport::requiresUvNormalization);
    }

    public static <T extends GeoAnimatable> boolean render(
            MatrixStack poseStack,
            T animatable,
            GeoModel<T> geoModel,
            AnimationState<T> animationState,
            VertexConsumerProvider bufferSource,
            RenderLayer renderType,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            Object poseCacheKey) {
        if (!ChaosGpuRenderRuntime.isGpuPathSupported(model)) {
            return false;
        }

        ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(model, includedBones, shouldNormalizeAnimatedTextureUv(texture, includedBones));
        if (mesh.getInstancedVertexCount() <= 0) {
            return true;
        }
        Object bonePoseData = geoModel.prepareGpuBonePoseData(animatable, poseMeshForAnimation(model, mesh, includedBones), animationState, poseCacheKey);
        float[] emissiveMaskData = ChaosGpuPoseDataCache.prepareEmissiveMaskData(mesh, emissiveBones);
        return ChaosGpuWorldRenderDispatcher.enqueue(
                renderType,
                mesh,
                texture,
                emissiveTexture,
                poseStack.peek().getPositionMatrix(),
                packedLight,
                boneLightData,
                bonePoseData,
                emissiveMaskData,
                emissiveStrength
        );
    }

    public static <T extends GeoAnimatable> ChaosGpuRenderCapture renderCapture(
            MatrixStack poseStack,
            T animatable,
            GeoModel<T> geoModel,
            AnimationState<T> animationState,
            VertexConsumerProvider bufferSource,
            RenderLayer renderType,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            int packedLight,
            int[] boneLightData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength,
            Object poseCacheKey) {
        if (!ChaosGpuRenderRuntime.isGpuPathSupported(model)) {
            return null;
        }

        ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(model, includedBones, shouldNormalizeAnimatedTextureUv(texture, includedBones));
        if (mesh.getInstancedVertexCount() <= 0) {
            return ChaosGpuRenderCapture.empty(includedBones);
        }
        Object bonePoseData = geoModel.prepareGpuBonePoseData(animatable, poseMeshForAnimation(model, mesh, includedBones), animationState, poseCacheKey);
        return renderCapture(
                poseStack,
                renderType,
                texture,
                emissiveTexture,
                model,
                mesh,
                packedLight,
                boneLightData,
                bonePoseData,
                includedBones,
                emissiveBones,
                emissiveStrength
        );
    }

    public static boolean render(
            MatrixStack poseStack,
            RenderLayer renderType,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            ChaosGpuGeoMesh mesh,
            int packedLight,
            int[] boneLightData,
            Object bonePoseData,
            Set<String> emissiveBones,
            float emissiveStrength
    ) {
        return renderCapture(
                poseStack,
                renderType,
                texture,
                emissiveTexture,
                model,
                mesh,
                packedLight,
                boneLightData,
                bonePoseData,
                null,
                emissiveBones,
                emissiveStrength
        ) != null;
    }

    public static ChaosGpuRenderCapture renderCapture(
            MatrixStack poseStack,
            RenderLayer renderType,
            Identifier texture,
            Identifier emissiveTexture,
            BakedGeoModel model,
            ChaosGpuGeoMesh mesh,
            int packedLight,
            int[] boneLightData,
            Object bonePoseData,
            Set<String> includedBones,
            Set<String> emissiveBones,
            float emissiveStrength
    ) {
        if (!ChaosGpuRenderRuntime.isGpuPathSupported(model)) {
            return null;
        }

        if (mesh.getInstancedVertexCount() <= 0) {
            return ChaosGpuRenderCapture.empty(includedBones);
        }
        float[] emissiveMaskData = ChaosGpuPoseDataCache.prepareEmissiveMaskData(mesh, emissiveBones);
        if (!ChaosGpuWorldRenderDispatcher.enqueue(renderType, mesh, texture, emissiveTexture, poseStack.peek().getPositionMatrix(), packedLight, boneLightData, bonePoseData, emissiveMaskData, emissiveStrength)) {
            return null;
        }

        return new ChaosGpuRenderCapture(mesh, bonePoseData, includedBones);
    }

    private static ChaosGpuGeoMesh poseMeshForAnimation(BakedGeoModel model, ChaosGpuGeoMesh renderMesh, Set<String> includedBones) {
        return includedBones == null ? renderMesh : ChaosGpuGeoMesh.getOrCreate(model);
    }

    static boolean draw(
            ChaosGpuGeoMesh mesh,
            Identifier texture,
            Identifier emissiveTexture,
            Matrix4f modelViewMatrix,
            int packedLight,
            int[] boneLightData,
            Object bonePoseData,
            float[] emissiveMaskData,
            float emissiveStrength,
            Matrix4f projectionMatrix,
            ShaderProgram shader) {
        if (!prepareRenderState(shader)) {
            finishRenderState();
            return false;
        }
        int previousVertexArray = ChaosGlDebug.captureVertexArrayBinding("ChaosGpuGeoRenderer.draw.captureVertexArray");

        try {
            bindTextures(texture, emissiveTexture);
            setupFrameShaderState(shader, projectionMatrix);
            return drawPrepared(mesh, texture, emissiveTexture, modelViewMatrix, packedLight, boneLightData, bonePoseData, emissiveMaskData, emissiveStrength, projectionMatrix, shader);
        } finally {
            ChaosGlDebug.restoreVertexArrayBinding(previousVertexArray, "ChaosGpuGeoRenderer.draw.restore");
            finishRenderState();
        }
    }

    static boolean drawPrepared(
            ChaosGpuGeoMesh mesh,
            Identifier texture,
            Identifier emissiveTexture,
            Matrix4f modelViewMatrix,
            int packedLight,
            int[] boneLightData,
            Object bonePoseData,
            float[] emissiveMaskData,
            float emissiveStrength,
            Matrix4f projectionMatrix,
            ShaderProgram shader) {
        StandardShaderBindings bindings = standardShaderBindings(shader);
        if (!bindings.isComplete()) {
            return false;
        }

        bindings.lightUv().set(
                packedLight & 0xFFFF,
                packedLight >>> 16 & 0xFFFF
        );
        bindings.useBoneLightSampler().set(ChaosGpuLightDataStorage.bindBoneLights(boneLightData) ? 1 : 0);
        bindings.useWorldLightVolume().set(ChaosGpuWorldLightVolumeStorage.bindCurrentVolume(shader) ? 1 : 0);
        bindings.boneCount().set(mesh.getIndexedBones().size());
        bindings.boneDataResolved().set(ChaosGpuRenderRuntime.isResolvedBoneBackendActive() ? 1 : 0);
        bindings.emissiveEnabled().set(emissiveTexture != null ? 1 : 0);
        bindings.emissiveStrength().set(emissiveStrength);
        setupModelViewUniform(shader, modelViewMatrix);
        mesh.bindGeometry();
        if (!ChaosGpuBoneDataStorage.bindForStandardShaders(mesh, bonePoseData, emissiveMaskData)) {
            return false;
        }
        mesh.drawGeometry();
        return !ChaosGlDebug.failIfErrored("ChaosGpuGeoRenderer.drawPrepared");
    }

    static void setupFrameShaderState(ShaderProgram shader, Matrix4f projectionMatrix) {
        for (int i = 0; i < 12; i++) {
            shader.addSampler("Sampler" + i, RenderSystem.getShaderTexture(i));
        }

        if (shader.projectionMat != null) {
            shader.projectionMat.set(projectionMatrix);
        }
        if (shader.viewRotationMat != null) {
            shader.viewRotationMat.set(RenderSystem.getInverseViewRotationMatrix());
        }
        if (shader.textureMat != null) {
            shader.textureMat.set(RenderSystem.getTextureMatrix());
        }
        if (shader.colorModulator != null) {
            shader.colorModulator.set(RenderSystem.getShaderColor());
        }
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
        RenderSystem.setupShaderLights(shader);
    }

    private static void setupModelViewUniform(ShaderProgram shader, Matrix4f modelViewMatrix) {
        if (shader.modelViewMat != null) {
            shader.modelViewMat.set(modelViewMatrix);
        }
    }

    static boolean prepareRenderState(ShaderProgram shader) {
        RenderSystem.setShader(() -> shader);
        shader.bind();
        MinecraftClient.getInstance().gameRenderer.getLightmapTextureManager().enable();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        return !ChaosGlDebug.failIfErrored("ChaosGpuGeoRenderer.prepareRenderState");
    }

    static void bindTextures(Identifier texture, Identifier emissiveTexture) {
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShaderTexture(1, emissiveTexture != null ? emissiveTexture : texture);
    }

    static void finishRenderState() {
        ChaosGpuBoneDataStorage.unbindSamplers();
        ChaosGpuLightDataStorage.unbindSampler();
        ChaosGpuInstanceDataStorage.unbindSamplers();
        ChaosGpuWorldLightVolumeStorage.unbindSamplers();
        ShaderProgram activeShader = RenderSystem.getShader();
        if (activeShader != null) {
            activeShader.unbind();
            ChaosGlDebug.check("ChaosGpuGeoRenderer.finishRenderState.shader.unbind");
        }
        MinecraftClient.getInstance().gameRenderer.getLightmapTextureManager().disable();
    }

    private static StandardShaderBindings standardShaderBindings(ShaderProgram shader) {
        StandardShaderBindings bindings = STANDARD_SHADER_BINDINGS.get(shader);
        if (bindings != null) {
            return bindings;
        }

        bindings = new StandardShaderBindings(
                shader.getUniform("LightUV"),
                shader.getUniform("UseBoneLightSampler"),
                shader.getUniform("UseWorldLightVolume"),
                shader.getUniform("BoneCount"),
                shader.getUniform("BoneDataResolved"),
                shader.getUniform("UseEmissiveLayer"),
                shader.getUniform("EmissiveStrength")
        );
        STANDARD_SHADER_BINDINGS.put(shader, bindings);
        return bindings;
    }

    private record StandardShaderBindings(
            GlUniform lightUv,
            GlUniform useBoneLightSampler,
            GlUniform useWorldLightVolume,
            GlUniform boneCount,
            GlUniform boneDataResolved,
            GlUniform emissiveEnabled,
            GlUniform emissiveStrength) {
        private boolean isComplete() {
            return this.lightUv != null
                    && this.useBoneLightSampler != null
                    && this.useWorldLightVolume != null
                    && this.boneCount != null
                    && this.boneDataResolved != null
                    && this.emissiveEnabled != null
                    && this.emissiveStrength != null;
        }
    }

}
