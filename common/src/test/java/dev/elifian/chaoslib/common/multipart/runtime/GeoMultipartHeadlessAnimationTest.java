package dev.elifian.chaoslib.common.multipart.runtime;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime;
import dev.elifian.chaoslib.common.loading.GeoModelLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GeoMultipartHeadlessAnimationTest {
    private static final ResourceLocation MODEL = ChaosLib.id("geo/example_multipart_entity.geo.json");
    private static final GeoAnimationRuntime.EvaluatedBonePose RAISED_TURNED = new GeoAnimationRuntime.EvaluatedBonePose(
            0.0f, 16.0f, 0.0f, 0.0f, 0.0f, 1.5707964f, 1.0f, 1.0f, 1.0f
    );

    @Test
    void bindPoseFollowsBodyYaw() {
        BakedGeoModel model = loadModel();
        Map<String, GeoTrackedBonePose> poses = GeoMultipartServerAnimationRuntime.buildWorldPoses(
                model, Map.of(), Set.of("head", "arm_left"), 10.0d, 64.0d, -5.0d, 90.0f
        );

        GeoTrackedBonePose head = poses.get("head");
        assertEquals(10.0d, head.x(), 1.0e-4d);
        assertEquals(65.5d, head.y(), 1.0e-4d);
        assertEquals(-5.0d, head.z(), 1.0e-4d);
        assertEquals(0.70710677f, head.qy(), 1.0e-5f);
        assertEquals(0.70710677f, head.qw(), 1.0e-5f);
        GeoTrackedBonePose arm = poses.get("arm_left");
        assertEquals(10.0d, arm.x(), 1.0e-4d);
        assertEquals(65.0d, arm.y(), 1.0e-4d);
        assertEquals(-4.6875d, arm.z(), 1.0e-4d);
    }

    @Test
    void animatedHeadMoves() {
        BakedGeoModel model = loadModel();
        Map<String, GeoTrackedBonePose> poses = GeoMultipartServerAnimationRuntime.buildWorldPoses(
                model, Map.of("head", RAISED_TURNED), Set.of("head"), 0.0d, 64.0d, 0.0d, 180.0f
        );

        GeoTrackedBonePose head = poses.get("head");
        assertEquals(0.0d, head.x(), 1.0e-4d);
        assertEquals(66.5d, head.y(), 1.0e-4d);
        assertEquals(0.0d, head.z(), 1.0e-4d);
        assertEquals(0.70710677f, head.qz(), 1.0e-5f);
        assertEquals(0.70710677f, head.qw(), 1.0e-5f);
    }

    @Test
    void cpuPoseMatchesHead() {
        BakedGeoModel model = loadModel();
        GeoMultipartServerAnimationRuntime.applyEvaluatedPoseToModel(model, Map.of("head", RAISED_TURNED));
        Map<String, GeoTrackedBonePose> poses = GeoMultipartServerAnimationRuntime.captureCpuRenderWorldPoses(
                model, Set.of("head"), 0.0d, 64.0d, 0.0d, 180.0f
        );

        GeoTrackedBonePose head = poses.get("head");
        assertEquals(66.5d, head.y(), 1.0e-4d);
        assertEquals(0.70710677f, head.qz(), 1.0e-5f);
        assertEquals(0.70710677f, head.qw(), 1.0e-5f);
    }

    @Test
    void posedBonesIncludeAncestors() {
        BakedGeoModel model = loadModel();

        assertEquals(
                Set.of("root", "shell_bottom", "shell_mid", "shell_top", "head"),
                new GeoMultipartModelCache().posedBones(MODEL, model, Set.of("head"))
        );
    }

    @Test
    void rootTransformRotatesWithYaw() {
        Matrix4f root = GeoMultipartServerAnimationRuntime.rootTransform(10.0d, 64.0d, -5.0d, 90.0f);

        Vector3f forward = root.transformPosition(new Vector3f(0.0f, 0.0f, 1.0f));
        assertEquals(11.0f, forward.x, 1.0e-5f);
        assertEquals(64.0f, forward.y, 1.0e-5f);
        assertEquals(-5.0f, forward.z, 1.0e-5f);
        Vector3f side = root.transformPosition(new Vector3f(1.0f, 0.0f, 0.0f));
        assertEquals(10.0f, side.x, 1.0e-5f);
        assertEquals(-6.0f, side.z, 1.0e-5f);
    }

    private static BakedGeoModel loadModel() {
        return GeoModelLoader.load(MODEL, new EmptyServerResourceManager());
    }

    private static final class EmptyServerResourceManager implements ResourceManager {
        @Override
        public Set<String> getNamespaces() {
            return Set.of();
        }

        @Override
        public Optional<Resource> getResource(ResourceLocation location) {
            return Optional.empty();
        }

        @Override
        public List<Resource> getResourceStack(ResourceLocation location) {
            return List.of();
        }

        @Override
        public Map<ResourceLocation, Resource> listResources(String path, Predicate<ResourceLocation> filter) {
            return Map.of();
        }

        @Override
        public Map<ResourceLocation, List<Resource>> listResourceStacks(
                String path,
                Predicate<ResourceLocation> filter
        ) {
            return Map.of();
        }

        @Override
        public Stream<PackResources> listPacks() {
            return Stream.empty();
        }
    }
}
