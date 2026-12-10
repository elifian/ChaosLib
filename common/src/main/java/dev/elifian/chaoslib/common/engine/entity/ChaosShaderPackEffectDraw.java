//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.entity;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.elifian.chaoslib.common.api.render.ChaosShaderPackRenderer;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostGlobals;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.util.GeoImmediateRenderer;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;
//#if MC >= 1.21.1
//$$ import com.mojang.blaze3d.vertex.ByteBufferBuilder;
//$$ import com.mojang.blaze3d.vertex.MeshData;
//#endif

@ClientOnly
public final class ChaosShaderPackEffectDraw {
    private static final int INITIAL_BUILDER_BYTES = 256 * 1024;

    private static final Map<ChaosGpuPipeline, Locations> PIPELINE_LOCATIONS = new WeakHashMap<>();
    private static final Map<BatchKey, Batch> PENDING = new LinkedHashMap<>();
    private static final ArrayDeque<Batch> FREE = new ArrayDeque<>();
    private static final List<Batch> DRAWING = new ArrayList<>();

    private static final Matrix4f PENDING_MODEL_VIEW = new Matrix4f();
    private static final Matrix4f PENDING_PROJECTION = new Matrix4f();

    private static final ChaosGpuBindings BINDINGS = new ChaosGpuBindings();
    private static ChaosGpuBuffer instanceBuffer;
    private static ChaosGpuTexture instanceTexture;
    private static long instanceBufferBytes;
    private static ByteBuffer instanceStaging;
    private static int instanceUnit = -1;

    private ChaosShaderPackEffectDraw() {
    }

    static void submitToRenderer(RenderType renderType, BakedGeoModel model, Matrix4f modelMatrix, Matrix3f worldNormalMatrix, ChaosShaderEffect.Applied applied, int packedLight, int overlay, int tint) {
        if (PENDING.isEmpty()) {
            ChaosGpuHostGlobals host = ChaosGpu.executor().hostGlobals();
            PENDING_MODEL_VIEW.set(host.modelViewMatrix());
            PENDING_PROJECTION.set(host.projectionMatrix());
        }
        Batch batch = PENDING.computeIfAbsent(new BatchKey(renderType, applied.effect()), ChaosShaderPackEffectDraw::acquireBatch);
        GeoImmediateRenderer.forEachBone(model, new PoseStack(), (index, bone, pose) -> {
            if (!bone.getCubes().isEmpty()) {
                batch.addInstance(modelMatrix, worldNormalMatrix, applied, index);
                batch.vertices += GeoImmediateRenderer.renderCubes(pose, bone, batch.builder, null, packedLight, overlay, tint);
            }
        });
    }

    public static void flush() {
        if (PENDING.isEmpty()) return;
        DRAWING.addAll(PENDING.values());
        PENDING.clear();

        ChaosGpuHostGlobals host = ChaosGpu.executor().hostGlobals();
        boolean restoreMatrices = !PENDING_MODEL_VIEW.equals(host.modelViewMatrix()) || !PENDING_PROJECTION.equals(host.projectionMatrix());
        Matrix4f savedModelView = null;
        if (restoreMatrices) {
            savedModelView = new Matrix4f(host.modelViewMatrix());
            RenderSystem.backupProjectionMatrix();
            setModelView(PENDING_MODEL_VIEW);
            RenderSystem.setProjectionMatrix(new Matrix4f(PENDING_PROJECTION), RenderSystem.getVertexSorting());
        }
        try {
            float time = ChaosEngineConfig.currentAnimationSeconds();
            for (Batch batch : DRAWING) drawBatch(batch, time);
        } finally {
            for (Batch batch : DRAWING) releaseBatch(batch);
            DRAWING.clear();
            if (restoreMatrices) {
                setModelView(savedModelView);
                RenderSystem.restoreProjectionMatrix();
            }
        }
    }

    private static void drawBatch(Batch batch, float time) {
        if (batch.instances == 0 || batch.vertices == 0) {
            batch.discardGeometry();
            return;
        }
        ChaosShaderPackRenderer renderer = ChaosShaderPackRendering.activeRenderer();
        RenderType renderType = batch.key.renderType();
        ChaosShaderEffect effect = batch.key.effect();
        renderType.setupRenderState();
        ShaderInstance shader = RenderSystem.getShader();
        if (renderer == null || shader == null) {
            batch.discardGeometry();
            renderType.clearRenderState();
            return;
        }
        ChaosShaderPackRendering.writeVanillaUniforms(shader, PENDING_PROJECTION, PENDING_MODEL_VIEW);
        if (effect.maskTexture() != null) {
            RenderSystem.setShaderTexture(ChaosGpuLayout.UNIT_ENGINE_EFFECT_MASK, effect.maskTexture());
        }
        uploadInstances(batch);
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        try (ChaosGpuRenderPass pass = gpu.beginRenderPass("ChaosShaderPackEffectDraw.renderer")) {
            ChaosGpuPipeline pipeline = renderer.bindEffectProgram(pass, effect);
            if (pipeline == null) {
                batch.discardGeometry();
            } else {
                Locations locations = PIPELINE_LOCATIONS.computeIfAbsent(pipeline, Locations::new);
                pass.bind(BINDINGS.clear().textureBuffer(instanceUnit, instanceTexture));
                pass.uniformInt(locations.instances(), instanceUnit);
                pass.uniformInt(locations.instanceCount(), batch.instances);
                pass.uniformFloat(locations.time(), time);
                batch.drawGeometryWithoutShader();
                renderer.unbindProgram();
            }
        }
        unbindInstances();
        renderType.clearRenderState();
    }

    private static void unbindInstances() {
        ChaosGpu.executor().bindHost(BINDINGS.clear().textureBuffer(instanceUnit, null));
    }

    private static void uploadInstances(Batch batch) {
        ensureInstanceBuffer();
        int texels = batch.instances + batch.instances * ChaosGpuLayout.EFFECT_RECORD_TEXELS;
        long bytes = (long) texels * ChaosGpuLayout.VEC4_BYTES;
        if (bytes > instanceBufferBytes) {
            long capacity = Math.max(bytes, instanceBufferBytes + (instanceBufferBytes >> 1));
            ChaosGpu.executor().resizeBuffer(instanceBuffer, capacity, 0L);
            instanceBufferBytes = capacity;
            ChaosGpu.executor().retargetTextureBuffer(instanceTexture, instanceBuffer, ChaosGpuTextureBufferFormat.RGBA32F);
        }
        if (instanceStaging == null || instanceStaging.capacity() < bytes) {
            if (instanceStaging != null) MemoryUtil.memFree(instanceStaging);
            instanceStaging = MemoryUtil.memAlloc((int) Math.max(bytes, 64L * 1024L));
        }
        ByteBuffer staging = instanceStaging;
        staging.clear();
        for (int i = 0; i < batch.instances; i++) {
            staging.putFloat(batch.firstVertices[i]).putFloat(0.0f).putFloat(0.0f).putFloat(0.0f);
        }
        for (int i = 0; i < batch.instances * ChaosGpuLayout.EFFECT_RECORD_TEXELS * 4; i++) {
            staging.putFloat(batch.records[i]);
        }
        staging.flip();
        ChaosGpu.executor().writeBuffer(instanceBuffer, 0L, staging);
    }

    private static void ensureInstanceBuffer() {
        if (instanceBuffer != null) return;
        instanceBufferBytes = 64L * 1024L;
        instanceBuffer = ChaosGpu.executor().createBuffer("ChaosShaderPackEffectDraw.instances", instanceBufferBytes, ChaosGpuBufferUsage.DYNAMIC);
        instanceTexture = ChaosGpu.executor().createTextureBuffer("ChaosShaderPackEffectDraw.instances", instanceBuffer, ChaosGpuTextureBufferFormat.RGBA32F);
        int units = ChaosGpu.executor().maxVertexTextureUnits();
        instanceUnit = units - 1;
    }

    private static Batch acquireBatch(BatchKey key) {
        Batch batch = FREE.poll();
        if (batch == null) batch = new Batch();
        batch.key = key;
        batch.beginGeometry();
        return batch;
    }

    private static void releaseBatch(Batch batch) {
        batch.key = null;
        batch.instances = 0;
        batch.vertices = 0;
        FREE.push(batch);
    }

    private record BatchKey(RenderType renderType, ChaosShaderEffect effect) {
    }

    private static final class Batch {
        private BatchKey key;
        private int instances;
        private int vertices;
        private float[] firstVertices = new float[16];
        private float[] records = new float[16 * ChaosGpuLayout.EFFECT_RECORD_TEXELS * 4];
//#if MC >= 1.21.1
        //$$ private final ByteBufferBuilder bytes = new ByteBufferBuilder(INITIAL_BUILDER_BYTES);
//#endif
        private BufferBuilder builder;

        void addInstance(Matrix4f modelMatrix, Matrix3f normalMatrix, ChaosShaderEffect.Applied applied, int bone) {
            int index = this.instances++;
            if (index == this.firstVertices.length) {
                this.firstVertices = Arrays.copyOf(this.firstVertices, index * 2);
                this.records = Arrays.copyOf(this.records, index * 2 * ChaosGpuLayout.EFFECT_RECORD_TEXELS * 4);
            }
            this.firstVertices[index] = this.vertices;
            int base = index * ChaosGpuLayout.EFFECT_RECORD_TEXELS * 4;
            modelMatrix.get(this.records, base);
            float[] floats = this.records;
            int normalBase = base + 16;
            floats[normalBase] = normalMatrix.m00;
            floats[normalBase + 1] = normalMatrix.m01;
            floats[normalBase + 2] = normalMatrix.m02;
            floats[normalBase + 3] = bone;
            floats[normalBase + 4] = normalMatrix.m10;
            floats[normalBase + 5] = normalMatrix.m11;
            floats[normalBase + 6] = normalMatrix.m12;
            floats[normalBase + 7] = 0.0f;
            floats[normalBase + 8] = normalMatrix.m20;
            floats[normalBase + 9] = normalMatrix.m21;
            floats[normalBase + 10] = normalMatrix.m22;
            floats[normalBase + 11] = 0.0f;
            floats[normalBase + 12] = applied.x();
            floats[normalBase + 13] = applied.y();
            floats[normalBase + 14] = applied.z();
            floats[normalBase + 15] = applied.w();
        }

//#if MC >= 1.21.1
        //$$ void beginGeometry() {
            //$$ this.vertices = 0;
            //$$ this.builder = new BufferBuilder(this.bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        //$$ }
//$$
        //$$ void drawGeometryWithoutShader() {
            //$$ MeshData mesh = this.builder.build();
            //$$ if (mesh != null) BufferUploader.draw(mesh);
        //$$ }
//$$
        //$$ void discardGeometry() {
            //$$ MeshData mesh = this.builder.build();
            //$$ if (mesh != null) mesh.close();
        //$$ }
//#else
        void beginGeometry() {
            this.vertices = 0;
            if (this.builder == null) this.builder = new BufferBuilder(INITIAL_BUILDER_BYTES);
            this.builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        }

        void drawGeometryWithoutShader() {
            BufferUploader.draw(this.builder.end());
        }

        void discardGeometry() {
            this.builder.end().release();
        }
//#endif
    }

    private record Locations(int instances, int instanceCount, int time) {
        Locations(ChaosGpuPipeline pipeline) {
            this(pipeline.uniform("chaos_EffectInstances"), pipeline.uniform("chaos_EffectInstanceCount"), pipeline.uniform("chaos_EffectTime"));
        }
    }

//#if MC >= 1.21.1
    //$$ private static void setModelView(Matrix4f matrix) {
        //$$ RenderSystem.getModelViewStack().set(matrix);
        //$$ RenderSystem.applyModelViewMatrix();
    //$$ }
//#else
    private static void setModelView(Matrix4f matrix) {
        RenderSystem.getModelViewStack().last().pose().set(matrix);
        RenderSystem.applyModelViewMatrix();
    }
//#endif
}
