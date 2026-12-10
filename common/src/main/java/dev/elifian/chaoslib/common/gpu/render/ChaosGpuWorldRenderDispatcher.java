package dev.elifian.chaoslib.common.gpu.render;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostGlobals;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuAnimationPoseStorage;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.gpu.shader.ChaosGpuShaderManager;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.ClientServices;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.util.*;
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
//$$ import dev.elifian.chaoslib.common.gpu.shader.ChaosGpuGeoPipeline;
//$$ import dev.elifian.chaoslib.common.gpu.shader.ChaosGpuRenderTypeState;
//#else
import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostState;
import net.minecraft.client.renderer.ShaderInstance;
//#endif

@ClientOnly
public final class ChaosGpuWorldRenderDispatcher {
    private static final Map<BatchKey, BatchAccumulator> BATCHES = new LinkedHashMap<>();
    private static final Map<BatchKey, Integer> BATCH_COUNTS = new LinkedHashMap<>();
    private static final List<BatchAccumulator> ORDERED_BATCHES = new ArrayList<>();
    private static final Deque<BatchAccumulator> BATCH_POOL = new ArrayDeque<>();
    private static final Matrix4f IMMEDIATE_PROJECTION_MATRIX = new Matrix4f();
    private static boolean registered;
    private static BatchAccumulator lastBatch;
    private static BatchAccumulator secondLastBatch;
    private static boolean worldRenderActive;

    private ChaosGpuWorldRenderDispatcher() {
    }

    public static void beginWorldRender() {
        worldRenderActive = true;
    }

    public static void endWorldRender() {
        worldRenderActive = false;
    }

    private static boolean isGeoShaderUnavailable() {
//#if MC >= 26.3
        //$$ return false;
//#else
        return ChaosGpuShaderManager.getGeoShader() == null;
//#endif
    }

    public static void register() {
        if (registered) return;

        registered = true;
        ClientServices.RENDER_EVENTS.registerWorldRenderStageListener(ChaosGpuWorldRenderDispatcher::onWorldRenderStage);
    }

    public static boolean enqueue(RenderType renderLayer, ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, Matrix4f modelViewMatrix, int packedLight, int[] boneLightData, Object boneMatrixData, float[] emissiveMaskData, float emissiveStrength) {
        return enqueue(renderLayer, mesh, texture, emissiveTexture, modelViewMatrix, packedLight, boneLightData, boneMatrixData, emissiveMaskData, emissiveStrength, OverlayTexture.NO_OVERLAY, 1.0f);
    }

    public static boolean enqueue(RenderType renderLayer, ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, Matrix4f poseMatrix, int packedLight, int[] boneLightData, Object boneMatrixData, float[] emissiveMaskData, float emissiveStrength, int packedOverlay, float shaderColorScale) {
        ChaosGpuHostGlobals host = ChaosGpu.executor().hostGlobals();
        Matrix4f modelViewMatrix = ENQUEUE_MODEL_VIEW.set(host.modelViewMatrix()).mul(poseMatrix);
        if (isGeoShaderUnavailable()) return false;
        if (mesh == null || mesh.getInstancedVertexCount() <= 0) return true;
        if (!worldRenderActive) return drawImmediate(mesh, texture, emissiveTexture, modelViewMatrix, packedLight, boneLightData, boneMatrixData, emissiveMaskData, emissiveStrength);
        return enqueueWorld(host, renderLayer, mesh, texture, emissiveTexture, modelViewMatrix, packedLight, packedOverlay, boneLightData, boneMatrixData, emissiveMaskData, emissiveStrength, shaderColorScale);
    }

    private static boolean enqueueWorld(ChaosGpuHostGlobals host, RenderType renderLayer, ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, Matrix4f modelViewMatrix, int packedLight, int packedOverlay, int[] boneLightData, Object boneMatrixData, float[] emissiveMaskData, float emissiveStrength, float shaderColorScale) {
        float[] currentShaderColor = host.shaderColor();
        float shaderColorRed = currentShaderColor[0] * shaderColorScale;
        float shaderColorGreen = currentShaderColor[1] * shaderColorScale;
        float shaderColorBlue = currentShaderColor[2] * shaderColorScale;
        float shaderColorAlpha = currentShaderColor[3];
        Matrix4fc currentTextureMatrix = host.textureMatrix();
        if (lastBatch != null && lastBatch.matches(renderLayer, mesh, texture, emissiveTexture, shaderColorScale, currentTextureMatrix)) {
            lastBatch.add(modelViewMatrix, packedLight, packedOverlay, boneLightData, boneMatrixData, emissiveMaskData, emissiveStrength, shaderColorRed, shaderColorGreen, shaderColorBlue, shaderColorAlpha);
            return true;
        }
        if (secondLastBatch != null && secondLastBatch.matches(renderLayer, mesh, texture, emissiveTexture, shaderColorScale, currentTextureMatrix)) {
            BatchAccumulator hit = secondLastBatch;
            secondLastBatch = lastBatch;
            lastBatch = hit;
            hit.add(modelViewMatrix, packedLight, packedOverlay, boneLightData, boneMatrixData, emissiveMaskData, emissiveStrength, shaderColorRed, shaderColorGreen, shaderColorBlue, shaderColorAlpha);
            return true;
        }

        Matrix4f textureMatrix = new Matrix4f(currentTextureMatrix);
        BatchKey key = new BatchKey(renderLayer, mesh, texture, emissiveTexture, shaderColorScale, textureMatrix);
        int batchThreshold = batchingThresholdFor(mesh, boneLightData, boneMatrixData, emissiveMaskData);
        if (batchThreshold > 1 && BATCH_COUNTS.merge(key, 1, Integer::sum) < batchThreshold) {
            BatchAccumulator batch = acquireBatch(renderLayer, mesh, texture, emissiveTexture, shaderColorScale, textureMatrix);
            batch.add(modelViewMatrix, packedLight, packedOverlay, boneLightData, boneMatrixData, emissiveMaskData, emissiveStrength, shaderColorRed, shaderColorGreen, shaderColorBlue, shaderColorAlpha);
            ORDERED_BATCHES.add(batch);
            lastBatch = null;
            secondLastBatch = null;
            return true;
        }

        BatchAccumulator batch = BATCHES.get(key);
        if (batch == null) {
            batch = acquireBatch(renderLayer, mesh, texture, emissiveTexture, shaderColorScale, textureMatrix);
            BATCHES.put(key, batch);
            ORDERED_BATCHES.add(batch);
        }

        batch.add(modelViewMatrix, packedLight, packedOverlay, boneLightData, boneMatrixData, emissiveMaskData, emissiveStrength, shaderColorRed, shaderColorGreen, shaderColorBlue, shaderColorAlpha);
        secondLastBatch = lastBatch;
        lastBatch = batch;
        return true;
    }

    public static void invalidateQueuedBatches() {
        clearQueuedData();
    }

    private static int batchingThresholdFor(ChaosGpuGeoMesh mesh, @Nullable int[] boneLightData, @Nullable Object bonePoseData, @Nullable float[] emissiveMaskData) {
        if (mesh.getInstancedVertexCount() >= 64) return 1;
        if (boneLightData != null || bonePoseData != null || emissiveMaskData != null) return 1;
        return 2;
    }

    private static void clearQueuedData() {
        for (BatchAccumulator batch : ORDERED_BATCHES) {
            batch.reset();
            BATCH_POOL.addLast(batch);
        }
        BATCHES.clear();
        BATCH_COUNTS.clear();
        ORDERED_BATCHES.clear();
        lastBatch = null;
        secondLastBatch = null;
    }

    private static BatchAccumulator acquireBatch(RenderType renderLayer, ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, float shaderColorScale, Matrix4f textureMatrix) {
        BatchAccumulator batch = BATCH_POOL.pollFirst();
        if (batch == null) batch = new BatchAccumulator();
        batch.init(renderLayer, mesh, texture, emissiveTexture, shaderColorScale, textureMatrix);
        return batch;
    }

    private static final Matrix4f ENQUEUE_MODEL_VIEW = new Matrix4f();

    private static final class BatchAccumulator {
        private static final int INITIAL_CHUNK_CAPACITY = 4;
        private static final int INSTANCED_BATCH_SIZE = 4096;
        private static final int MATRIX_FLOATS = 16;
        private static final ThreadLocal<Matrix4f> TEMP_MATRIX = ThreadLocal.withInitial(Matrix4f::new);
        private RenderType renderLayer;
        private ChaosGpuGeoMesh mesh;
        private ResourceLocation texture;
        private ResourceLocation emissiveTexture;
        private float shaderColorScale = 1.0f;
        private final Matrix4f textureMatrix = new Matrix4f();
        private float[][] modelViewMatrixChunks = new float[INITIAL_CHUNK_CAPACITY][];
        private int[][] packedLightChunks = new int[INITIAL_CHUNK_CAPACITY][];
        private int[][] packedOverlayChunks = new int[INITIAL_CHUNK_CAPACITY][];
        private int[][][] boneLightChunks = new int[INITIAL_CHUNK_CAPACITY][][];
        private float[][] emissiveStrengthChunks = new float[INITIAL_CHUNK_CAPACITY][];
        private Object[][] bonePoseDataChunks = new Object[INITIAL_CHUNK_CAPACITY][];
        private float[][][] emissiveMaskDataChunks = new float[INITIAL_CHUNK_CAPACITY][][];
        private float[][] shaderColorChunks = new float[INITIAL_CHUNK_CAPACITY][];
        private int size;

        private BatchAccumulator() {
        }

        private void init(RenderType renderLayer, ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, float shaderColorScale, Matrix4f textureMatrix) {
            this.renderLayer = renderLayer;
            this.mesh = mesh;
            this.texture = texture;
            this.emissiveTexture = emissiveTexture;
            this.shaderColorScale = shaderColorScale;
            this.textureMatrix.set(textureMatrix);
            this.size = 0;
        }

        private void add(Matrix4f modelViewMatrix, int packedLight, int packedOverlay, int[] boneLightData, Object bonePoseData, float[] emissiveMaskData, float emissiveStrength, float shaderColorRed, float shaderColorGreen, float shaderColorBlue, float shaderColorAlpha) {
            int chunkIndex = this.size / INSTANCED_BATCH_SIZE;
            if (chunkIndex == this.modelViewMatrixChunks.length) this.growChunkArrays();

            this.allocateMissingChunks(chunkIndex);
            float[] chunk = this.modelViewMatrixChunks[chunkIndex];
            int[] packedLightChunk = this.packedLightChunks[chunkIndex];
            int[] packedOverlayChunk = this.packedOverlayChunks[chunkIndex];
            int[][] boneLightChunk = this.boneLightChunks[chunkIndex];
            float[] emissiveStrengthChunk = this.emissiveStrengthChunks[chunkIndex];
            Object[] bonePoseChunk = this.bonePoseDataChunks[chunkIndex];
            float[][] emissiveMaskChunk = this.emissiveMaskDataChunks[chunkIndex];
            float[] shaderColorChunk = this.shaderColorChunks[chunkIndex];

            int instanceOffset = this.size % INSTANCED_BATCH_SIZE;
            int offset = instanceOffset * MATRIX_FLOATS;
            modelViewMatrix.get(chunk, offset);
            packedLightChunk[instanceOffset] = packedLight;
            packedOverlayChunk[instanceOffset] = packedOverlay;
            boneLightChunk[instanceOffset] = boneLightData;
            emissiveStrengthChunk[instanceOffset] = emissiveStrength;
            bonePoseChunk[instanceOffset] = bonePoseData;
            emissiveMaskChunk[instanceOffset] = emissiveMaskData;
            int colorOffset = instanceOffset * 4;
            shaderColorChunk[colorOffset] = shaderColorRed;
            shaderColorChunk[colorOffset + 1] = shaderColorGreen;
            shaderColorChunk[colorOffset + 2] = shaderColorBlue;
            shaderColorChunk[colorOffset + 3] = shaderColorAlpha;
            this.size++;
        }

        private void growChunkArrays() {
            int capacity = this.modelViewMatrixChunks.length << 1;
            this.modelViewMatrixChunks = Arrays.copyOf(this.modelViewMatrixChunks, capacity);
            this.packedLightChunks = Arrays.copyOf(this.packedLightChunks, capacity);
            this.packedOverlayChunks = Arrays.copyOf(this.packedOverlayChunks, capacity);
            this.boneLightChunks = Arrays.copyOf(this.boneLightChunks, capacity);
            this.emissiveStrengthChunks = Arrays.copyOf(this.emissiveStrengthChunks, capacity);
            this.bonePoseDataChunks = Arrays.copyOf(this.bonePoseDataChunks, capacity);
            this.emissiveMaskDataChunks = Arrays.copyOf(this.emissiveMaskDataChunks, capacity);
            this.shaderColorChunks = Arrays.copyOf(this.shaderColorChunks, capacity);
        }

        private void allocateMissingChunks(int chunkIndex) {
            if (this.modelViewMatrixChunks[chunkIndex] == null) {
                this.modelViewMatrixChunks[chunkIndex] = new float[INSTANCED_BATCH_SIZE * MATRIX_FLOATS];
            }
            if (this.packedLightChunks[chunkIndex] == null) {
                this.packedLightChunks[chunkIndex] = new int[INSTANCED_BATCH_SIZE];
            }
            if (this.packedOverlayChunks[chunkIndex] == null) {
                this.packedOverlayChunks[chunkIndex] = new int[INSTANCED_BATCH_SIZE];
            }
            if (this.boneLightChunks[chunkIndex] == null) {
                this.boneLightChunks[chunkIndex] = new int[INSTANCED_BATCH_SIZE][];
            }
            if (this.emissiveStrengthChunks[chunkIndex] == null) {
                this.emissiveStrengthChunks[chunkIndex] = new float[INSTANCED_BATCH_SIZE];
            }
            if (this.bonePoseDataChunks[chunkIndex] == null) {
                this.bonePoseDataChunks[chunkIndex] = new Object[INSTANCED_BATCH_SIZE];
            }
            if (this.emissiveMaskDataChunks[chunkIndex] == null) {
                this.emissiveMaskDataChunks[chunkIndex] = new float[INSTANCED_BATCH_SIZE][];
            }
            if (this.shaderColorChunks[chunkIndex] == null) {
                this.shaderColorChunks[chunkIndex] = new float[INSTANCED_BATCH_SIZE * 4];
            }
        }

        private void reset() {
            int usedChunks = (this.size + INSTANCED_BATCH_SIZE - 1) / INSTANCED_BATCH_SIZE;
            for (int chunkIndex = 0; chunkIndex < usedChunks; chunkIndex++) {
                int entries = chunkIndex == usedChunks - 1 ? ((this.size - 1) % INSTANCED_BATCH_SIZE) + 1 : INSTANCED_BATCH_SIZE;
                int[][] boneLightChunk = this.boneLightChunks[chunkIndex];
                if (boneLightChunk != null) Arrays.fill(boneLightChunk, 0, entries, null);
                Object[] bonePoseChunk = this.bonePoseDataChunks[chunkIndex];
                if (bonePoseChunk != null) Arrays.fill(bonePoseChunk, 0, entries, null);
                float[][] emissiveMaskChunk = this.emissiveMaskDataChunks[chunkIndex];
                if (emissiveMaskChunk != null) Arrays.fill(emissiveMaskChunk, 0, entries, null);
            }

            this.renderLayer = null;
            this.mesh = null;
            this.texture = null;
            this.emissiveTexture = null;
            this.shaderColorScale = 1.0f;
            this.textureMatrix.identity();
            this.size = 0;
        }

        private ChaosGpuGeoMesh mesh() {
            return this.mesh;
        }

        private ResourceLocation texture() {
            return this.texture;
        }

        private ResourceLocation emissiveTexture() {
            return this.emissiveTexture;
        }

        private Matrix4f textureMatrix() {
            return this.textureMatrix;
        }

        private boolean matches(RenderType renderLayer, ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, float shaderColorScale, Matrix4fc textureMatrix) {
            return this.renderLayer == renderLayer && this.mesh == mesh && Objects.equals(this.texture, texture) && Objects.equals(this.emissiveTexture, emissiveTexture) && Float.compare(this.shaderColorScale, shaderColorScale) == 0 && this.textureMatrix.equals(textureMatrix);
        }

        private int size() {
            return this.size;
        }

        private Matrix4f modelViewMatrix(int index) {
            float[] chunk = this.modelViewMatrixChunks[index / INSTANCED_BATCH_SIZE];
            int offset = (index % INSTANCED_BATCH_SIZE) * MATRIX_FLOATS;
            return TEMP_MATRIX.get().set(chunk, offset);
        }

        private int packedLight(int index) {
            int[] chunk = this.packedLightChunks[index / INSTANCED_BATCH_SIZE];
            return chunk[index % INSTANCED_BATCH_SIZE];
        }

        private float emissiveStrength(int index) {
            float[] chunk = this.emissiveStrengthChunks[index / INSTANCED_BATCH_SIZE];
            return chunk[index % INSTANCED_BATCH_SIZE];
        }

        private int packedOverlay(int index) {
            int[] chunk = this.packedOverlayChunks[index / INSTANCED_BATCH_SIZE];
            return chunk[index % INSTANCED_BATCH_SIZE];
        }

        private float shaderColorRed(int index) {
            float[] chunk = this.shaderColorChunks[index / INSTANCED_BATCH_SIZE];
            return chunk[(index % INSTANCED_BATCH_SIZE) * 4];
        }

        private float shaderColorGreen(int index) {
            float[] chunk = this.shaderColorChunks[index / INSTANCED_BATCH_SIZE];
            return chunk[(index % INSTANCED_BATCH_SIZE) * 4 + 1];
        }

        private float shaderColorBlue(int index) {
            float[] chunk = this.shaderColorChunks[index / INSTANCED_BATCH_SIZE];
            return chunk[(index % INSTANCED_BATCH_SIZE) * 4 + 2];
        }

        private float shaderColorAlpha(int index) {
            float[] chunk = this.shaderColorChunks[index / INSTANCED_BATCH_SIZE];
            return chunk[(index % INSTANCED_BATCH_SIZE) * 4 + 3];
        }

        private int[] boneLightData(int index) {
            int[][] chunk = this.boneLightChunks[index / INSTANCED_BATCH_SIZE];
            return chunk[index % INSTANCED_BATCH_SIZE];
        }

        private Object bonePoseData(int index) {
            Object[] chunk = this.bonePoseDataChunks[index / INSTANCED_BATCH_SIZE];
            return chunk[index % INSTANCED_BATCH_SIZE];
        }

        private float[] emissiveMaskData(int index) {
            float[][] chunk = this.emissiveMaskDataChunks[index / INSTANCED_BATCH_SIZE];
            return chunk[index % INSTANCED_BATCH_SIZE];
        }

        private RenderType renderLayer() {
            return this.renderLayer;
        }
    }

    private static final class BatchKey {
        private final RenderType renderLayer;
        private final ChaosGpuGeoMesh mesh;
        private final ResourceLocation texture;
        private final ResourceLocation emissiveTexture;
        private final float shaderColorScale;
        private final Matrix4f textureMatrix;
        private final int hashCode;

        private BatchKey(RenderType renderLayer, ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, float shaderColorScale, Matrix4f textureMatrix) {
            this.renderLayer = renderLayer;
            this.mesh = mesh;
            this.texture = texture;
            this.emissiveTexture = emissiveTexture;
            this.shaderColorScale = shaderColorScale;
            this.textureMatrix = textureMatrix;
            int result = System.identityHashCode(renderLayer);
            result = 31 * result + System.identityHashCode(mesh);
            result = 31 * result + Objects.hashCode(texture);
            result = 31 * result + Objects.hashCode(emissiveTexture);
            result = 31 * result + Float.floatToIntBits(shaderColorScale);
            result = 31 * result + textureMatrix.hashCode();
            this.hashCode = result;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof BatchKey key)) return false;
            return this.renderLayer == key.renderLayer && this.mesh == key.mesh && Float.compare(this.shaderColorScale, key.shaderColorScale) == 0 && Objects.equals(this.texture, key.texture) && Objects.equals(this.emissiveTexture, key.emissiveTexture) && this.textureMatrix.equals(key.textureMatrix);
        }

        @Override
        public int hashCode() {
            return this.hashCode;
        }
    }

//#if MC < 26.3
    private static final ThreadLocal<Matrix4f> PREVIOUS_TEXTURE_MATRIX = ThreadLocal.withInitial(Matrix4f::new);
    private static final ChaosGpuHostState FLUSH_HOST_STATE = new ChaosGpuHostState();
//#endif

    public static void onWorldRenderStage(ChaosWorldRenderContext context) {
        if (ChaosGpuRenderRuntime.shouldFlushWorldStage(context.stage())) flush(context.projectionMatrix());
    }

//#if MC >= 26.3
    //$$ private static boolean drawImmediate(ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, Matrix4f modelViewMatrix, int packedLight, int[] boneLightData, Object boneMatrixData, float[] emissiveMaskData, float emissiveStrength) {
        //$$ ChaosGpuGeoPipeline pipeline = ChaosGpuShaderManager.getGeoPipeline();
//$$
        //$$ return ChaosGpuGeoRenderer.draw(mesh, texture, emissiveTexture, modelViewMatrix, packedLight, boneLightData, boneMatrixData, emissiveMaskData, emissiveStrength, IMMEDIATE_PROJECTION_MATRIX.set(ChaosGpu.executor().hostGlobals().projectionMatrix()), pipeline);
    //$$ }
//$$
    //$$ private static void flush(Matrix4f projectionMatrix) {
        //$$ ChaosGpuAnimationPoseStorage.ensureBatchFlushed();
        //$$ if (ORDERED_BATCHES.isEmpty()) return;
//$$
        //$$ ChaosGpuGeoPipeline pipeline = ChaosGpuShaderManager.getGeoPipeline();
        //$$ boolean instancedWorldDrawAvailable = ChaosGpuInstancedBatchRenderer.isWorldDrawAvailable();
        //$$ try {
            //$$ for (BatchAccumulator batch : ORDERED_BATCHES) {
                //$$ if (instancedWorldDrawAvailable && ChaosGpuInstancedBatchRenderer.draw(batch.renderLayer, batch.mesh, batch.texture, batch.emissiveTexture, batch.modelViewMatrixChunks, batch.packedLightChunks, batch.boneLightChunks, batch.emissiveStrengthChunks, batch.shaderColorChunks, batch.bonePoseDataChunks, batch.emissiveMaskDataChunks, batch.size, projectionMatrix, batch.textureMatrix())) {
                    //$$ continue;
                //$$ }
                //$$ if (!drawIndividually(batch, pipeline, projectionMatrix)) break;
            //$$ }
        //$$ } finally {
            //$$ clearQueuedData();
        //$$ }
    //$$ }
//$$
    //$$ private static boolean drawIndividually(BatchAccumulator batch, ChaosGpuGeoPipeline pipeline, Matrix4f projectionMatrix) {
        //$$ ChaosGpuRenderState renderState = ChaosGpuRenderTypeState.of(batch.renderLayer());
        //$$ try {
            //$$ for (int i = 0; i < batch.size(); i++) {
                //$$ if (!ChaosGpuGeoRenderer.drawPrepared(batch.mesh(), batch.texture(), batch.emissiveTexture(), batch.modelViewMatrix(i), batch.packedLight(i), batch.boneLightData(i), batch.bonePoseData(i), batch.emissiveMaskData(i), batch.emissiveStrength(i), projectionMatrix, batch.textureMatrix(), batch.shaderColorRed(i), batch.shaderColorGreen(i), batch.shaderColorBlue(i), batch.shaderColorAlpha(i), pipeline, renderState)) {
                    //$$ return false;
                //$$ }
            //$$ }
            //$$ return true;
        //$$ } finally {
            //$$ ChaosGpuGeoRenderer.finishRenderState();
        //$$ }
    //$$ }
//#else
    private static boolean drawImmediate(ChaosGpuGeoMesh mesh, ResourceLocation texture, ResourceLocation emissiveTexture, Matrix4f modelViewMatrix, int packedLight, int[] boneLightData, Object boneMatrixData, float[] emissiveMaskData, float emissiveStrength) {
        ShaderInstance shader = ChaosGpuShaderManager.getGeoShader();
        if (shader == null) return false;

        return ChaosGpuGeoRenderer.draw(mesh, texture, emissiveTexture, modelViewMatrix, packedLight, boneLightData, boneMatrixData, emissiveMaskData, emissiveStrength, IMMEDIATE_PROJECTION_MATRIX.set(ChaosGpu.executor().hostGlobals().projectionMatrix()), shader);
    }

    private static void flush(Matrix4f projectionMatrix) {
        ChaosGpuAnimationPoseStorage.ensureBatchFlushed();
        if (ORDERED_BATCHES.isEmpty()) return;

        ShaderInstance shader = ChaosGpuShaderManager.getGeoShader();
        if (shader == null) {
            clearQueuedData();
            return;
        }

        boolean instancedWorldDrawAvailable = ChaosGpuInstancedBatchRenderer.isWorldDrawAvailable();
        try {
            for (BatchAccumulator batch : ORDERED_BATCHES) {
                if (!flushBatch(batch, shader, projectionMatrix, instancedWorldDrawAvailable)) break;
            }
        } finally {
            clearQueuedData();
        }
    }

    private static boolean flushBatch(BatchAccumulator batch, ShaderInstance shader, Matrix4f projectionMatrix, boolean instancedWorldDrawAvailable) {
        Matrix4f previousTextureMatrix = PREVIOUS_TEXTURE_MATRIX.get().set(ChaosGpu.executor().hostGlobals().textureMatrix());
        RenderSystem.setTextureMatrix(batch.textureMatrix());
        try {
            if (instancedWorldDrawAvailable && ChaosGpuInstancedBatchRenderer.draw(batch.renderLayer, batch.mesh, batch.texture, batch.emissiveTexture, batch.modelViewMatrixChunks, batch.packedLightChunks, batch.boneLightChunks, batch.emissiveStrengthChunks, batch.shaderColorChunks, batch.bonePoseDataChunks, batch.emissiveMaskDataChunks, batch.size, projectionMatrix)) {
                return true;
            }

            return drawBatchIndividually(batch, shader, projectionMatrix);
        } finally {
            RenderSystem.setTextureMatrix(previousTextureMatrix);
        }
    }

    private static boolean drawBatchIndividually(BatchAccumulator batch, ShaderInstance shader, Matrix4f projectionMatrix) {
        float[] previousShaderColor = ChaosGpu.executor().hostGlobals().shaderColor();
        float previousShaderRed = previousShaderColor[0];
        float previousShaderGreen = previousShaderColor[1];
        float previousShaderBlue = previousShaderColor[2];
        float previousShaderAlpha = previousShaderColor[3];
        ChaosGpu.executor().captureHostState(FLUSH_HOST_STATE, ChaosGpuHostState.VERTEX_INPUT);
        batch.renderLayer().setupRenderState();
        try {
            if (!ChaosGpuGeoRenderer.prepareRenderState(shader)) return false;
            ChaosGpuGeoRenderer.bindTextures(batch.texture(), batch.emissiveTexture());
            for (int i = 0; i < batch.size(); i++) {
                RenderSystem.setShaderColor(batch.shaderColorRed(i), batch.shaderColorGreen(i), batch.shaderColorBlue(i), batch.shaderColorAlpha(i));
                ChaosGpuGeoRenderer.setupFrameShaderState(shader, projectionMatrix);
                if (!ChaosGpuGeoRenderer.drawPrepared(batch.mesh(), batch.texture(), batch.emissiveTexture(), batch.modelViewMatrix(i), batch.packedLight(i), batch.boneLightData(i), batch.bonePoseData(i), batch.emissiveMaskData(i), batch.emissiveStrength(i), projectionMatrix, shader)) {
                    return false;
                }
            }
            return true;
        } finally {
            ChaosGpuGeoRenderer.finishRenderState();
            ChaosGpu.executor().restoreHostState(FLUSH_HOST_STATE);
            batch.renderLayer().clearRenderState();
            RenderSystem.setShaderColor(previousShaderRed, previousShaderGreen, previousShaderBlue, previousShaderAlpha);
        }
    }
//#endif
}
