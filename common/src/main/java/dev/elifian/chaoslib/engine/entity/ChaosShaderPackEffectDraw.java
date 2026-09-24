package dev.elifian.chaoslib.engine.entity;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.engine.ChaosEngineGl;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.util.GeoImmediateRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL31;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

//#if MC >= 1.21.1
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
//#endif

@ClientOnly
public final class ChaosShaderPackEffectDraw {
    private static final int RECORD_TEXELS = 8;
    private static final int TEXEL_BYTES = 4 * Float.BYTES;
    private static final int INITIAL_BUILDER_BYTES = 256 * 1024;

    private static final Map<ShaderInstance, Locations> LOCATIONS = new WeakHashMap<>();
    private static final Map<BatchKey, Batch> PENDING = new LinkedHashMap<>();
    private static final ArrayDeque<Batch> FREE = new ArrayDeque<>();
    private static final List<Batch> DRAWING = new ArrayList<>();

    private static boolean pendingShadowPass;
    private static final Matrix4f PENDING_MODEL_VIEW = new Matrix4f();
    private static final Matrix4f PENDING_PROJECTION = new Matrix4f();

    private static int instanceBuffer;
    private static int instanceTexture;
    private static long instanceBufferBytes;
    private static ByteBuffer instanceStaging;
    private static int maskUnit = -1;
    private static int instanceUnit = -1;

    private ChaosShaderPackEffectDraw() {
    }

    static boolean submit(
            ShaderInstance shader,
            RenderType renderType,
            BakedGeoModel model,
            Matrix4f modelMatrix,
            Matrix3f worldNormalMatrix,
            ChaosShaderEffect.Applied applied,
            int packedLight,
            int overlay,
            int tint
    ) {
        Locations locations = LOCATIONS.computeIfAbsent(shader, Locations::new);
        if (!locations.supported()) {
            return false;
        }
        boolean shadowPass = IrisCompatInternal.isShadowPassActive();
        if (!PENDING.isEmpty() && shadowPass != pendingShadowPass) {
            flush();
        }
        if (PENDING.isEmpty()) {
            pendingShadowPass = shadowPass;
            PENDING_MODEL_VIEW.set(RenderSystem.getModelViewMatrix());
            PENDING_PROJECTION.set(RenderSystem.getProjectionMatrix());
        }

        if (locations.bone >= 0) {
            drawPerBone(shader, locations, renderType, model, modelMatrix, worldNormalMatrix, applied,
                    packedLight, overlay, tint);
            return true;
        }

        Batch batch = PENDING.computeIfAbsent(
                new BatchKey(shader, renderType, applied.effect()), key -> acquireBatch(key));
        batch.addInstance(modelMatrix, worldNormalMatrix, applied);
        batch.vertices += GeoImmediateRenderer.renderModel(
                model, new PoseStack(), batch.builder, packedLight, overlay, tint);
        return true;
    }

    public static void flush() {
        if (PENDING.isEmpty()) {
            return;
        }
        DRAWING.addAll(PENDING.values());
        PENDING.clear();

        boolean restoreMatrices = !PENDING_MODEL_VIEW.equals(RenderSystem.getModelViewMatrix())
                || !PENDING_PROJECTION.equals(RenderSystem.getProjectionMatrix());
        Matrix4f savedModelView = null;
        if (restoreMatrices) {
            savedModelView = new Matrix4f(RenderSystem.getModelViewMatrix());
            RenderSystem.backupProjectionMatrix();
            setModelView(PENDING_MODEL_VIEW);
            RenderSystem.setProjectionMatrix(new Matrix4f(PENDING_PROJECTION), RenderSystem.getVertexSorting());
        }
        try {
            float time = ChaosEngineConfig.currentAnimationSeconds();
            for (Batch batch : DRAWING) {
                drawBatch(batch, time);
            }
        } finally {
            for (Batch batch : DRAWING) {
                releaseBatch(batch);
            }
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
        ShaderInstance shader = batch.key.shader();
        Locations locations = LOCATIONS.computeIfAbsent(shader, Locations::new);
        RenderType renderType = batch.key.renderType();
        renderType.setupRenderState();
        RenderSystem.setShader(() -> shader);
        uploadInstances(batch);
        bindProgramState(shader, locations, batch.key.effect(), batch.instances, time);
        batch.drawGeometry();
        unbindInstances();
        renderType.clearRenderState();
    }

    private static void drawPerBone(
            ShaderInstance shader,
            Locations locations,
            RenderType renderType,
            BakedGeoModel model,
            Matrix4f modelMatrix,
            Matrix3f worldNormalMatrix,
            ChaosShaderEffect.Applied applied,
            int packedLight,
            int overlay,
            int tint
    ) {
        float time = ChaosEngineConfig.currentAnimationSeconds();
        Batch batch = acquireBatch(new BatchKey(shader, renderType, applied.effect()));
        try {
            batch.addInstance(modelMatrix, worldNormalMatrix, applied);
            batch.discardGeometry();
            renderType.setupRenderState();
            RenderSystem.setShader(() -> shader);
            uploadInstances(batch);
            GeoImmediateRenderer.forEachBone(model, new PoseStack(), (index, bone, pose) -> {
                if (bone.getCubes().isEmpty()) {
                    return;
                }
                batch.beginGeometry();
                GeoImmediateRenderer.renderCubes(pose, bone, batch.builder, packedLight, overlay, tint);
                bindProgramState(shader, locations, applied.effect(), 1, time);
                ChaosEngineGl.uniformInt(locations.bone, index);
                batch.drawGeometry();
            });
            unbindInstances();
            renderType.clearRenderState();
        } finally {
            releaseBatch(batch);
        }
    }

    private static void bindProgramState(
            ShaderInstance shader, Locations locations, ChaosShaderEffect effect, int instances, float time) {
        ChaosEngineGl.useProgram(shader.getId());
        ChaosEngineGl.activateTextureUnit(instanceUnit);
        GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, instanceTexture);
        ChaosEngineGl.uniformInt(locations.instances, instanceUnit);
        ChaosEngineGl.uniformInt(locations.instanceCount, instances);
        GL20.glUniform1f(locations.time, time);
        ResourceLocation mask = effect.maskTexture();
        ChaosEngineGl.uniformInt(locations.hasMask, mask != null ? 1 : 0);
        if (mask != null) {
            ChaosEngineGl.activateTextureUnit(maskUnit);
            ChaosEngineGl.bindTexture2D(Minecraft.getInstance().getTextureManager().getTexture(mask).getId());
            ChaosEngineGl.uniformInt(locations.mask, maskUnit);
        }
        ChaosEngineGl.activateTextureUnit(0);
    }

    private static void unbindInstances() {
        ChaosEngineGl.activateTextureUnit(instanceUnit);
        GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, 0);
        ChaosEngineGl.activateTextureUnit(0);
    }

    private static void uploadInstances(Batch batch) {
        ensureInstanceBuffer();
        int texels = batch.instances + batch.instances * RECORD_TEXELS;
        long bytes = (long) texels * TEXEL_BYTES;
        if (bytes > instanceBufferBytes) {
            long capacity = Math.max(bytes, instanceBufferBytes + (instanceBufferBytes >> 1));
            ChaosEngineGl.growStorageBuffer(instanceBuffer, capacity, 0L, ChaosEngineGl.BufferUsage.DYNAMIC);
            instanceBufferBytes = capacity;
            ChaosEngineGl.retargetTextureBuffer(
                    instanceTexture, instanceBuffer, ChaosEngineGl.TextureBufferFormat.FLOAT4);
        }
        if (instanceStaging == null || instanceStaging.capacity() < bytes) {
            if (instanceStaging != null) {
                MemoryUtil.memFree(instanceStaging);
            }
            instanceStaging = MemoryUtil.memAlloc((int) Math.max(bytes, 64L * 1024L));
        }
        ByteBuffer staging = instanceStaging;
        staging.clear();
        for (int i = 0; i < batch.instances; i++) {
            staging.putFloat(batch.firstVertices[i]).putFloat(0.0f).putFloat(0.0f).putFloat(0.0f);
        }
        for (int i = 0; i < batch.instances * RECORD_TEXELS * 4; i++) {
            staging.putFloat(batch.records[i]);
        }
        staging.flip();
        ChaosEngineGl.uploadStorageRange(instanceBuffer, 0L, staging);
    }

    private static void ensureInstanceBuffer() {
        if (instanceBuffer != 0) {
            return;
        }
        instanceBufferBytes = 64L * 1024L;
        instanceBuffer = ChaosEngineGl.createStorageBuffer(instanceBufferBytes, ChaosEngineGl.BufferUsage.DYNAMIC);
        instanceTexture = ChaosEngineGl.createTextureBuffer(instanceBuffer, ChaosEngineGl.TextureBufferFormat.FLOAT4);
        int units = Math.min(GL11.glGetInteger(GL20.GL_MAX_TEXTURE_IMAGE_UNITS),
                GL11.glGetInteger(GL20.GL_MAX_VERTEX_TEXTURE_IMAGE_UNITS));
        instanceUnit = units - 1;
        maskUnit = units - 2;
    }

    private static void setModelView(Matrix4f matrix) {
//#if MC >= 1.21.1
        RenderSystem.getModelViewStack().set(matrix);
        RenderSystem.applyModelViewMatrix();
//#else
        //$$ RenderSystem.getModelViewStack().last().pose().set(matrix);
        //$$ RenderSystem.applyModelViewMatrix();
//#endif
    }

    private static Batch acquireBatch(BatchKey key) {
        Batch batch = FREE.poll();
        if (batch == null) {
            batch = new Batch();
        }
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

    private record BatchKey(ShaderInstance shader, RenderType renderType, ChaosShaderEffect effect) {
    }

    private static final class Batch {
        private BatchKey key;
        private int instances;
        private int vertices;
        private float[] firstVertices = new float[16];
        private float[] records = new float[16 * RECORD_TEXELS * 4];
//#if MC >= 1.21.1
        private final ByteBufferBuilder bytes = new ByteBufferBuilder(INITIAL_BUILDER_BYTES);
//#endif
        private BufferBuilder builder;

        void beginGeometry() {
            this.vertices = 0;
//#if MC >= 1.21.1
            this.builder = new BufferBuilder(this.bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
//#else
            //$$ if (this.builder == null) {
            //$$     this.builder = new BufferBuilder(INITIAL_BUILDER_BYTES);
            //$$ }
            //$$ this.builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
//#endif
        }

        void addInstance(Matrix4f modelMatrix, Matrix3f normalMatrix, ChaosShaderEffect.Applied applied) {
            int index = this.instances++;
            if (index == this.firstVertices.length) {
                this.firstVertices = Arrays.copyOf(this.firstVertices, index * 2);
                this.records = Arrays.copyOf(this.records, index * 2 * RECORD_TEXELS * 4);
            }
            this.firstVertices[index] = this.vertices;
            int base = index * RECORD_TEXELS * 4;
            modelMatrix.get(this.records, base);
            float[] r = this.records;
            int n = base + 16;
            r[n] = normalMatrix.m00;
            r[n + 1] = normalMatrix.m01;
            r[n + 2] = normalMatrix.m02;
            r[n + 3] = 0.0f;
            r[n + 4] = normalMatrix.m10;
            r[n + 5] = normalMatrix.m11;
            r[n + 6] = normalMatrix.m12;
            r[n + 7] = 0.0f;
            r[n + 8] = normalMatrix.m20;
            r[n + 9] = normalMatrix.m21;
            r[n + 10] = normalMatrix.m22;
            r[n + 11] = 0.0f;
            r[n + 12] = applied.x();
            r[n + 13] = applied.y();
            r[n + 14] = applied.z();
            r[n + 15] = applied.w();
        }

        void drawGeometry() {
//#if MC >= 1.21.1
            MeshData mesh = this.builder.build();
            if (mesh != null) {
                BufferUploader.drawWithShader(mesh);
            }
//#else
            //$$ BufferUploader.drawWithShader(this.builder.end());
//#endif
        }

        void discardGeometry() {
//#if MC >= 1.21.1
            MeshData mesh = this.builder.build();
            if (mesh != null) {
                mesh.close();
            }
//#else
            //$$ this.builder.end().release();
//#endif
        }
    }

    private record Locations(int instances, int instanceCount, int time, int bone, int mask, int hasMask) {
        Locations(ShaderInstance shader) {
            this(ChaosEngineGl.uniformLocation(shader.getId(), "chaos_EffectInstances"),
                    ChaosEngineGl.uniformLocation(shader.getId(), "chaos_EffectInstanceCount"),
                    ChaosEngineGl.uniformLocation(shader.getId(), "chaos_EffectTime"),
                    ChaosEngineGl.uniformLocation(shader.getId(), "chaos_EffectBone"),
                    ChaosEngineGl.uniformLocation(shader.getId(), "chaos_EffectMask"),
                    ChaosEngineGl.uniformLocation(shader.getId(), "chaos_EffectHasMask"));
        }

        boolean supported() {
            return this.instances >= 0 && this.instanceCount >= 0;
        }
    }
}
