package dev.elifian.chaoslib.common.gpu.render;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuAttributeType;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInput;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInputDescriptor;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;

@ClientOnly
final class ChaosGpuMeshTransformCache implements AutoCloseable {
    private static final int MAX_MESHES = 32;

    private final Map<Key, Entry> entries = new HashMap<>();
    private final ArrayDeque<Key> order = new ArrayDeque<>();

    @Nullable TransformedMesh get(Key key, int frameId) {
        Entry entry = this.entries.get(key);
        if (entry == null) {
            return null;
        }

        entry.lastUsedFrame = frameId;
        this.order.remove(key);
        this.order.addLast(key);
        return entry.transformedMesh;
    }

    TransformedMesh acquire(ChaosGpuGeoMesh mesh, Key key, int frameId) {
        TransformedMesh reused = this.entries.size() < MAX_MESHES
                ? null
                : this.evictIdle(frameId);
        TransformedMesh transformedMesh = reused != null ? reused : new TransformedMesh(mesh);

        this.entries.put(key, new Entry(transformedMesh, frameId));
        this.order.addLast(key);
        return transformedMesh;
    }

    void discard(Key key) {
        Entry entry = this.entries.remove(key);
        if (entry != null) {
            this.order.remove(key);
            entry.transformedMesh.close();
        }
    }

    private @Nullable TransformedMesh evictIdle(int frameId) {
        for (Iterator<Key> iterator = this.order.iterator(); iterator.hasNext(); ) {
            Key candidateKey = iterator.next();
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

    static final class Key {
        private final Object poseHandle;
        private final float @Nullable [] poseValues;
        private final int packedLight;
        private final int @Nullable [] boneLightData;
        private final float[] worldRelMatrix;
        private final int hash;

        Key(Object bonePoseData, int packedLight, int @Nullable [] boneLightData, Matrix4f worldRelMatrix) {
            this.poseHandle = bonePoseData;
            this.poseValues = bonePoseData instanceof float[] values ? values.clone() : null;
            this.packedLight = packedLight;
            this.boneLightData = boneLightData == null ? null : boneLightData.clone();
            this.worldRelMatrix = worldRelMatrix.get(new float[16]);
            this.hash = Objects.hash(
                    this.poseValues != null ? Arrays.hashCode(this.poseValues)
                            : System.identityHashCode(this.poseHandle),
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
            if (!(other instanceof Key key) || this.hash != key.hash) {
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

    static final class TransformedMesh implements AutoCloseable {
        private final ChaosGpuBuffer vertexBuffer;
        private final ChaosGpuVertexInput vertexInput;
        private final int vertexCount;

        private TransformedMesh(ChaosGpuGeoMesh mesh) {
            this.vertexCount = mesh.getInstancedVertexCount();
            ChaosGpuExecutor gpu = ChaosGpu.executor();
            this.vertexBuffer = gpu.createBuffer("ChaosGpuShaderPackRenderer.transformedMesh",
                    (long) this.vertexCount * ChaosGpuLayout.TRANSFORMED_VERTEX_STRIDE, ChaosGpuBufferUsage.DYNAMIC);
            ChaosGpuBuffer sourceBuffer = mesh.getVertexBufferId();
            this.vertexInput = gpu.createVertexInput(ChaosGpuVertexInputDescriptor.create(
                    "ChaosGpuShaderPackRenderer.transformedMesh")
                    .floats(0, this.vertexBuffer, 3, ChaosGpuAttributeType.FLOAT,
                            ChaosGpuLayout.TRANSFORMED_VERTEX_STRIDE, ChaosGpuLayout.TRANSFORMED_VERTEX_POSITION_OFFSET)
                    .integers(4, this.vertexBuffer, 2, ChaosGpuAttributeType.SHORT,
                            ChaosGpuLayout.TRANSFORMED_VERTEX_STRIDE, ChaosGpuLayout.TRANSFORMED_VERTEX_UV2_OFFSET)
                    .normalized(5, this.vertexBuffer, 4, ChaosGpuAttributeType.BYTE,
                            ChaosGpuLayout.TRANSFORMED_VERTEX_STRIDE, ChaosGpuLayout.TRANSFORMED_VERTEX_NORMAL_OFFSET)
                    .normalized(13, this.vertexBuffer, 4, ChaosGpuAttributeType.BYTE,
                            ChaosGpuLayout.TRANSFORMED_VERTEX_STRIDE, ChaosGpuLayout.TRANSFORMED_VERTEX_TANGENT_OFFSET)
                    .normalized(1, sourceBuffer, 4, ChaosGpuAttributeType.UNSIGNED_BYTE,
                            ChaosGpuLayout.MESH_VERTEX_STRIDE, ChaosGpuLayout.MESH_VERTEX_COLOR_OFFSET)
                    .floats(2, sourceBuffer, 2, ChaosGpuAttributeType.FLOAT, ChaosGpuLayout.MESH_VERTEX_STRIDE,
                            ChaosGpuLayout.MESH_VERTEX_UV0_OFFSET)
                    .floats(12, sourceBuffer, 2, ChaosGpuAttributeType.FLOAT, ChaosGpuLayout.MESH_VERTEX_STRIDE,
                            ChaosGpuLayout.MESH_VERTEX_MID_TEX_COORD_OFFSET));
        }

        ChaosGpuBuffer vertexBuffer() {
            return this.vertexBuffer;
        }

        int vertexCount() {
            return this.vertexCount;
        }

        boolean bind(ChaosGpuRenderPass pass, int packedOverlay, int renderedEntityId, int renderedBlockEntityId,
                int renderedItemId) {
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
}
