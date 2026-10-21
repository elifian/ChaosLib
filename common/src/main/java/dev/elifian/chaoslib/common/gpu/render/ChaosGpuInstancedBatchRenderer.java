package dev.elifian.chaoslib.common.gpu.render;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPrimitive;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuInstanceDataStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuInstancedPoseBatchStorage;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.gpu.shader.ChaosGpuShaderManager;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.gpu.shader.ChaosGpuGeoPipeline;
//$$ import dev.elifian.chaoslib.common.gpu.shader.ChaosGpuRenderTypeState;
//$$ import org.joml.Matrix4fc;
//#else
import com.mojang.blaze3d.shaders.Uniform;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostGlobals;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostState;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlInterop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
//#endif

import java.util.Arrays;
//#if MC < 26.3
import java.util.IdentityHashMap;
import java.util.Map;
//#endif

@ClientOnly
public final class ChaosGpuInstancedBatchRenderer {
    private static final int MAX_INSTANCES_PER_BATCH = 4096;
//#if MC < 26.3
    private static final String[] SHADER_SAMPLER_NAMES = {"Sampler0", "Sampler1", "Sampler2", "Sampler3", "Sampler4", "Sampler5", "Sampler6", "Sampler7", "Sampler8", "Sampler9", "Sampler10", "Sampler11"};
    private static final Map<ShaderInstance, InstancedShaderBindings> SHADER_BINDINGS = new IdentityHashMap<>();
    private static final ChaosGpuHostState DRAW_HOST_STATE = new ChaosGpuHostState();
    private static final Matrix4f TEXTURE_MATRIX_SCRATCH = new Matrix4f();
//#endif
    private static final DrawScratch SCRATCH = new DrawScratch();

    private ChaosGpuInstancedBatchRenderer() {
    }

    public static boolean isWorldDrawAvailable() {
        return isInstancedShaderAvailable() && ChaosGpuRenderRuntime.isInstancedWorldDrawSupported() && ChaosGpuRenderRuntime.isGpuPathSupported();
    }

    private static boolean isInstancedShaderAvailable() {
//#if MC >= 26.3
        //$$ return true;
//#else
        return ChaosGpuShaderManager.getGeoInstancedShader() != null;
//#endif
    }

//#if MC >= 26.3
    //$$ public static boolean draw(Batch batch, Matrix4f projectionMatrix, Matrix4fc textureMatrix) {
        //$$ return draw(batch.renderLayer(), batch.mesh(), batch.texture(), batch.emissiveTexture(), batch.modelViewMatrixChunks(), batch.packedLightChunks(), batch.boneLightChunks(), batch.emissiveStrengthChunks(), batch.shaderColorChunks(), batch.bonePoseDataChunks(), batch.emissiveMaskDataChunks(), batch.instanceCount(), projectionMatrix, textureMatrix);
    //$$ }
//#else
    public static boolean draw(Batch batch, Matrix4f projectionMatrix) {
        return draw(batch.renderLayer(), batch.mesh(), batch.texture(), batch.emissiveTexture(), batch.modelViewMatrixChunks(), batch.packedLightChunks(), batch.boneLightChunks(), batch.emissiveStrengthChunks(), batch.shaderColorChunks(), batch.bonePoseDataChunks(), batch.emissiveMaskDataChunks(), batch.instanceCount(), projectionMatrix);
    }
//#endif

//#if MC >= 26.3
    //$$ public static boolean draw(RenderType renderLayer, ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, float[][] modelViewMatrixChunks, int[][] packedLightChunks, int[][][] boneLightChunks, float[][] emissiveStrengthChunks, float[][] instanceColorChunks, Object[][] bonePoseDataChunks, float[][][] emissiveMaskDataChunks, int instanceCount, Matrix4f projectionMatrix, Matrix4fc textureMatrix) {
        //$$ ChaosGpuGeoPipeline pipeline = ChaosGpuShaderManager.getGeoInstancedPipeline();
        //$$ if (!isDrawable(mesh, instanceCount)) return false;
        //$$ boolean useEmissiveLayer = emissiveTexture != null;
        //$$ boolean useBoneLightSampler = hasCompleteBoneLightData(boneLightChunks, instanceCount);
        //$$ return drawBatches(pipeline, renderLayer, mesh, texture, emissiveTexture, projectionMatrix, textureMatrix, modelViewMatrixChunks, packedLightChunks, boneLightChunks, emissiveStrengthChunks, instanceColorChunks, bonePoseDataChunks, emissiveMaskDataChunks, instanceCount, useBoneLightSampler, useEmissiveLayer);
    //$$ }
//#else
    public static boolean draw(RenderType renderLayer, ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, float[][] modelViewMatrixChunks, int[][] packedLightChunks, int[][][] boneLightChunks, float[][] emissiveStrengthChunks, float[][] instanceColorChunks, Object[][] bonePoseDataChunks, float[][][] emissiveMaskDataChunks, int instanceCount, Matrix4f projectionMatrix) {
        ShaderInstance shader = ChaosGpuShaderManager.getGeoInstancedShader();

        if (shader == null) {
            logFailure("shader-null", mesh, "instanced shader is null");
            return false;
        }
        if (!isDrawable(mesh, instanceCount)) return false;

        InstancedShaderBindings bindings = shaderBindings(shader);
        if (!bindings.complete()) {
            logMissingCoreUniforms(mesh, bindings);
            return false;
        }

        if (!ChaosGpuGeoRenderer.prepareRenderState(shader)) {
            ChaosGpuGeoRenderer.finishRenderState();
            return false;
        }
        ChaosGpu.executor().captureHostState(DRAW_HOST_STATE, ChaosGpuHostState.VERTEX_INPUT);

        try {
            renderLayer.setupRenderState();
            shader.apply();
            bindings.boneCount().set(mesh.getIndexedBones().size());
            bindings.boneDataResolved().set(0);
            ChaosGpuGeoRenderer.bindTextures(texture, emissiveTexture);
            boolean useEmissiveLayer = emissiveTexture != null;
            bindings.useEmissiveLayer().set(useEmissiveLayer ? 1 : 0);
            setupCommonShaderUniforms(shader, projectionMatrix);
            boolean useWorldLightVolume = false;
            boolean useBoneLightSampler = hasCompleteBoneLightData(boneLightChunks, instanceCount);
            bindings.useWorldLightVolume().set(0);
            bindings.useBoneLightSampler().set(useBoneLightSampler ? 1 : 0);
            shader.apply();
            if (ChaosGpu.executor().failIfErrored("ChaosGpuInstancedBatchRenderer.draw.setup")) return false;
            return drawBatches(mesh, bindings.instanceBase(), modelViewMatrixChunks, packedLightChunks, boneLightChunks, emissiveStrengthChunks, instanceColorChunks, bonePoseDataChunks, emissiveMaskDataChunks, instanceCount, useBoneLightSampler && !useWorldLightVolume, useEmissiveLayer);
        } finally {
            renderLayer.clearRenderState();
            shader.clear();
            ChaosGpu.executor().checkErrors("ChaosGpuInstancedBatchRenderer.draw.shader.unbind");
            ChaosGpu.executor().restoreHostState(DRAW_HOST_STATE);
            ChaosGpuGeoRenderer.finishRenderState();
        }
    }
//#endif

    private static boolean isDrawable(ChaosGpuGeoMesh mesh, int instanceCount) {
        if (!mesh.hasInstancedGeometry()) {
            logFailure("mesh-no-instanced-geometry", mesh, "mesh has no instanced geometry");
            return false;
        }
        if (instanceCount < 1) {
            logFailure("empty-batch", mesh, "batch has no instances");
            return false;
        }
        if (!ChaosGpuRenderRuntime.isInstancedWorldDrawSupported()) {
            logFailure("instancing-unsupported", mesh, "instanced world draw is not supported");
            return false;
        }
        if (!ChaosGpuRenderRuntime.isGpuPathSupported()) {
            logFailure("gpu-path-unsupported", mesh, "gpu path is not supported");
            return false;
        }
        return true;
    }

//#if MC < 26.3
    private static void setupCommonShaderUniforms(ShaderInstance shader, Matrix4f projectionMatrix) {
        ChaosGpuHostGlobals host = ChaosGpu.executor().hostGlobals();
        for (int i = 0; i < SHADER_SAMPLER_NAMES.length; i++) {
            shader.setSampler(SHADER_SAMPLER_NAMES[i], ChaosGlInterop.id(host.shaderTexture(i)));
        }

        if (shader.PROJECTION_MATRIX != null) shader.PROJECTION_MATRIX.set(projectionMatrix);
        ChaosViewRotation.apply(shader);
        if (shader.TEXTURE_MATRIX != null) shader.TEXTURE_MATRIX.set(TEXTURE_MATRIX_SCRATCH.set(host.textureMatrix()));
        if (shader.COLOR_MODULATOR != null) shader.COLOR_MODULATOR.set(1.0f, 1.0f, 1.0f, 1.0f);
        if (shader.FOG_START != null) shader.FOG_START.set(host.fogStart());
        if (shader.FOG_END != null) shader.FOG_END.set(host.fogEnd());
        if (shader.FOG_COLOR != null) shader.FOG_COLOR.set(host.fogColor());
        if (shader.FOG_SHAPE != null) shader.FOG_SHAPE.set(host.fogShape());
        if (shader.SCREEN_SIZE != null) {
            Minecraft client = Minecraft.getInstance();
            shader.SCREEN_SIZE.set(client.getWindow().getWidth(), client.getWindow().getHeight());
        }
        ChaosGpuGeoRenderer.setupVanillaShaderLights(shader);
        ChaosGpuGeoRenderer.setupSunDirection(shader);
    }
//#endif

//#if MC >= 26.3
    //$$ private static boolean drawBatches(ChaosGpuGeoPipeline pipeline, RenderType renderLayer, ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, Matrix4f projectionMatrix, Matrix4fc textureMatrix, float[][] modelViewMatrixChunks, int[][] packedLightChunks, int[][][] boneLightChunks, float[][] emissiveStrengthChunks, float[][] instanceColorChunks, Object[][] bonePoseDataChunks, float[][][] emissiveMaskDataChunks, int instanceCount, boolean useBoneLights, boolean useEmissiveLayer) {
        //$$ int instanceBase = uploadInstanceData(mesh, modelViewMatrixChunks, packedLightChunks, boneLightChunks, emissiveStrengthChunks, instanceColorChunks, bonePoseDataChunks, emissiveMaskDataChunks, instanceCount, useBoneLights, useEmissiveLayer);
        //$$ if (instanceBase < 0) return false;
//$$
        //$$ try (ChaosGpuRenderPass pass = pipeline.begin("ChaosGpuInstancedBatchRenderer.drawBatches", ChaosGpuRenderTypeState.of(renderLayer), projectionMatrix, textureMatrix)) {
            //$$ pipeline.bindTextures(pass, texture, emissiveTexture);
            //$$ pipeline.setColor(pass, 1.0f, 1.0f, 1.0f, 1.0f);
            //$$ pipeline.setLight(pass, 0, useBoneLights);
            //$$ pipeline.setSkeleton(pass, mesh.getIndexedBones().size(), false, 0);
            //$$ pipeline.setEmissive(pass, useEmissiveLayer, 1.0f);
            //$$ mesh.bindInstancedGeometry(pass);
            //$$ ChaosGpuInstanceDataStorage.bindForInstancedShaders(pass, ChaosGpuInstancedPoseBatchStorage.getPoseTextureId());
            //$$ for (int offset = 0; offset < instanceCount; offset += MAX_INSTANCES_PER_BATCH) {
                //$$ pipeline.setInstanceBase(pass, instanceBase + offset);
                //$$ pass.drawInstanced(ChaosGpuPrimitive.TRIANGLES, 0, mesh.getInstancedVertexCount(), Math.min(MAX_INSTANCES_PER_BATCH, instanceCount - offset));
                //$$ if (ChaosGpu.executor().failIfErrored("ChaosGpuInstancedBatchRenderer.drawBatches.drawArraysInstanced")) {
                    //$$ return false;
                //$$ }
            //$$ }
        //$$ }
//$$
        //$$ return true;
    //$$ }
//#else
    private static boolean drawBatches(ChaosGpuGeoMesh mesh, Uniform instanceBaseUniform, float[][] modelViewMatrixChunks, int[][] packedLightChunks, int[][][] boneLightChunks, float[][] emissiveStrengthChunks, float[][] instanceColorChunks, Object[][] bonePoseDataChunks, float[][][] emissiveMaskDataChunks, int instanceCount, boolean useBoneLights, boolean useEmissiveLayer) {
        int instanceBase = uploadInstanceData(mesh, modelViewMatrixChunks, packedLightChunks, boneLightChunks, emissiveStrengthChunks, instanceColorChunks, bonePoseDataChunks, emissiveMaskDataChunks, instanceCount, useBoneLights, useEmissiveLayer);
        if (instanceBase < 0) return false;

        try (ChaosGpuRenderPass pass = ChaosGpu.executor().beginRenderPass("ChaosGpuInstancedBatchRenderer.drawBatches")) {
            mesh.bindInstancedGeometry(pass);
            ChaosGpuInstanceDataStorage.bindForInstancedShaders(pass, ChaosGpuInstancedPoseBatchStorage.getPoseTextureId());
            for (int offset = 0; offset < instanceCount; offset += MAX_INSTANCES_PER_BATCH) {
                instanceBaseUniform.set(instanceBase + offset);
                instanceBaseUniform.upload();
                pass.drawInstanced(ChaosGpuPrimitive.TRIANGLES, 0, mesh.getInstancedVertexCount(), Math.min(MAX_INSTANCES_PER_BATCH, instanceCount - offset));
                if (ChaosGpu.executor().failIfErrored("ChaosGpuInstancedBatchRenderer.drawBatches.drawArraysInstanced")) {
                    return false;
                }
            }
        }

        return true;
    }
//#endif

    private static int uploadInstanceData(ChaosGpuGeoMesh mesh, float[][] modelViewMatrixChunks, int[][] packedLightChunks, int[][][] boneLightChunks, float[][] emissiveStrengthChunks, float[][] instanceColorChunks, Object[][] bonePoseDataChunks, float[][][] emissiveMaskDataChunks, int instanceCount, boolean useBoneLights, boolean useEmissiveLayer) {
        DrawScratch scratch = SCRATCH;
        scratch.ensureInstances(instanceCount);
        float[] matrices = flatten(modelViewMatrixChunks, instanceCount, ChaosGpuLayout.MAT4_FLOATS, scratch.matrices);
        float[] instanceColors = flatten(instanceColorChunks, instanceCount, ChaosGpuLayout.VEC4_FLOATS, scratch.instanceColors);
        int[] packedLight = flatten(packedLightChunks, instanceCount, 1, scratch.packedLight);
        Object[] poses = flatten(bonePoseDataChunks, instanceCount, 1, scratch.poses);
        int boneLightCount = useBoneLights ? packBoneLights(scratch, boneLightChunks, instanceCount) : 0;
        int emissiveMaskCount = 0;
        float[] emissiveStrength = null;
        if (useEmissiveLayer) {
            emissiveMaskCount = packEmissiveMasks(scratch, emissiveMaskDataChunks, instanceCount);
            emissiveStrength = flatten(emissiveStrengthChunks, instanceCount, 1, scratch.emissiveStrength);
        }

        boolean posesBuilt;
        try {
            posesBuilt = ChaosGpuInstancedPoseBatchStorage.buildLocalPoseBatch(mesh, poses, instanceCount, scratch.poseBase);
        } finally {
            if (poses == scratch.poses) Arrays.fill(scratch.poses, 0, instanceCount, null);
        }
        if (!posesBuilt) {
            logFailure("bind-pose-batch-failed", mesh, "buildLocalPoseBatch returned false");
            return -1;
        }
        int instanceBase = ChaosGpuInstanceDataStorage.uploadInstances(instanceCount, packedLight, scratch.poseBase, matrices, instanceColors, useBoneLights ? scratch.boneLights : null, boneLightCount, useBoneLights ? scratch.lightBase : null, instanceCount, emissiveStrength, useEmissiveLayer ? scratch.emissiveMasks : null, emissiveMaskCount, useEmissiveLayer ? scratch.emissiveBase : null);
        if (instanceBase < 0) {
            logFailure("bind-instance-data-failed", mesh, "uploadInstances returned no instance base");
            return -1;
        }
        if (ChaosGpu.executor().failIfErrored("ChaosGpuInstancedBatchRenderer.drawBatches.upload")) return -1;
        return instanceBase;
    }

    private static <T> T flatten(T[] chunks, int instanceCount, int stride, T target) {
        if (instanceCount <= MAX_INSTANCES_PER_BATCH) return chunks[0];
        for (int chunk = 0, offset = 0; offset < instanceCount; chunk++, offset += MAX_INSTANCES_PER_BATCH) {
            int count = Math.min(MAX_INSTANCES_PER_BATCH, instanceCount - offset);
            System.arraycopy(chunks[chunk], 0, target, offset * stride, count * stride);
        }
        return target;
    }

    private static int packBoneLights(DrawScratch scratch, int[][][] boneLightChunks, int instanceCount) {
        int lightCount = 0;
        for (int i = 0; i < instanceCount; i++) {
            scratch.lightBase[i] = lightCount;
            lightCount += boneLightChunks[i / MAX_INSTANCES_PER_BATCH][i % MAX_INSTANCES_PER_BATCH].length;
        }
        if (scratch.boneLights.length < lightCount) scratch.boneLights = new int[lightCount];
        for (int i = 0; i < instanceCount; i++) {
            int[] boneLights = boneLightChunks[i / MAX_INSTANCES_PER_BATCH][i % MAX_INSTANCES_PER_BATCH];
            System.arraycopy(boneLights, 0, scratch.boneLights, scratch.lightBase[i], boneLights.length);
        }
        return lightCount;
    }

    private static int packEmissiveMasks(DrawScratch scratch, float[][][] emissiveMaskDataChunks, int instanceCount) {
        int maskCount = 0;
        for (int i = 0; i < instanceCount; i++) {
            scratch.emissiveBase[i] = maskCount;
            maskCount += emissiveMaskDataChunks[i / MAX_INSTANCES_PER_BATCH][i % MAX_INSTANCES_PER_BATCH].length;
        }
        if (scratch.emissiveMasks.length < maskCount) scratch.emissiveMasks = new float[maskCount];
        for (int i = 0; i < instanceCount; i++) {
            float[] mask = emissiveMaskDataChunks[i / MAX_INSTANCES_PER_BATCH][i % MAX_INSTANCES_PER_BATCH];
            System.arraycopy(mask, 0, scratch.emissiveMasks, scratch.emissiveBase[i], mask.length);
        }
        return maskCount;
    }

    private static boolean hasCompleteBoneLightData(int[][][] boneLightChunks, int instanceCount) {
        if (boneLightChunks == null) return false;
        int remaining = instanceCount;
        for (int[][] chunk : boneLightChunks) {
            if (remaining <= 0) break;
            if (chunk == null) return false;

            int instancesInChunk = Math.min(MAX_INSTANCES_PER_BATCH, remaining);
            if (chunk.length < instancesInChunk) return false;
            for (int i = 0; i < instancesInChunk; i++) {
                if (chunk[i] == null) return false;
            }
            remaining -= instancesInChunk;
        }
        return remaining == 0;
    }

    private static void logFailure(String key, ChaosGpuGeoMesh mesh, String message) {
    }

//#if MC < 26.3
    private static InstancedShaderBindings shaderBindings(ShaderInstance shader) {
        InstancedShaderBindings bindings = SHADER_BINDINGS.get(shader);
        if (bindings != null) return bindings;

        bindings = new InstancedShaderBindings(shader.getUniform("BoneCount"), shader.getUniform("BoneDataResolved"), shader.getUniform("UseBoneLightSampler"), shader.getUniform("UseWorldLightVolume"), shader.getUniform("UseEmissiveLayer"), shader.getUniform("ChaosInstanceBase"));
        SHADER_BINDINGS.put(shader, bindings);
        return bindings;
    }

    private static void logMissingCoreUniforms(ChaosGpuGeoMesh mesh, InstancedShaderBindings bindings) {
        logFailure("missing-core-uniforms", mesh, "missing core uniforms boneCount=%s boneDataResolved=%s useBoneLightSampler=%s " + "useWorldLightVolume=%s useEmissiveLayer=%s instanceBase=%s".formatted(bindings.boneCount() != null, bindings.boneDataResolved() != null, bindings.useBoneLightSampler() != null, bindings.useWorldLightVolume() != null, bindings.useEmissiveLayer() != null, bindings.instanceBase() != null));
    }
//#endif

    public record Batch(RenderType renderLayer, ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, float[][] modelViewMatrixChunks, int[][] packedLightChunks, int[][][] boneLightChunks, float[][] emissiveStrengthChunks, float[][] shaderColorChunks, Object[][] bonePoseDataChunks, float[][][] emissiveMaskDataChunks, int instanceCount) {
    }

    private static final class DrawScratch {
        private float[] matrices = new float[0];
        private float[] instanceColors = new float[0];
        private float[] emissiveStrength = new float[0];
        private int[] packedLight = new int[0];
        private int[] poseBase = new int[0];
        private int[] lightBase = new int[0];
        private int[] emissiveBase = new int[0];
        private Object[] poses = new Object[0];
        private int[] boneLights = new int[0];
        private float[] emissiveMasks = new float[0];

        private void ensureInstances(int instanceCount) {
            if (this.poseBase.length >= instanceCount) return;
            int capacity = Math.max(instanceCount, this.poseBase.length << 1);
            this.matrices = new float[capacity * ChaosGpuLayout.MAT4_FLOATS];
            this.instanceColors = new float[capacity * ChaosGpuLayout.VEC4_FLOATS];
            this.emissiveStrength = new float[capacity];
            this.packedLight = new int[capacity];
            this.poseBase = new int[capacity];
            this.lightBase = new int[capacity];
            this.emissiveBase = new int[capacity];
            this.poses = new Object[capacity];
        }
    }

//#if MC < 26.3
    private record InstancedShaderBindings(Uniform boneCount, Uniform boneDataResolved, Uniform useBoneLightSampler, Uniform useWorldLightVolume, Uniform useEmissiveLayer, Uniform instanceBase) {
        private boolean complete() {
            return this.boneCount != null && this.boneDataResolved != null && this.useBoneLightSampler != null && this.useWorldLightVolume != null && this.useEmissiveLayer != null && this.instanceBase != null;
        }
    }
//#endif
}
