package dev.elifian.chaoslib.engine.block;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.elifian.chaoslib.loading.json.raw.Bone;
import dev.elifian.chaoslib.loading.json.raw.Cube;
import dev.elifian.chaoslib.loading.json.raw.Model;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves the rest-pose, model-space bounding box of a named bone in a {@code .geo.json} model, for
 * {@link dev.elifian.chaoslib.api.block.ChaosRetainedBlockInteraction}. Reads the raw model JSON directly
 * (not the shared, render-mutable {@link dev.elifian.chaoslib.cache.object.GeoBone} tree) so results never
 * depend on another animatable's current pose.
 */
public final class ChaosRetainedBlockParts {
    private static final Map<ResourceLocation, Map<String, AABB>> CACHE = new ConcurrentHashMap<>();

    private ChaosRetainedBlockParts() {
    }

    public static Optional<AABB> boneBounds(ResourceLocation model, String boneName) {
        return Optional.ofNullable(CACHE.computeIfAbsent(model, ChaosRetainedBlockParts::resolveAll).get(boneName));
    }

    private static Map<String, AABB> resolveAll(ResourceLocation modelResource) {
        try (InputStream stream = openModelResource(modelResource);
             InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            Model model = Model.fromJson(json);
            Bone[] bones = model.minecraftGeometry()[0].bones();

            Map<String, Bone> byName = new HashMap<>();
            for (Bone bone : bones) {
                byName.put(bone.name(), bone);
            }

            Map<String, Matrix4f> boneMatrices = new HashMap<>();
            Map<String, AABB> bounds = new HashMap<>();
            for (Bone bone : bones) {
                Matrix4f boneMatrix = boneModelMatrix(bone, byName, boneMatrices);
                Bounds accumulated = new Bounds();
                for (Cube cube : bone.cubes()) {
                    includeCube(accumulated, boneMatrix, cube);
                }
                if (accumulated.valid) {
                    bounds.put(bone.name(), new AABB(
                            accumulated.minX, accumulated.minY, accumulated.minZ,
                            accumulated.maxX, accumulated.maxY, accumulated.maxZ));
                }
            }
            return Map.copyOf(bounds);
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to resolve block interaction parts for model " + modelResource, exception);
        }
    }

    private static InputStream openModelResource(ResourceLocation modelResource) {
        String resourcePath = "assets/" + modelResource.getNamespace() + "/" + modelResource.getPath();
        ClassLoader contextClassLoader = Thread.currentThread().getContextClassLoader();
        InputStream stream = contextClassLoader == null ? null : contextClassLoader.getResourceAsStream(resourcePath);
        if (stream == null) {
            stream = ChaosRetainedBlockParts.class.getClassLoader().getResourceAsStream(resourcePath);
        }
        if (stream == null) {
            throw new IllegalStateException("Resource not found on classpath: " + resourcePath);
        }
        return stream;
    }

    private static Matrix4f boneModelMatrix(Bone bone, Map<String, Bone> byName, Map<String, Matrix4f> cache) {
        Matrix4f cached = cache.get(bone.name());
        if (cached != null) {
            return cached;
        }

        Bone parent = bone.parent() == null ? null : byName.get(bone.parent());
        Matrix4f parentMatrix = parent == null ? new Matrix4f() : boneModelMatrix(parent, byName, cache);

        float pivotX = (float) -bone.pivot()[0] / 16.0f;
        float pivotY = (float) bone.pivot()[1] / 16.0f;
        float pivotZ = (float) bone.pivot()[2] / 16.0f;
        float rotX = (float) Math.toRadians(-bone.rotation()[0]);
        float rotY = (float) Math.toRadians(-bone.rotation()[1]);
        float rotZ = (float) Math.toRadians(bone.rotation()[2]);

        Matrix4f matrix = new Matrix4f(parentMatrix)
                .translate(pivotX, pivotY, pivotZ)
                .rotateZ(rotZ)
                .rotateY(rotY)
                .rotateX(rotX)
                .translate(-pivotX, -pivotY, -pivotZ);
        cache.put(bone.name(), matrix);
        return matrix;
    }

    private static void includeCube(Bounds bounds, Matrix4f boneMatrix, Cube cube) {
        double[] origin = cube.origin();
        double[] size = cube.size();
        double[] pivot = cube.pivot();
        double[] rotation = cube.rotation();
        float inflate = cube.inflate() == null ? 0.0f : cube.inflate().floatValue() / 16.0f;

        float minX = (float) (-(origin[0] + size[0]) / 16.0d) - inflate;
        float maxX = (float) (-origin[0] / 16.0d) + inflate;
        float minY = (float) (origin[1] / 16.0d) - inflate;
        float maxY = (float) ((origin[1] + size[1]) / 16.0d) + inflate;
        float minZ = (float) (origin[2] / 16.0d) - inflate;
        float maxZ = (float) ((origin[2] + size[2]) / 16.0d) + inflate;

        Matrix4f cubeMatrix = new Matrix4f(boneMatrix)
                .translate((float) -pivot[0] / 16.0f, (float) pivot[1] / 16.0f, (float) pivot[2] / 16.0f)
                .rotateZ((float) Math.toRadians(rotation[2]))
                .rotateY((float) Math.toRadians(-rotation[1]))
                .rotateX((float) Math.toRadians(-rotation[0]))
                .translate((float) pivot[0] / 16.0f, (float) -pivot[1] / 16.0f, (float) -pivot[2] / 16.0f);

        include(bounds, cubeMatrix, minX, minY, minZ);
        include(bounds, cubeMatrix, minX, minY, maxZ);
        include(bounds, cubeMatrix, minX, maxY, minZ);
        include(bounds, cubeMatrix, minX, maxY, maxZ);
        include(bounds, cubeMatrix, maxX, minY, minZ);
        include(bounds, cubeMatrix, maxX, minY, maxZ);
        include(bounds, cubeMatrix, maxX, maxY, minZ);
        include(bounds, cubeMatrix, maxX, maxY, maxZ);
    }

    private static void include(Bounds bounds, Matrix4f matrix, float x, float y, float z) {
        Vector4f transformed = matrix.transform(new Vector4f(x, y, z, 1.0f));
        bounds.include(transformed.x, transformed.y, transformed.z);
    }

    private static final class Bounds {
        private boolean valid;
        private float minX = Float.POSITIVE_INFINITY;
        private float minY = Float.POSITIVE_INFINITY;
        private float minZ = Float.POSITIVE_INFINITY;
        private float maxX = Float.NEGATIVE_INFINITY;
        private float maxY = Float.NEGATIVE_INFINITY;
        private float maxZ = Float.NEGATIVE_INFINITY;

        private void include(float x, float y, float z) {
            this.valid = true;
            this.minX = Math.min(this.minX, x);
            this.minY = Math.min(this.minY, y);
            this.minZ = Math.min(this.minZ, z);
            this.maxX = Math.max(this.maxX, x);
            this.maxY = Math.max(this.maxY, y);
            this.maxZ = Math.max(this.maxZ, z);
        }
    }
}
