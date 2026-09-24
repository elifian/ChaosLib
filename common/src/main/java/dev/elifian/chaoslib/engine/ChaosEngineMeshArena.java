package dev.elifian.chaoslib.engine;

import dev.elifian.chaoslib.gpu.debug.ChaosGlDebug;
import dev.elifian.chaoslib.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.platform.ClientOnly;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

@ClientOnly
public final class ChaosEngineMeshArena implements AutoCloseable {
    public static final int INSTANCE_ID_ATTRIBUTE = 7;

    public static final int BONE_INDEX_OFFSET = 24;

    private static final int POSITION_OFFSET = 0;
    private static final int COLOR_OFFSET = 12;
    private static final int UV0_OFFSET = 16;
    private static final int NORMAL_OFFSET = 28;
    private static final int MID_TEX_COORD_OFFSET = 32;
    private static final int TANGENT_OFFSET = 40;

    private static final int PACK_POSITION_ATTRIBUTE = 0;
    private static final int PACK_COLOR_ATTRIBUTE = 1;
    private static final int PACK_UV0_ATTRIBUTE = 2;
    private static final int PACK_OVERLAY_ATTRIBUTE = 3;
    private static final int PACK_LIGHTMAP_ATTRIBUTE = 4;
    private static final int PACK_NORMAL_ATTRIBUTE = 5;
    private static final int PACK_ENTITY_ID_ATTRIBUTE = 11;
    private static final int PACK_MID_TEX_COORD_ATTRIBUTE = 12;
    private static final int PACK_TANGENT_ATTRIBUTE = 13;

    public static final int LOD_LEVELS = 3;
    private static final float LOD1_SIDE_FRACTION = 0.3f;
    private static final float LOD2_SIDE_FRACTION = 0.5f;

    private final Map<ChaosGpuGeoMesh, ArenaMesh> uploadedMeshes = new IdentityHashMap<>();
    private final int vertexArrayId;
    private final int packVertexArrayId;
    private final int vertexBufferId;
    private final int vertexDataTextureId;
    private final int stride;
    private final int indexBufferId;
    private int capacityVertices;
    private int usedVertices;
    private int capacityIndices;
    private int usedIndices;

    public ChaosEngineMeshArena(int initialVertexCapacity, int vertexStride, int visibleIdBufferId) {
        this.stride = vertexStride;
        this.capacityVertices = Math.max(1024, initialVertexCapacity);
        this.vertexArrayId = ChaosEngineGl.createVertexArray();
        this.packVertexArrayId = ChaosEngineGl.createVertexArray();
        this.vertexBufferId =
                ChaosEngineGl.createVertexBuffer((long) this.capacityVertices * this.stride);
        this.capacityIndices = this.capacityVertices * 2;
        this.indexBufferId = ChaosEngineGl.createStorageBuffer(
                (long) this.capacityIndices * Integer.BYTES, ChaosEngineGl.BufferUsage.STATIC);
        this.vertexDataTextureId = ChaosEngineGl.createTextureBuffer(
                this.vertexBufferId, ChaosEngineGl.TextureBufferFormat.SIGNED_INT);

        ChaosEngineGl.bindVertexArray(this.vertexArrayId);
        ChaosEngineGl.bindVertexBuffer(this.vertexBufferId);
        configureGeometryAttributes(this.stride);
        bindInstanceIdAttribute(visibleIdBufferId);
        ChaosEngineGl.bindElementBuffer(this.indexBufferId);
        ChaosEngineGl.unbindVertexBuffer();
        ChaosEngineGl.unbindVertexArray();

        ChaosEngineGl.bindVertexArray(this.packVertexArrayId);
        ChaosEngineGl.bindVertexBuffer(this.vertexBufferId);
        configurePackAttributes(this.stride);
        ChaosEngineGl.bindElementBuffer(this.indexBufferId);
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

    public int getVertexStrideInts() {
        return this.stride / Integer.BYTES;
    }

    public int getVertexDataTextureId() {
        return this.vertexDataTextureId;
    }

    public boolean supportsPackTextureView() {
        return this.stride % Integer.BYTES == 0;
    }

    public void bindPackLayout() {
        ChaosEngineGl.bindVertexArray(this.packVertexArrayId);
    }

    public ArenaMesh upload(ChaosGpuGeoMesh mesh) {
        ArenaMesh existing = this.uploadedMeshes.get(mesh);
        if (existing != null) {
            return existing;
        }

        if (mesh.getVertexStride() != this.stride) {
            throw new IllegalArgumentException("ChaosEngine mesh arena stride mismatch: expected "
                    + this.stride + " but mesh uses " + mesh.getVertexStride());
        }

        int sourceVertices = mesh.getInstancedVertexCount();
        ByteBuffer source = MemoryUtil.memAlloc(Math.max(1, sourceVertices * this.stride))
                .order(ByteOrder.nativeOrder());
        ByteBuffer vertices = MemoryUtil.memAlloc(Math.max(1, sourceVertices * this.stride))
                .order(ByteOrder.nativeOrder());
        IntBuffer indices = MemoryUtil.memAllocInt(Math.max(1, sourceVertices * 2));
        try {
            if (sourceVertices > 0) {
                source.limit(sourceVertices * this.stride);
                ChaosEngineGl.readBufferRange(mesh.getVertexBufferId(), 0L, source);
            }
            ArenaMesh created = index(mesh.getCubeRanges(), source, vertices, indices);
            vertices.position(0).limit(created.vertexCount() * this.stride);
            indices.flip();
            if (created.vertexCount() > 0) {
                ensureVertexCapacity(this.usedVertices + created.vertexCount());
                ensureIndexCapacity(this.usedIndices + indices.remaining());
                ChaosEngineGl.uploadVertexRange(
                        this.vertexBufferId, (long) this.usedVertices * this.stride, vertices);
                ChaosEngineGl.uploadStorageRange(
                        this.indexBufferId, (long) this.usedIndices * Integer.BYTES, indices);
            }
            ChaosGlDebug.check("ChaosEngineMeshArena.upload");

            ArenaMesh placed = created.placedAt(this.usedIndices, this.usedVertices);
            this.usedVertices += created.vertexCount();
            this.usedIndices += created.indexCount(0);
            this.uploadedMeshes.put(mesh, placed);
            return placed;
        } finally {
            MemoryUtil.memFree(source);
            MemoryUtil.memFree(vertices);
            MemoryUtil.memFree(indices);
        }
    }

    private ArenaMesh index(
            ChaosGpuGeoMesh.CubeRanges cubes, ByteBuffer source, ByteBuffer vertices, IntBuffer indices) {
        Integer[] order = new Integer[cubes.count()];
        float largest = 0.0f;
        for (int cube = 0; cube < order.length; cube++) {
            order[cube] = cube;
            largest = Math.max(largest, cubes.largestSide(cube));
        }
        Arrays.sort(order, (a, b) -> Float.compare(cubes.largestSide(b), cubes.largestSide(a)));

        float[] minSides = {0.0f, largest * LOD1_SIDE_FRACTION, largest * LOD2_SIDE_FRACTION};
        int[] indexCounts = new int[LOD_LEVELS];
        int vertexCount = 0;
        for (int cube : order) {
            int first = cubes.firstVertex(cube);
            int count = cubes.vertexCount(cube);
            int cubeFirstIndex = indices.position();
            int cubeFirstUnique = vertexCount;
            for (int corner = 0; corner < count; corner++) {
                int sourceOffset = (first + corner) * this.stride;
                int unique = findVertex(vertices, cubeFirstUnique, vertexCount, source, sourceOffset);
                if (unique < 0) {
                    unique = vertexCount++;
                    copyVertex(source, sourceOffset, vertices, unique * this.stride);
                }
                indices.put(unique);
            }
            if (cubes.isFlat(cube)) {
                int end = indices.position();
                for (int triangle = cubeFirstIndex; triangle < end; triangle += 3) {
                    indices.put(indices.get(triangle));
                    indices.put(indices.get(triangle + 2));
                    indices.put(indices.get(triangle + 1));
                }
            }
            for (int level = 0; level < LOD_LEVELS; level++) {
                if (cubes.largestSide(cube) >= minSides[level]) {
                    indexCounts[level] = indices.position();
                }
            }
        }
        return new ArenaMesh(0, 0, vertexCount, indexCounts);
    }

    private int findVertex(ByteBuffer vertices, int from, int to, ByteBuffer source, int sourceOffset) {
        for (int candidate = from; candidate < to; candidate++) {
            int offset = candidate * this.stride;
            boolean same = true;
            for (int word = 0; word < this.stride; word += Integer.BYTES) {
                if (vertices.getInt(offset + word) != source.getInt(sourceOffset + word)) {
                    same = false;
                    break;
                }
            }
            if (same) {
                return candidate;
            }
        }
        return -1;
    }

    private void copyVertex(ByteBuffer source, int sourceOffset, ByteBuffer target, int targetOffset) {
        for (int word = 0; word < this.stride; word += Integer.BYTES) {
            target.putInt(targetOffset + word, source.getInt(sourceOffset + word));
        }
    }

    private void ensureVertexCapacity(int requiredVertices) {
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
        this.capacityVertices = newCapacity;
    }

    private void ensureIndexCapacity(int requiredIndices) {
        if (requiredIndices <= this.capacityIndices) {
            return;
        }
        int newCapacity = this.capacityIndices;
        while (newCapacity < requiredIndices) {
            newCapacity = newCapacity + (newCapacity >> 1) + 1024;
        }
        ChaosEngineGl.growStorageBuffer(
                this.indexBufferId,
                (long) newCapacity * Integer.BYTES,
                (long) this.usedIndices * Integer.BYTES,
                ChaosEngineGl.BufferUsage.STATIC);
        this.capacityIndices = newCapacity;
    }

    public void rebindVisibleIdBuffer(int visibleIdBufferId) {
        ChaosEngineGl.bindVertexArray(this.vertexArrayId);
        bindInstanceIdAttribute(visibleIdBufferId);
        ChaosEngineGl.unbindVertexBuffer();
        ChaosEngineGl.unbindVertexArray();
        ChaosGlDebug.check("ChaosEngineMeshArena.rebindVisibleIdBuffer");
    }

    public void bind() {
        ChaosEngineGl.bindVertexArray(this.vertexArrayId);
    }

    public void unbind() {
        ChaosEngineGl.unbindVertexArray();
    }

    public record ArenaMesh(
            int firstIndex, int baseVertex, int vertexCount, int[] indexCounts) {
        public int indexCount(int level) {
            return this.indexCounts[level];
        }

        private ArenaMesh placedAt(int firstIndex, int baseVertex) {
            return new ArenaMesh(
                    firstIndex, baseVertex, this.vertexCount, this.indexCounts);
        }
    }

    @Override
    public void close() {
        ChaosEngineGl.deleteVertexArray(this.vertexArrayId);
        ChaosEngineGl.deleteVertexArray(this.packVertexArrayId);
        ChaosEngineGl.deleteTexture(this.vertexDataTextureId);
        ChaosEngineGl.deleteBuffer(this.vertexBufferId);
        ChaosEngineGl.deleteBuffer(this.indexBufferId);
        this.uploadedMeshes.clear();
        this.usedVertices = 0;
        this.capacityVertices = 0;
        this.usedIndices = 0;
        this.capacityIndices = 0;
    }
}
