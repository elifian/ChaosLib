package dev.elifian.chaoslib.engine;

import dev.elifian.chaoslib.gpu.debug.ChaosGlDebug;
import dev.elifian.chaoslib.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.platform.ClientOnly;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * A single growable vertex buffer holding every engine model, plus the vertex array used by all engine draws.
 *
 * <p>Sharing one buffer is what makes {@code glMultiDrawArraysIndirect} usable: many different models can be
 * drawn by one GL call as long as they live in the same vertex array. Geometry is never rebuilt on the CPU;
 * it is copied buffer-to-buffer out of the existing {@link ChaosGpuGeoMesh} upload.
 */
@ClientOnly
public final class ChaosEngineMeshArena implements AutoCloseable {
    /** Vertex attribute slot carrying the per-instance table index produced by the culling pass. */
    public static final int INSTANCE_ID_ATTRIBUTE = 7;

    /** Byte offset of the bone index inside an arena vertex; the shader pack path reads it through a TBO. */
    public static final int BONE_INDEX_OFFSET = 24;

    private static final int POSITION_OFFSET = 0;
    private static final int COLOR_OFFSET = 12;
    private static final int UV0_OFFSET = 16;
    private static final int NORMAL_OFFSET = 28;
    private static final int MID_TEX_COORD_OFFSET = 32;
    private static final int TANGENT_OFFSET = 40;

    // Attribute slots of an Iris shader pack program, in VertexFormat element order. Overlay, lightmap and
    // the entity id triple are constants: the injected engine module supplies light itself, and the retained
    // path has no per-object Iris identity.
    private static final int PACK_POSITION_ATTRIBUTE = 0;
    private static final int PACK_COLOR_ATTRIBUTE = 1;
    private static final int PACK_UV0_ATTRIBUTE = 2;
    private static final int PACK_OVERLAY_ATTRIBUTE = 3;
    private static final int PACK_LIGHTMAP_ATTRIBUTE = 4;
    private static final int PACK_NORMAL_ATTRIBUTE = 5;
    private static final int PACK_ENTITY_ID_ATTRIBUTE = 11;
    private static final int PACK_MID_TEX_COORD_ATTRIBUTE = 12;
    private static final int PACK_TANGENT_ATTRIBUTE = 13;

    private final Map<ChaosGpuGeoMesh, Integer> uploadedMeshes = new IdentityHashMap<>();
    private final int vertexArrayId;
    private final int packVertexArrayId;
    private final int vertexBufferId;
    private final int vertexDataTextureId;
    private final int stride;
    private int capacityVertices;
    private int usedVertices;

    public ChaosEngineMeshArena(int initialVertexCapacity, int vertexStride, int visibleIdBufferId) {
        this.stride = vertexStride;
        this.capacityVertices = Math.max(1024, initialVertexCapacity);
        this.vertexArrayId = ChaosEngineGl.createVertexArray();
        this.packVertexArrayId = ChaosEngineGl.createVertexArray();
        this.vertexBufferId =
                ChaosEngineGl.createVertexBuffer((long) this.capacityVertices * this.stride);
        this.vertexDataTextureId = ChaosEngineGl.createTextureBuffer(
                this.vertexBufferId, ChaosEngineGl.TextureBufferFormat.SIGNED_INT);

        ChaosEngineGl.bindVertexArray(this.vertexArrayId);
        ChaosEngineGl.bindVertexBuffer(this.vertexBufferId);
        configureGeometryAttributes(this.stride);
        bindInstanceIdAttribute(visibleIdBufferId);
        ChaosEngineGl.unbindVertexBuffer();
        ChaosEngineGl.unbindVertexArray();

        ChaosEngineGl.bindVertexArray(this.packVertexArrayId);
        ChaosEngineGl.bindVertexBuffer(this.vertexBufferId);
        configurePackAttributes(this.stride);
        ChaosEngineGl.unbindVertexBuffer();
        ChaosEngineGl.unbindVertexArray();
        ChaosGlDebug.check("ChaosEngineMeshArena.<init>");
    }

    private static void configureGeometryAttributes(int stride) {
        ChaosEngineGl.vertexAttribute(0, 3, ChaosEngineGl.AttributeType.FLOAT, false, stride, POSITION_OFFSET);
        ChaosEngineGl.vertexAttribute(
                1, 4, ChaosEngineGl.AttributeType.UNSIGNED_BYTE, true, stride, COLOR_OFFSET);
        ChaosEngineGl.vertexAttribute(2, 2, ChaosEngineGl.AttributeType.FLOAT, false, stride, UV0_OFFSET);
        ChaosEngineGl.integerVertexAttribute(
                3, 1, ChaosEngineGl.AttributeType.SIGNED_INT, stride, BONE_INDEX_OFFSET);
        ChaosEngineGl.vertexAttribute(4, 4, ChaosEngineGl.AttributeType.BYTE, true, stride, NORMAL_OFFSET);
        ChaosEngineGl.vertexAttribute(5, 2, ChaosEngineGl.AttributeType.FLOAT, false, stride, MID_TEX_COORD_OFFSET);
        ChaosEngineGl.vertexAttribute(6, 4, ChaosEngineGl.AttributeType.BYTE, true, stride, TANGENT_OFFSET);
    }

    private static void bindInstanceIdAttribute(int visibleIdBufferId) {
        ChaosEngineGl.bindVertexBuffer(visibleIdBufferId);
        ChaosEngineGl.instancedIntegerAttribute(
                INSTANCE_ID_ATTRIBUTE, 1, ChaosEngineGl.AttributeType.UNSIGNED_INT, Integer.BYTES, 0L);
    }

    /**
     * Vertex array matching the attribute layout an Iris shader pack program is linked with: position,
     * colour and UV0 come from the arena, overlay, lightmap and entity ids are constants, and the geometry
     * extras Iris adds sit at their own slots.
     */
    private static void configurePackAttributes(int stride) {
        ChaosEngineGl.vertexAttribute(
                PACK_POSITION_ATTRIBUTE, 3, ChaosEngineGl.AttributeType.FLOAT, false, stride, POSITION_OFFSET);
        ChaosEngineGl.vertexAttribute(
                PACK_COLOR_ATTRIBUTE, 4, ChaosEngineGl.AttributeType.UNSIGNED_BYTE, true, stride, COLOR_OFFSET);
        ChaosEngineGl.vertexAttribute(
                PACK_UV0_ATTRIBUTE, 2, ChaosEngineGl.AttributeType.FLOAT, false, stride, UV0_OFFSET);
        ChaosEngineGl.vertexAttribute(
                PACK_NORMAL_ATTRIBUTE, 4, ChaosEngineGl.AttributeType.BYTE, true, stride, NORMAL_OFFSET);
        ChaosEngineGl.vertexAttribute(
                PACK_MID_TEX_COORD_ATTRIBUTE,
                2,
                ChaosEngineGl.AttributeType.FLOAT,
                false,
                stride,
                MID_TEX_COORD_OFFSET);
        ChaosEngineGl.vertexAttribute(
                PACK_TANGENT_ATTRIBUTE, 4, ChaosEngineGl.AttributeType.BYTE, true, stride, TANGENT_OFFSET);

        ChaosEngineGl.constantIntegerAttribute2(PACK_OVERLAY_ATTRIBUTE, 0, 10);
        ChaosEngineGl.constantIntegerAttribute2(PACK_LIGHTMAP_ATTRIBUTE, 240, 240);
        ChaosEngineGl.constantIntegerAttribute3(PACK_ENTITY_ID_ATTRIBUTE, 0, 0, 0);
    }

    /** Number of {@code int}s between two arena vertices, used by the shader pack bone index fetch. */
    public int getVertexStrideInts() {
        return this.stride / Integer.BYTES;
    }

    /** Texture buffer exposing the arena as {@code R32I}, so pack programs can read interleaved fields. */
    public int getVertexDataTextureId() {
        return this.vertexDataTextureId;
    }

    /** True when the arena can be addressed as a stream of {@code int}s. */
    public boolean supportsPackTextureView() {
        return this.stride % Integer.BYTES == 0;
    }

    /** Binds the vertex array laid out for Iris shader pack programs. */
    public void bindPackLayout() {
        ChaosEngineGl.bindVertexArray(this.packVertexArrayId);
    }

    /**
     * Copies {@code mesh}'s vertices into the arena once and returns the first vertex index of the copy.
     * Repeated calls for the same mesh reuse the existing range.
     */
    public int upload(ChaosGpuGeoMesh mesh) {
        Integer existing = this.uploadedMeshes.get(mesh);
        if (existing != null) {
            return existing;
        }

        if (mesh.getVertexStride() != this.stride) {
            throw new IllegalArgumentException("ChaosEngine mesh arena stride mismatch: expected "
                    + this.stride + " but mesh uses " + mesh.getVertexStride());
        }

        int vertexCount = mesh.getInstancedVertexCount();
        ensureCapacity(this.usedVertices + vertexCount);

        ChaosEngineGl.copyBufferRange(
                mesh.getVertexBufferId(),
                this.vertexBufferId,
                0L,
                (long) this.usedVertices * this.stride,
                (long) vertexCount * this.stride);
        ChaosGlDebug.check("ChaosEngineMeshArena.upload");

        int firstVertex = this.usedVertices;
        this.usedVertices += vertexCount;
        this.uploadedMeshes.put(mesh, firstVertex);
        return firstVertex;
    }

    private void ensureCapacity(int requiredVertices) {
        if (requiredVertices <= this.capacityVertices) {
            return;
        }

        int newCapacity = this.capacityVertices;
        while (newCapacity < requiredVertices) {
            newCapacity = newCapacity + (newCapacity >> 1) + 1024;
        }

        ChaosEngineGl.growStorageBuffer(
                this.vertexBufferId,
                (long) newCapacity * this.stride,
                (long) this.usedVertices * this.stride,
                ChaosEngineGl.BufferUsage.STATIC);
        ChaosEngineGl.retargetTextureBuffer(
                this.vertexDataTextureId,
                this.vertexBufferId,
                ChaosEngineGl.TextureBufferFormat.SIGNED_INT);
        ChaosGlDebug.check("ChaosEngineMeshArena.ensureCapacity");
        this.capacityVertices = newCapacity;
    }

    /**
     * Re-points the per-instance attribute at a reallocated visibility buffer. Called when the scene grows
     * past the current visible-index capacity.
     */
    public void rebindVisibleIdBuffer(int visibleIdBufferId) {
        ChaosEngineGl.bindVertexArray(this.vertexArrayId);
        bindInstanceIdAttribute(visibleIdBufferId);
        ChaosEngineGl.unbindVertexBuffer();
        ChaosEngineGl.unbindVertexArray();
        ChaosGlDebug.check("ChaosEngineMeshArena.rebindVisibleIdBuffer");
    }

    /** Binds the shared vertex array used by every engine draw. */
    public void bind() {
        ChaosEngineGl.bindVertexArray(this.vertexArrayId);
    }

    /** Unbinds the shared vertex array. */
    public void unbind() {
        ChaosEngineGl.unbindVertexArray();
    }

    @Override
    public void close() {
        ChaosEngineGl.deleteVertexArray(this.vertexArrayId);
        ChaosEngineGl.deleteVertexArray(this.packVertexArrayId);
        ChaosEngineGl.deleteTexture(this.vertexDataTextureId);
        ChaosEngineGl.deleteBuffer(this.vertexBufferId);
        this.uploadedMeshes.clear();
        this.usedVertices = 0;
        this.capacityVertices = 0;
    }
}
