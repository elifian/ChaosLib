package dev.elifian.chaoslib.common.gpu.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.model.GeoModel;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.client.texture.AnimatedTextureSupport;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostGlobals;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuAnimationPoseStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuBoneDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuInstanceDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuLightDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
//$$ import dev.elifian.chaoslib.common.gpu.shader.ChaosGpuGeoPipeline;
//$$ import net.minecraft.client.renderer.rendertype.RenderTypes;
//$$ import org.joml.Matrix4fc;
//#else
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlInterop;
import dev.elifian.chaoslib.common.gpu.debug.ChaosGlDebug;
import dev.elifian.chaoslib.common.util.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
//#endif
//#if MC < 26.3
import java.util.IdentityHashMap;
//#endif

@ClientOnly
public final class ChaosGpuGeoRenderer {
    private static final Object REST_POSE_CPU_CACHE_KEY = new Object();
    private static final Map<ResourceLocation, Boolean> UV_NORMALIZATION_CACHE = new HashMap<>();
//#if MC < 26.3
    private static final Map<ShaderInstance, StandardShaderBindings> STANDARD_SHADER_BINDINGS = new IdentityHashMap<>();
    private static final ChaosGpuHostState DRAW_HOST_STATE = new ChaosGpuHostState();
    private static final Matrix4f TEXTURE_MATRIX_SCRATCH = new Matrix4f();
//#endif

    private ChaosGpuGeoRenderer() {
    }

    public static <T extends GeoAnimatable> boolean render(PoseStack poseStack, T animatable, MultiBufferSource bufferSource, ResourceLocation texture, BakedGeoModel model, int packedLight) {
        return render(poseStack, animatable, bufferSource, defaultRenderType(texture), texture, null, model, packedLight, null, null, null, 1.0f);
    }

    public static <T extends GeoAnimatable> boolean render(PoseStack poseStack, T animatable, MultiBufferSource bufferSource, ResourceLocation texture, BakedGeoModel model, int packedLight, Set<String> includedBones) {
        return render(poseStack, animatable, bufferSource, defaultRenderType(texture), texture, null, model, packedLight, null, includedBones, null, 1.0f);
    }

    private static RenderType defaultRenderType(ResourceLocation texture) {
//#if MC >= 26.3
        //$$ return RenderTypes.entityCutout(texture);
//#else
        return RenderType.entityCutoutNoCull(texture);
//#endif
    }

    public static <T extends GeoAnimatable> boolean render(PoseStack poseStack, T animatable, GeoModel<T> geoModel, AnimationState<T> animationState, MultiBufferSource bufferSource, RenderType renderType, ResourceLocation texture, ResourceLocation emissiveTexture, BakedGeoModel model, int packedLight) {
        return render(poseStack, animatable, geoModel, animationState, bufferSource, renderType, texture, emissiveTexture, model, packedLight, null, null, null, 1.0f, animatable.getPoseKey());
    }

    public static <T extends GeoAnimatable> boolean render(PoseStack poseStack, T animatable, MultiBufferSource bufferSource, RenderType renderType, ResourceLocation texture, ResourceLocation emissiveTexture, BakedGeoModel model, int packedLight, Set<String> includedBones) {
        return render(poseStack, animatable, bufferSource, renderType, texture, emissiveTexture, model, packedLight, null, includedBones, null, 1.0f);
    }

    public static <T extends GeoAnimatable> boolean render(PoseStack poseStack, T animatable, MultiBufferSource bufferSource, RenderType renderType, ResourceLocation texture, ResourceLocation emissiveTexture, BakedGeoModel model, int packedLight, int[] boneLightData, Set<String> includedBones, Set<String> emissiveBones, float emissiveStrength) {
        return render(poseStack, animatable, bufferSource, renderType, texture, emissiveTexture, model, packedLight, boneLightData, includedBones, emissiveBones, emissiveStrength, animatable.getPoseKey());
    }

    public static <T extends GeoAnimatable> boolean render(PoseStack poseStack, T animatable, MultiBufferSource bufferSource, RenderType renderType, ResourceLocation texture, ResourceLocation emissiveTexture, BakedGeoModel model, int packedLight, int[] boneLightData, Set<String> includedBones, Set<String> emissiveBones, float emissiveStrength, Object poseCacheKey) {
        if (!ChaosGpuRenderRuntime.isGpuPathSupported(model)) return false;

        ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(model, includedBones, shouldNormalizeAnimatedTextureUv(texture, includedBones));
        if (mesh.getInstancedVertexCount() <= 0) return true;
        ChaosGpuGeoMesh poseMesh = poseMeshForAnimation(model, mesh, includedBones);
        Object bonePoseData = ChaosGpuAnimationPoseStorage.prepareRestPoseToken(poseMesh);
        if (bonePoseData == null) {
            float[] poseData = ChaosGpuPoseDataCache.prepareBonePoseData(REST_POSE_CPU_CACHE_KEY, model, poseMesh);
            bonePoseData = ChaosGpuAnimationPoseStorage.prepareUploadedPoseToken(poseMesh, poseData, REST_POSE_CPU_CACHE_KEY, animatable);
            if (bonePoseData == null) bonePoseData = poseData;
        }
        float[] emissiveMaskData = ChaosGpuPoseDataCache.prepareEmissiveMaskData(mesh, emissiveBones);

        return ChaosGpuWorldRenderDispatcher.enqueue(renderType, mesh, texture, emissiveTexture, poseStack.last().pose(), packedLight, boneLightData, bonePoseData, emissiveMaskData, emissiveStrength);
    }

    /** A render pass of some bones with an animated texture maps those bones' UV bounds to the whole frame. */
    public static boolean shouldNormalizeAnimatedTextureUv(ResourceLocation texture, @Nullable Set<String> includedBones) {
        return includedBones != null && !includedBones.isEmpty() && UV_NORMALIZATION_CACHE.computeIfAbsent(texture, AnimatedTextureSupport::requiresUvNormalization);
    }

    public static <T extends GeoAnimatable> boolean render(PoseStack poseStack, T animatable, GeoModel<T> geoModel, AnimationState<T> animationState, MultiBufferSource bufferSource, RenderType renderType, ResourceLocation texture, ResourceLocation emissiveTexture, BakedGeoModel model, int packedLight, int[] boneLightData, Set<String> includedBones, Set<String> emissiveBones, float emissiveStrength, Object poseCacheKey) {
        if (!ChaosGpuRenderRuntime.isGpuPathSupported(model)) return false;

        ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(model, includedBones, shouldNormalizeAnimatedTextureUv(texture, includedBones));
        if (mesh.getInstancedVertexCount() <= 0) return true;
        Object bonePoseData = geoModel.prepareGpuBonePoseData(animatable, poseMeshForAnimation(model, mesh, includedBones), animationState, poseCacheKey);
        float[] emissiveMaskData = ChaosGpuPoseDataCache.prepareEmissiveMaskData(mesh, emissiveBones);
        return ChaosGpuWorldRenderDispatcher.enqueue(renderType, mesh, texture, emissiveTexture, poseStack.last().pose(), packedLight, boneLightData, bonePoseData, emissiveMaskData, emissiveStrength);
    }

    public static <T extends GeoAnimatable> ChaosGpuRenderCapture renderCapture(PoseStack poseStack, T animatable, GeoModel<T> geoModel, AnimationState<T> animationState, MultiBufferSource bufferSource, RenderType renderType, ResourceLocation texture, ResourceLocation emissiveTexture, BakedGeoModel model, int packedLight, int[] boneLightData, Set<String> includedBones, Set<String> emissiveBones, float emissiveStrength, Object poseCacheKey) {
        if (!ChaosGpuRenderRuntime.isGpuPathSupported(model)) return null;

        ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(model, includedBones, shouldNormalizeAnimatedTextureUv(texture, includedBones));
        if (mesh.getInstancedVertexCount() <= 0) return ChaosGpuRenderCapture.empty(includedBones);
        Object bonePoseData = geoModel.prepareGpuBonePoseData(animatable, poseMeshForAnimation(model, mesh, includedBones), animationState, poseCacheKey);
        return renderCapture(poseStack, renderType, texture, emissiveTexture, model, mesh, packedLight, boneLightData, bonePoseData, includedBones, emissiveBones, emissiveStrength);
    }

    public static boolean render(PoseStack poseStack, RenderType renderType, ResourceLocation texture, ResourceLocation emissiveTexture, BakedGeoModel model, ChaosGpuGeoMesh mesh, int packedLight, int[] boneLightData, Object bonePoseData, Set<String> emissiveBones, float emissiveStrength) {
        return renderCapture(poseStack, renderType, texture, emissiveTexture, model, mesh, packedLight, boneLightData, bonePoseData, null, emissiveBones, emissiveStrength) != null;
    }

    public static ChaosGpuRenderCapture renderCapture(PoseStack poseStack, RenderType renderType, ResourceLocation texture, ResourceLocation emissiveTexture, BakedGeoModel model, ChaosGpuGeoMesh mesh, int packedLight, int[] boneLightData, Object bonePoseData, Set<String> includedBones, Set<String> emissiveBones, float emissiveStrength) {
        if (!ChaosGpuRenderRuntime.isGpuPathSupported(model)) return null;

        if (mesh.getInstancedVertexCount() <= 0) return ChaosGpuRenderCapture.empty(includedBones);
        float[] emissiveMaskData = ChaosGpuPoseDataCache.prepareEmissiveMaskData(mesh, emissiveBones);
        if (!ChaosGpuWorldRenderDispatcher.enqueue(renderType, mesh, texture, emissiveTexture, poseStack.last().pose(), packedLight, boneLightData, bonePoseData, emissiveMaskData, emissiveStrength)) {
            return null;
        }

        return new ChaosGpuRenderCapture(mesh, bonePoseData, includedBones);
    }

    private static ChaosGpuGeoMesh poseMeshForAnimation(BakedGeoModel model, ChaosGpuGeoMesh renderMesh, Set<String> includedBones) {
        return includedBones == null ? renderMesh : ChaosGpuGeoMesh.getOrCreate(model);
    }

//#if MC >= 26.3
    //$$ static boolean draw(ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, Matrix4f modelViewMatrix, int packedLight, int[] boneLightData, Object bonePoseData, float[] emissiveMaskData, float emissiveStrength, Matrix4f projectionMatrix, ChaosGpuGeoPipeline pipeline) {
        //$$ ChaosGpuHostGlobals host = ChaosGpu.executor().hostGlobals();
        //$$ float[] color = host.shaderColor();
        //$$ try {
            //$$ return drawPrepared(mesh, texture, emissiveTexture, modelViewMatrix, packedLight, boneLightData, bonePoseData, emissiveMaskData, emissiveStrength, projectionMatrix, host.textureMatrix(), color[0], color[1], color[2], color[3], pipeline, ChaosGpuGeoPipeline.OPAQUE_STATE);
        //$$ } finally {
            //$$ finishRenderState();
        //$$ }
    //$$ }
//$$
    //$$ static boolean drawPrepared(ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, Matrix4f modelViewMatrix, int packedLight, int[] boneLightData, Object bonePoseData, float[] emissiveMaskData, float emissiveStrength, Matrix4f projectionMatrix, Matrix4fc textureMatrix, float red, float green, float blue, float alpha, ChaosGpuGeoPipeline pipeline, ChaosGpuRenderState renderState) {
        //$$ boolean useBoneLightSampler = ChaosGpuLightDataStorage.bindBoneLights(boneLightData);
        //$$ if (!ChaosGpuBoneDataStorage.bindForStandardShaders(mesh, bonePoseData, emissiveMaskData)) return false;
        //$$ boolean resolvedBoneBackend = ChaosGpuRenderRuntime.isResolvedBoneBackendActive();
        //$$ try (ChaosGpuRenderPass pass = pipeline.begin("ChaosGpuGeoRenderer.drawPrepared", renderState, projectionMatrix, textureMatrix)) {
            //$$ pipeline.bindTextures(pass, texture, emissiveTexture);
            //$$ pipeline.setColor(pass, red, green, blue, alpha);
            //$$ pipeline.setModelView(pass, modelViewMatrix);
            //$$ pipeline.setLight(pass, packedLight, useBoneLightSampler);
            //$$ pipeline.setSkeleton(pass, mesh.getIndexedBones().size(), resolvedBoneBackend, resolvedBoneBackend ? 0 : ChaosGpuAnimationPoseStorage.poseBaseFor(bonePoseData));
            //$$ pipeline.setEmissive(pass, emissiveTexture != null, emissiveStrength);
            //$$ mesh.bindGeometry(pass);
            //$$ mesh.drawGeometry(pass);
        //$$ }
        //$$ return true;
    //$$ }
//$$
    //$$ static void finishRenderState() {
        //$$ ChaosGpuBoneDataStorage.unbindSamplers();
        //$$ ChaosGpuLightDataStorage.unbindSampler();
        //$$ ChaosGpuInstanceDataStorage.unbindSamplers(null);
        //$$ ChaosGpuWorldLightVolumeStorage.unbindSamplers();
    //$$ }
//#else
    static boolean draw(ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, Matrix4f modelViewMatrix, int packedLight, int[] boneLightData, Object bonePoseData, float[] emissiveMaskData, float emissiveStrength, Matrix4f projectionMatrix, ShaderInstance shader) {
        if (!prepareRenderState(shader)) {
            finishRenderState();
            return false;
        }
        ChaosGpu.executor().captureHostState(DRAW_HOST_STATE, ChaosGpuHostState.VERTEX_INPUT);

        try {
            bindTextures(texture, emissiveTexture);
            setupFrameShaderState(shader, projectionMatrix);
            return drawPrepared(mesh, texture, emissiveTexture, modelViewMatrix, packedLight, boneLightData, bonePoseData, emissiveMaskData, emissiveStrength, projectionMatrix, shader);
        } finally {
            ChaosGpu.executor().restoreHostState(DRAW_HOST_STATE);
            finishRenderState();
        }
    }

    static boolean drawPrepared(ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, Matrix4f modelViewMatrix, int packedLight, int[] boneLightData, Object bonePoseData, float[] emissiveMaskData, float emissiveStrength, Matrix4f projectionMatrix, ShaderInstance shader) {
        StandardShaderBindings bindings = standardShaderBindings(shader);
        if (!bindings.isComplete()) return false;

        bindings.lightUv().set(packedLight & 0xFFFF, packedLight >>> 16 & 0xFFFF);
        boolean useBoneLightSampler = ChaosGpuLightDataStorage.bindBoneLights(boneLightData);
        bindings.useBoneLightSampler().set(useBoneLightSampler ? 1 : 0);
        bindings.useWorldLightVolume().set(0);
        bindings.boneCount().set(mesh.getIndexedBones().size());
        boolean resolvedBoneBackend = ChaosGpuRenderRuntime.isResolvedBoneBackendActive();
        bindings.boneDataResolved().set(resolvedBoneBackend ? 1 : 0);
        if (bindings.bonePoseBase() != null) {
            bindings.bonePoseBase().set(resolvedBoneBackend ? 0 : ChaosGpuAnimationPoseStorage.poseBaseFor(bonePoseData));
        }
        bindings.emissiveEnabled().set(emissiveTexture != null ? 1 : 0);
        bindings.emissiveStrength().set(emissiveStrength);
        setupModelViewUniform(shader, modelViewMatrix);
        shader.apply();
        if (!ChaosGpuBoneDataStorage.bindForStandardShaders(mesh, bonePoseData, emissiveMaskData)) return false;
        try (ChaosGpuRenderPass pass = ChaosGpu.executor().beginRenderPass("ChaosGpuGeoRenderer.drawPrepared")) {
            mesh.bindGeometry(pass);
            mesh.drawGeometry(pass);
            return !ChaosGpu.executor().failIfErrored("ChaosGpuGeoRenderer.drawPrepared");
        }
    }

    static void setupFrameShaderState(ShaderInstance shader, Matrix4f projectionMatrix) {
        ChaosGpuHostGlobals host = ChaosGpu.executor().hostGlobals();
        for (int i = 0; i < ChaosGpuLayout.HOST_SAMPLER_COUNT; i++) {
            shader.setSampler("Sampler" + i, ChaosGlInterop.id(host.shaderTexture(i)));
        }

        if (shader.PROJECTION_MATRIX != null) shader.PROJECTION_MATRIX.set(projectionMatrix);
        ChaosViewRotation.apply(shader);
        if (shader.TEXTURE_MATRIX != null) shader.TEXTURE_MATRIX.set(TEXTURE_MATRIX_SCRATCH.set(host.textureMatrix()));
        if (shader.COLOR_MODULATOR != null) shader.COLOR_MODULATOR.set(host.shaderColor());
        if (shader.FOG_START != null) shader.FOG_START.set(host.fogStart());
        if (shader.FOG_END != null) shader.FOG_END.set(host.fogEnd());
        if (shader.FOG_COLOR != null) shader.FOG_COLOR.set(host.fogColor());
        if (shader.FOG_SHAPE != null) shader.FOG_SHAPE.set(host.fogShape());
        if (shader.SCREEN_SIZE != null) {
            Minecraft client = Minecraft.getInstance();
            shader.SCREEN_SIZE.set(client.getWindow().getWidth(), client.getWindow().getHeight());
        }
        if (shader.GAME_TIME != null) shader.GAME_TIME.set(host.gameTime());
        setupVanillaShaderLights(shader);
        setupSunDirection(shader);
    }

    static void setupSunDirection(ShaderInstance shader) {
        Uniform sunDirection = shader.getUniform("SunDirection");
        Minecraft client = Minecraft.getInstance();
        if (sunDirection == null || client.level == null) return;

        Vec3 direction = ChaosSunDirection.fromSunAngle(client.level.getSunAngle(RenderUtils.partialTick(client)));
        sunDirection.set((float) direction.x, (float) direction.y, (float) direction.z);
    }

    static void setupVanillaShaderLights(ShaderInstance shader) {
        RenderSystem.setupShaderLights(shader);
    }

    private static void setupModelViewUniform(ShaderInstance shader, Matrix4f modelViewMatrix) {
        if (shader.MODEL_VIEW_MATRIX != null) shader.MODEL_VIEW_MATRIX.set(modelViewMatrix);
    }

    static boolean prepareRenderState(ShaderInstance shader) {
        ChaosGlDebug.drain("ChaosGpuGeoRenderer.prepareRenderState.inherited");
        RenderSystem.setShader(() -> shader);
        ChaosGpu.executor().checkErrors("ChaosGpuGeoRenderer.prepareRenderState.setShader");
        shader.apply();
        ChaosGpu.executor().checkErrors("ChaosGpuGeoRenderer.prepareRenderState.shader.apply");
        Minecraft.getInstance().gameRenderer.lightTexture().turnOnLightLayer();
        ChaosGpu.executor().checkErrors("ChaosGpuGeoRenderer.prepareRenderState.turnOnLightLayer");
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        return !ChaosGpu.executor().failIfErrored("ChaosGpuGeoRenderer.prepareRenderState");
    }

    static void bindTextures(ResourceLocation texture, ResourceLocation emissiveTexture) {
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShaderTexture(1, emissiveTexture != null ? emissiveTexture : texture);
    }

    static void finishRenderState() {
        ChaosGpuBoneDataStorage.unbindSamplers();
        ChaosGpuLightDataStorage.unbindSampler();
        ChaosGpuInstanceDataStorage.unbindSamplers(null);
        ChaosGpuWorldLightVolumeStorage.unbindSamplers();
        ShaderInstance activeShader = ChaosGpu.executor().hostGlobals().activeShader();
        if (activeShader != null) {
            activeShader.clear();
            ChaosGpu.executor().checkErrors("ChaosGpuGeoRenderer.finishRenderState.shader.unbind");
        }
        Minecraft.getInstance().gameRenderer.lightTexture().turnOffLightLayer();
    }

    private static StandardShaderBindings standardShaderBindings(ShaderInstance shader) {
        StandardShaderBindings bindings = STANDARD_SHADER_BINDINGS.get(shader);
        if (bindings != null) return bindings;

        bindings = new StandardShaderBindings(shader.getUniform("LightUV"), shader.getUniform("UseBoneLightSampler"), shader.getUniform("UseWorldLightVolume"), shader.getUniform("BoneCount"), shader.getUniform("BoneDataResolved"), shader.getUniform("BonePoseBase"), shader.getUniform("UseEmissiveLayer"), shader.getUniform("EmissiveStrength"));
        STANDARD_SHADER_BINDINGS.put(shader, bindings);
        return bindings;
    }

    private record StandardShaderBindings(Uniform lightUv, Uniform useBoneLightSampler, Uniform useWorldLightVolume, Uniform boneCount, Uniform boneDataResolved, Uniform bonePoseBase, Uniform emissiveEnabled, Uniform emissiveStrength) {
        private boolean isComplete() {
            return this.lightUv != null && this.useBoneLightSampler != null && this.useWorldLightVolume != null && this.boneCount != null && this.boneDataResolved != null && this.emissiveEnabled != null && this.emissiveStrength != null;
        }
    }
//#endif
}
