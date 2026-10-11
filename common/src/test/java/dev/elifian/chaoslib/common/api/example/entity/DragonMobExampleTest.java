package dev.elifian.chaoslib.common.api.example.entity;

import dev.elifian.chaoslib.common.api.example.model.DragonMobModelExample;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime.EvaluatedBonePose;
import dev.elifian.chaoslib.common.loading.GeoModelLoader;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartServerAnimationRuntime;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class DragonMobExampleTest {
    private static final Set<String> TRACKED = Set.of("head", "wing_left_tip", "tail_tip");

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void restPoseFacesAwayFromYaw() {
        Map<String, GeoTrackedBonePose> poses = poses(Map.of(), 0.0d, 70.0d, 0.0d, 0.0f);

        assertPosition(poses.get("head"), 0.0d, 71.1875d, 1.3125d);
        assertPosition(poses.get("wing_left_tip"), 2.1875d, 71.25d, 0.25d);
        assertPosition(poses.get("tail_tip"), 0.0d, 71.0d, -1.5625d);
    }

    @Test
    void restPoseFollowsEntity() {
        Map<String, GeoTrackedBonePose> poses = poses(Map.of(), 10.0d, 64.0d, -5.0d, 90.0f);

        assertPosition(poses.get("head"), 8.6875d, 65.1875d, -5.0d);
    }

    @Test
    void bodyOffsetRaisesHead() {
        Map<String, EvaluatedBonePose> evaluated = Map.of("body", new EvaluatedBonePose(0.0f, 16.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f, 1.0f, 1.0f));

        assertPosition(poses(evaluated, 0.0d, 70.0d, 0.0d, 0.0f).get("head"), 0.0d, 72.1875d, 1.3125d);
    }

    @Test
    void neckBendRaisesHead() {
        float quarterTurn = (float) Math.toRadians(90.0d);
        Map<String, EvaluatedBonePose> evaluated = Map.of("neck", new EvaluatedBonePose(0.0f, 0.0f, 0.0f, quarterTurn, 0.0f, 0.0f, 1.0f, 1.0f, 1.0f));

        assertPosition(poses(evaluated, 0.0d, 70.0d, 0.0d, 0.0f).get("head"), 0.0d, 71.75d, 0.75d);
    }

    private static Map<String, GeoTrackedBonePose> poses(Map<String, EvaluatedBonePose> evaluated, double x, double y, double z, float yaw) {
        BakedGeoModel model = GeoModelLoader.load(DragonMobModelExample.MODEL, new EmptyServerResourceManager());
        return GeoMultipartServerAnimationRuntime.buildWorldPoses(model, evaluated, TRACKED, x, y, z, yaw);
    }

    private static void assertPosition(GeoTrackedBonePose pose, double x, double y, double z) {
        assertEquals(x, pose.x(), 1.0e-4d);
        assertEquals(y, pose.y(), 1.0e-4d);
        assertEquals(z, pose.z(), 1.0e-4d);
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
        public Map<ResourceLocation, List<Resource>> listResourceStacks(String path, Predicate<ResourceLocation> filter) {
            return Map.of();
        }

        @Override
        public Stream<PackResources> listPacks() {
            return Stream.empty();
        }
    }
}
