package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuAttributeType;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInput;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInputDescriptor;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ClientOnly
public final class ChaosEngineMeshArena implements AutoCloseable {
    private static final int AXIS_NORMAL_MIN = 120;
    private static final int AXIS_NORMAL_SLACK = 8;
    private static final int PROXY_LEVEL = 3;
    private static final float LOD1_MIN_SIDE = 1.0f / 16.0f;
    private static final float LOD2_MIN_SIDE = 2.0f / 16.0f;
    private static final float PROXY_INSET_STEP = 0.008f;
    private static final int PROXY_INSET_RANKS = 4;
    private static final int BOX_VERTICES = 24;
    private static final int BOX_INDICES = 36;

    private final Map<UploadKey, ArenaMesh> uploadedMeshes = new HashMap<>();
    private ChaosGpuVertexInput vertexArrayId;
    private final ChaosGpuVertexInput packVertexArrayId;
    private final ChaosGpuBuffer vertexBufferId;
    private final ChaosGpuTexture vertexDataTextureId;
    private final int stride;
    private final ChaosGpuBuffer indexBufferId;
    private int capacityVertices;
    private int usedVertices;
    private int capacityIndices;
    private int usedIndices;

    public ChaosEngineMeshArena(int initialVertexCapacity, int vertexStride, ChaosGpuBuffer visibleIdBufferId) {
        this.stride = vertexStride;
        this.capacityVertices = Math.max(1024, initialVertexCapacity);
        this.vertexBufferId = ChaosGpu.executor().createBuffer("ChaosEngineMeshArena.vertices",
                (long) this.capacityVertices * this.stride, ChaosGpuBufferUsage.STATIC);
        this.capacityIndices = this.capacityVertices * 2;
        this.indexBufferId = ChaosGpu.executor().createBuffer("ChaosEngineMeshArena.indices",
                (long) this.capacityIndices * Integer.BYTES, ChaosGpuBufferUsage.STATIC);
        this.vertexDataTextureId = ChaosGpu.executor().createTextureBuffer(
                "ChaosEngineMeshArena.vertexData", this.vertexBufferId, ChaosGpuTextureBufferFormat.R32I);
        this.vertexArrayId = createGeometryInput(visibleIdBufferId);
        this.packVertexArrayId = ChaosGpu.executor().createVertexInput(
                configurePackAttributes(ChaosGpuVertexInputDescriptor.create("ChaosEngineMeshArena.pack"))
                        .indices(this.indexBufferId));
        ChaosGpu.executor().checkErrors("ChaosEngineMeshArena.<init>");
    }

    private ChaosGpuVertexInput createGeometryInput(ChaosGpuBuffer visibleIdBufferId) {
        return ChaosGpu.executor().createVertexInput(
                configureGeometryAttributes(ChaosGpuVertexInputDescriptor.create("ChaosEngineMeshArena.geometry"))
                        .integers(ChaosGpuLayout.ATTRIBUTE_INSTANCE_ID, visibleIdBufferId, 1,
                                ChaosGpuAttributeType.UNSIGNED_INT,
                                Integer.BYTES, 0L)
                        .instanced(1)
                        .indices(this.indexBufferId));
    }

    private ChaosGpuVertexInputDescriptor configureGeometryAttributes(ChaosGpuVertexInputDescriptor descriptor) {
        ChaosGpuBuffer buffer = this.vertexBufferId;
        int stride = this.stride;
        return descriptor
                .floats(0, buffer, 3, ChaosGpuAttributeType.FLOAT, stride, ChaosGpuLayout.MESH_VERTEX_POSITION_OFFSET)
                .normalized(1, buffer, 4, ChaosGpuAttributeType.UNSIGNED_BYTE, stride,
                        ChaosGpuLayout.MESH_VERTEX_COLOR_OFFSET)
                .floats(2, buffer, 2, ChaosGpuAttributeType.FLOAT, stride, ChaosGpuLayout.MESH_VERTEX_UV0_OFFSET)
                .integers(3, buffer, 1, ChaosGpuAttributeType.SIGNED_INT, stride,
                        ChaosGpuLayout.MESH_VERTEX_BONE_INDEX_OFFSET)
                .normalized(4, buffer, 4, ChaosGpuAttributeType.BYTE, stride, ChaosGpuLayout.MESH_VERTEX_NORMAL_OFFSET)
                .floats(5, buffer, 2, ChaosGpuAttributeType.FLOAT, stride,
                        ChaosGpuLayout.MESH_VERTEX_MID_TEX_COORD_OFFSET)
                .normalized(6, buffer, 4, ChaosGpuAttributeType.BYTE, stride,
                        ChaosGpuLayout.MESH_VERTEX_TANGENT_OFFSET);
    }

    private ChaosGpuVertexInputDescriptor configurePackAttributes(ChaosGpuVertexInputDescriptor descriptor) {
        ChaosGpuBuffer buffer = this.vertexBufferId;
        int stride = this.stride;
        return descriptor
                .floats(ChaosGpuLayout.ATTRIBUTE_PACK_POSITION, buffer, 3, ChaosGpuAttributeType.FLOAT, stride,
                        ChaosGpuLayout.MESH_VERTEX_POSITION_OFFSET)
                .normalized(ChaosGpuLayout.ATTRIBUTE_PACK_COLOR, buffer, 4, ChaosGpuAttributeType.UNSIGNED_BYTE, stride,
                        ChaosGpuLayout.MESH_VERTEX_COLOR_OFFSET)
                .floats(ChaosGpuLayout.ATTRIBUTE_PACK_UV0, buffer, 2, ChaosGpuAttributeType.FLOAT, stride,
                        ChaosGpuLayout.MESH_VERTEX_UV0_OFFSET)
                .normalized(ChaosGpuLayout.ATTRIBUTE_PACK_NORMAL, buffer, 4, ChaosGpuAttributeType.BYTE, stride,
                        ChaosGpuLayout.MESH_VERTEX_NORMAL_OFFSET)
                .floats(ChaosGpuLayout.ATTRIBUTE_PACK_MID_TEX_COORD,
                        buffer,
                        2,
                        ChaosGpuAttributeType.FLOAT,
                        stride,
                        ChaosGpuLayout.MESH_VERTEX_MID_TEX_COORD_OFFSET)
                .normalized(ChaosGpuLayout.ATTRIBUTE_PACK_TANGENT, buffer, 4, ChaosGpuAttributeType.BYTE, stride,
                        ChaosGpuLayout.MESH_VERTEX_TANGENT_OFFSET);
    }

    public int getVertexStrideInts() {
        return this.stride / Integer.BYTES;
    }

    public ChaosGpuTexture getVertexDataTextureId() {
        return this.vertexDataTextureId;
    }

    public boolean supportsPackTextureView() {
        return this.stride % Integer.BYTES == 0;
    }

    public void bindPackLayout(ChaosGpuRenderPass pass) {
        pass.setVertexInput(this.packVertexArrayId);
        pass.constantIntegerAttribute(ChaosGpuLayout.ATTRIBUTE_PACK_OVERLAY, 0, 10);
        pass.constantIntegerAttribute(ChaosGpuLayout.ATTRIBUTE_PACK_LIGHTMAP, 240, 240);
        pass.constantIntegerAttribute(ChaosGpuLayout.ATTRIBUTE_PACK_ENTITY_ID, 0, 0, 0);
    }

    public ArenaMesh upload(ChaosGpuGeoMesh mesh, BitSet fixedBones) {
        UploadKey key = new UploadKey(mesh, fixedBones);
        ArenaMesh existing = this.uploadedMeshes.get(key);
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
        int proxyCapacity = mesh.getCubeRanges().count();
        ByteBuffer vertices = MemoryUtil.memAlloc(
                        Math.max(1, (sourceVertices + proxyCapacity * BOX_VERTICES) * this.stride))
                .order(ByteOrder.nativeOrder());
        int rawCapacity = Math.max(1, sourceVertices * 2 + proxyCapacity * BOX_INDICES);
        IntBuffer raw = MemoryUtil.memAllocInt(rawCapacity);
        IntBuffer indices = MemoryUtil.memAllocInt(rawCapacity * ChaosGpuLayout.MESH_LOD_LEVELS);
        try {
            if (sourceVertices > 0) {
                source.limit(sourceVertices * this.stride);
                ChaosGpu.executor().readBuffer(mesh.getVertexBufferId(), 0L, source);
            }
            ArenaMesh created = index(mesh.getCubeRanges(), source, vertices, raw, indices, fixedBones);
            vertices.position(0).limit(created.vertexCount() * this.stride);
            indices.flip();
            if (created.vertexCount() > 0) {
                ensureVertexCapacity(this.usedVertices + created.vertexCount());
                ensureIndexCapacity(this.usedIndices + indices.remaining());
                ChaosGpu.executor().writeBuffer(
                        this.vertexBufferId, (long) this.usedVertices * this.stride, vertices);
                ChaosGpu.executor().writeBuffer(
                        this.indexBufferId, (long) this.usedIndices * Integer.BYTES, indices);
            }
            ChaosGpu.executor().checkErrors("ChaosEngineMeshArena.upload");

            ArenaMesh placed = created.placedAt(this.usedIndices, this.usedVertices);
            this.usedVertices += created.vertexCount();
            this.usedIndices += created.totalIndexCount();
            this.uploadedMeshes.put(key, placed);
            return placed;
        } finally {
            MemoryUtil.memFree(source);
            MemoryUtil.memFree(vertices);
            MemoryUtil.memFree(raw);
            MemoryUtil.memFree(indices);
        }
    }

    private ArenaMesh index(ChaosGpuGeoMesh.CubeRanges cubes, ByteBuffer source, ByteBuffer vertices,
            IntBuffer raw, IntBuffer indices, BitSet fixedBones) {
        Integer[] order = new Integer[cubes.count()];
        for (int cube = 0; cube < order.length; cube++) {
            order[cube] = cube;
        }
        Arrays.sort(order, (a, b) -> Float.compare(cubes.largestSide(b), cubes.largestSide(a)));

        float[] minSides = {0.0f, LOD1_MIN_SIDE, LOD2_MIN_SIDE};
        int[] levelEnds = new int[ChaosGpuLayout.MESH_LOD_LEVELS];
        BitSet doubleSided = new BitSet();
        int vertexCount = 0;
        for (int cube : order) {
            int first = cubes.firstVertex(cube);
            int count = cubes.vertexCount(cube);
            int cubeFirstIndex = raw.position();
            int cubeFirstUnique = vertexCount;
            for (int corner = 0; corner < count; corner++) {
                int sourceOffset = (first + corner) * this.stride;
                int unique = findVertex(vertices, cubeFirstUnique, vertexCount, source, sourceOffset);
                if (unique < 0) {
                    unique = vertexCount++;
                    copyVertex(source, sourceOffset, vertices, unique * this.stride);
                }
                raw.put(unique);
            }
            if (cubes.isFlat(cube)) {
                int end = raw.position();
                for (int triangle = cubeFirstIndex; triangle < end; triangle += 3) {
                    raw.put(raw.get(triangle));
                    raw.put(raw.get(triangle + 2));
                    raw.put(raw.get(triangle + 1));
                }
                doubleSided.set(cubeFirstIndex / 3, raw.position() / 3);
            }
            for (int level = 0; level < PROXY_LEVEL; level++) {
                if (cubes.largestSide(cube) >= minSides[level]) {
                    levelEnds[level] = raw.position();
                }
            }
        }

        int[] levelStarts = new int[ChaosGpuLayout.MESH_LOD_LEVELS];
        int fullIndexCount = raw.position();
        int proxyVertexCount = appendProxy(cubes, source, vertices, raw, vertexCount);
        int proxyIndexCount = raw.position() - fullIndexCount;
        if (proxyIndexCount > 0 && proxyIndexCount < levelEnds[PROXY_LEVEL - 1]) {
            vertexCount += proxyVertexCount;
            levelStarts[PROXY_LEVEL] = fullIndexCount;
            levelEnds[PROXY_LEVEL] = raw.position();
        } else {
            levelEnds[PROXY_LEVEL] = levelEnds[PROXY_LEVEL - 1];
        }

        int[] laneOffsets = new int[ChaosGpuLayout.MESH_LANES];
        int[] laneCounts = new int[ChaosGpuLayout.MESH_LANES];
        for (int level = 0; level < ChaosGpuLayout.MESH_LOD_LEVELS; level++) {
            int levelStart = indices.position();
            for (int group = 0; group < ChaosGpuLayout.MESH_ALWAYS_GROUP + 1; group++) {
                int lane = level * ChaosGpuLayout.MESH_FACE_GROUPS + group;
                laneOffsets[lane] = indices.position();
                for (int triangle = levelStarts[level]; triangle < levelEnds[level]; triangle += 3) {
                    int triangleGroup = doubleSided.get(triangle / 3)
                            ? ChaosGpuLayout.MESH_ALWAYS_GROUP
                            : faceGroup(vertices, raw.get(triangle), fixedBones);
                    if (triangleGroup == group) {
                        indices.put(raw.get(triangle)).put(raw.get(triangle + 1)).put(raw.get(triangle + 2));
                    }
                }
                laneCounts[lane] = indices.position() - laneOffsets[lane];
            }
            laneOffsets[level * ChaosGpuLayout.MESH_FACE_GROUPS + ChaosGpuLayout.MESH_ALL_GROUP] = levelStart;
            laneCounts[level * ChaosGpuLayout.MESH_FACE_GROUPS + ChaosGpuLayout.MESH_ALL_GROUP] = indices.position()
                    - levelStart;
        }
        return new ArenaMesh(0, 0, vertexCount, laneCounts, laneOffsets, indices.position());
    }

    private int faceGroup(ByteBuffer vertices, int vertex, BitSet fixedBones) {
        int offset = vertex * this.stride;
        if (!fixedBones.get(Math.max(vertices.getInt(offset + ChaosGpuLayout.MESH_VERTEX_BONE_INDEX_OFFSET), 0))) {
            return ChaosGpuLayout.MESH_ALWAYS_GROUP;
        }
        int group = ChaosGpuLayout.MESH_ALWAYS_GROUP;
        for (int axis = 0; axis < 3; axis++) {
            int component = vertices.get(offset + ChaosGpuLayout.MESH_VERTEX_NORMAL_OFFSET + axis);
            if (Math.abs(component) >= AXIS_NORMAL_MIN) {
                group = axis * 2 + (component > 0 ? 0 : 1);
            } else if (Math.abs(component) > AXIS_NORMAL_SLACK) {
                return ChaosGpuLayout.MESH_ALWAYS_GROUP;
            }
        }
        return group;
    }

    private int appendProxy(
            ChaosGpuGeoMesh.CubeRanges cubes, ByteBuffer source, ByteBuffer vertices, IntBuffer indices, int base) {
        Map<Integer, float[]> bounds = new LinkedHashMap<>();
        Map<Integer, Integer> templates = new LinkedHashMap<>();
        Map<Integer, Float> templateSides = new LinkedHashMap<>();
        for (int cube = 0; cube < cubes.count(); cube++) {
            if (cubes.isFlat(cube) || cubes.vertexCount(cube) == 0) {
                continue;
            }
            int first = cubes.firstVertex(cube);
            int bone = source.getInt(first * this.stride + ChaosGpuLayout.MESH_VERTEX_BONE_INDEX_OFFSET);
            float[] box = bounds.computeIfAbsent(bone, key -> new float[] {
                    Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                    Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY});
            for (int corner = 0; corner < cubes.vertexCount(cube); corner++) {
                int offset = (first + corner) * this.stride + ChaosGpuLayout.MESH_VERTEX_POSITION_OFFSET;
                for (int axis = 0; axis < 3; axis++) {
                    float value = source.getFloat(offset + axis * Float.BYTES);
                    box[axis] = Math.min(box[axis], value);
                    box[axis + 3] = Math.max(box[axis + 3], value);
                }
            }
            if (cubes.largestSide(cube) > templateSides.getOrDefault(bone, -1.0f)) {
                templateSides.put(bone, cubes.largestSide(cube));
                templates.put(bone, cube);
            }
        }

        int written = 0;
        float[] corner = new float[3];
        float[][] corners = new float[4][3];
        List<float[]> ordered = new ArrayList<>(bounds.values());
        ordered.sort((a, b) -> Float.compare(boxVolume(b), boxVolume(a)));
        for (Map.Entry<Integer, float[]> entry : bounds.entrySet()) {
            float[] box = inset(entry.getValue(), ordered.indexOf(entry.getValue()));
            int templateCube = templates.get(entry.getKey());
            int template = cubes.firstVertex(templateCube) * this.stride;
            for (int axis = 0; axis < 3; axis++) {
                int u = (axis + 1) % 3;
                int v = (axis + 2) % 3;
                for (int sign = 0; sign < 2; sign++) {
                    for (int index = 0; index < 4; index++) {
                        corner[axis] = sign == 1 ? box[axis + 3] : box[axis];
                        corner[u] = index == 1 || index == 2 ? box[u + 3] : box[u];
                        corner[v] = index >= 2 ? box[v + 3] : box[v];
                        System.arraycopy(corner, 0, corners[index], 0, 3);
                    }
                    float nx = (corners[1][1] - corners[0][1]) * (corners[2][2] - corners[0][2])
                            - (corners[1][2] - corners[0][2]) * (corners[2][1] - corners[0][1]);
                    float ny = (corners[1][2] - corners[0][2]) * (corners[2][0] - corners[0][0])
                            - (corners[1][0] - corners[0][0]) * (corners[2][2] - corners[0][2]);
                    float nz = (corners[1][0] - corners[0][0]) * (corners[2][1] - corners[0][1])
                            - (corners[1][1] - corners[0][1]) * (corners[2][0] - corners[0][0]);
                    float facing = (axis == 0 ? nx : axis == 1 ? ny : nz) * (sign == 1 ? 1.0f : -1.0f);
                    int first = base + written;
                    for (int index = 0; index < 4; index++) {
                        int uvSource = faceCorner(cubes, source, templateCube, axis, sign, u, v,
                                index == 1 || index == 2, index >= 2);
                        writeProxyVertex(source, uvSource < 0 ? template : uvSource, vertices,
                                (first + index) * this.stride, corners[index], axis, sign == 1 ? 127 : -127);
                    }
                    written += 4;
                    if (facing >= 0.0f) {
                        indices.put(first).put(first + 1).put(first + 2);
                        indices.put(first).put(first + 2).put(first + 3);
                    } else {
                        indices.put(first).put(first + 2).put(first + 1);
                        indices.put(first).put(first + 3).put(first + 2);
                    }
                }
            }
        }
        return written;
    }

    private static float boxVolume(float[] box) {
        return (box[3] - box[0]) * (box[4] - box[1]) * (box[5] - box[2]);
    }

    private static float[] inset(float[] box, int rank) {
        float amount = PROXY_INSET_STEP * Math.min(rank, PROXY_INSET_RANKS);
        float[] result = new float[6];
        for (int axis = 0; axis < 3; axis++) {
            float shrink = Math.min(amount, (box[axis + 3] - box[axis]) * 0.25f);
            result[axis] = box[axis] + shrink;
            result[axis + 3] = box[axis + 3] - shrink;
        }
        return result;
    }

    private void writeProxyVertex(
            ByteBuffer source, int template, ByteBuffer target, int offset, float[] position, int axis, int normal) {
        copyVertex(source, template, target, offset);
        for (int component = 0; component < 3; component++) {
            target.putFloat(offset + ChaosGpuLayout.MESH_VERTEX_POSITION_OFFSET + component * Float.BYTES,
                    position[component]);
            target.put(offset + ChaosGpuLayout.MESH_VERTEX_NORMAL_OFFSET + component, (byte) (component == axis ? normal
                    : 0));
        }
    }

    private int faceCorner(ChaosGpuGeoMesh.CubeRanges cubes, ByteBuffer source, int cube,
            int axis, int sign, int u, int v, boolean maxU, boolean maxV) {
        int first = cubes.firstVertex(cube);
        int count = cubes.vertexCount(cube);
        float minU = Float.POSITIVE_INFINITY, maxUValue = Float.NEGATIVE_INFINITY;
        float minV = Float.POSITIVE_INFINITY, maxVValue = Float.NEGATIVE_INFINITY;
        for (int vertex = 0; vertex < count; vertex++) {
            int position = (first + vertex) * this.stride + ChaosGpuLayout.MESH_VERTEX_POSITION_OFFSET;
            float pu = source.getFloat(position + u * Float.BYTES);
            float pv = source.getFloat(position + v * Float.BYTES);
            minU = Math.min(minU, pu);
            maxUValue = Math.max(maxUValue, pu);
            minV = Math.min(minV, pv);
            maxVValue = Math.max(maxVValue, pv);
        }
        float targetU = maxU ? maxUValue : minU;
        float targetV = maxV ? maxVValue : minV;
        int best = -1;
        float bestDistance = Float.POSITIVE_INFINITY;
        for (int vertex = 0; vertex < count; vertex++) {
            int offset = (first + vertex) * this.stride;
            byte normal = source.get(offset + ChaosGpuLayout.MESH_VERTEX_NORMAL_OFFSET + axis);
            if (sign == 1 ? normal <= 0 : normal >= 0) {
                continue;
            }
            float du = source.getFloat(offset + ChaosGpuLayout.MESH_VERTEX_POSITION_OFFSET + u * Float.BYTES) - targetU;
            float dv = source.getFloat(offset + ChaosGpuLayout.MESH_VERTEX_POSITION_OFFSET + v * Float.BYTES) - targetV;
            float distance = du * du + dv * dv;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = offset;
            }
        }
        return best;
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
        ChaosGpu.executor().resizeBuffer(
                this.vertexBufferId,
                (long) newCapacity * this.stride,
                (long) this.usedVertices * this.stride);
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
        ChaosGpu.executor().resizeBuffer(
                this.indexBufferId,
                (long) newCapacity * Integer.BYTES,
                (long) this.usedIndices * Integer.BYTES);
        this.capacityIndices = newCapacity;
    }

    public void rebindVisibleIdBuffer(ChaosGpuBuffer visibleIdBufferId) {
        this.vertexArrayId.close();
        this.vertexArrayId = createGeometryInput(visibleIdBufferId);
        ChaosGpu.executor().checkErrors("ChaosEngineMeshArena.rebindVisibleIdBuffer");
    }

    public void bind(ChaosGpuRenderPass pass) {
        pass.setVertexInput(this.vertexArrayId);
    }

    public void unbind(ChaosGpuRenderPass pass) {
        pass.setVertexInput(null);
    }

    private record UploadKey(ChaosGpuGeoMesh mesh, BitSet fixedBones) {
    }

    public record ArenaMesh(
            int firstIndex, int baseVertex, int vertexCount, int[] laneCounts, int[] laneOffsets,
            int totalIndexCount) {
        public int indexCount(int lane) {
            return this.laneCounts[lane];
        }

        public int firstIndex(int lane) {
            return this.firstIndex + this.laneOffsets[lane];
        }

        private ArenaMesh placedAt(int firstIndex, int baseVertex) {
            return new ArenaMesh(firstIndex, baseVertex, this.vertexCount, this.laneCounts, this.laneOffsets,
                    this.totalIndexCount);
        }
    }

    @Override
    public void close() {
        this.vertexArrayId.close();
        this.packVertexArrayId.close();
        this.vertexDataTextureId.close();
        this.vertexBufferId.close();
        this.indexBufferId.close();
        this.uploadedMeshes.clear();
        this.usedVertices = 0;
        this.capacityVertices = 0;
        this.usedIndices = 0;
        this.capacityIndices = 0;
    }
}
