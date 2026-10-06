package dev.elifian.chaoslib.common.molang.query.bone;

import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.cache.object.GeoCube;
import dev.elifian.chaoslib.common.cache.object.GeoLocator;
import dev.elifian.chaoslib.common.cache.object.GeoQuad;
import dev.elifian.chaoslib.common.molang.MolangQueryNames;
import dev.elifian.chaoslib.common.molang.MolangRuntime;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class MolangBoneQueryProviderTest {
    private static final double EPSILON = 1.0e-6d;

    @Test
    void originIsPivot() {
        GeoBone bone = new GeoBone(null, "root", 4.0f, 8.0f, 12.0f, 0.0f, 0.0f, 0.0f);

        Map<String, MolangRuntime.MolangValue> origin = new MolangBoneQueryProvider(bone, name -> Optional.of(bone))
                .getQueryValue(MolangQueryNames.BONE_ORIGIN).asObjectMap();

        assertEquals(4.0d, origin.get("x").asNumber(), EPSILON);
        assertEquals(8.0d, origin.get("y").asNumber(), EPSILON);
        assertEquals(12.0d, origin.get("z").asNumber(), EPSILON);
    }

    @Test
    void locatorOffset() {
        GeoBone bone = new GeoBone(null, "root", 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
        bone.getLocators().add(new GeoLocator("tip", 1.0f, 2.0f, 3.0f, 0.0f, 0.0f, 0.0f));

        Map<String, MolangRuntime.MolangValue> offset = new MolangBoneQueryProvider(bone, name -> Optional.of(bone))
                .callQuery(MolangQueryNames.GET_LOCATOR_OFFSET, List.of(MolangRuntime.MolangValue.string("tip"))).asObjectMap();

        assertEquals(1.0d, offset.get("x").asNumber(), EPSILON);
        assertEquals(2.0d, offset.get("y").asNumber(), EPSILON);
        assertEquals(3.0d, offset.get("z").asNumber(), EPSILON);
    }

    @Test
    void rootLocatorOffset() {
        GeoBone root = new GeoBone(null, "root", 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
        root.getLocators().add(new GeoLocator("tip", 1.0f, 2.0f, 3.0f, 0.0f, 0.0f, 0.0f));
        GeoBone child = new GeoBone(root, "child", 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);

        Map<String, MolangRuntime.MolangValue> offset = new MolangBoneQueryProvider(child, name -> Optional.of(child))
                .callQuery(MolangQueryNames.GET_ROOT_LOCATOR_OFFSET, List.of(MolangRuntime.MolangValue.string("tip"))).asObjectMap();

        assertEquals(3.0d, offset.get("z").asNumber(), EPSILON);
    }

    @Test
    void orientationMatrixDiagonal() {
        GeoBone bone = new GeoBone(null, "root", 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
        bone.setLocalSpaceMatrix(new Matrix4f().scaling(2.0f, 3.0f, 4.0f));

        Map<String, MolangRuntime.MolangValue> matrix = new MolangBoneQueryProvider(bone, name -> Optional.of(bone))
                .getQueryValue(MolangQueryNames.BONE_ORIENTATION_MATRIX).asObjectMap();

        assertEquals(2.0d, matrix.get("m00").asNumber(), EPSILON);
        assertEquals(3.0d, matrix.get("m11").asNumber(), EPSILON);
        assertEquals(4.0d, matrix.get("m22").asNumber(), EPSILON);
    }

    @Test
    void aabbOfUnitCube() {
        GeoBone bone = new GeoBone(null, "root", 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
        bone.getCubes().add(new GeoCube(new GeoQuad[0], new Vector3d(0.0d, 0.0d, 0.0d), new Vector3d(0.0d, 0.0d, 0.0d), new Vector3d(16.0d, 16.0d, 16.0d), 0.0d, false));

        Map<String, MolangRuntime.MolangValue> aabb = new MolangBoneQueryProvider(bone, name -> Optional.of(bone))
                .getQueryValue(MolangQueryNames.BONE_AABB).asObjectMap();
        Map<String, MolangRuntime.MolangValue> size = aabb.get("size").asObjectMap();
        Map<String, MolangRuntime.MolangValue> center = aabb.get("center").asObjectMap();

        assertEquals(1.0d, size.get("x").asNumber(), EPSILON);
        assertEquals(1.0d, size.get("y").asNumber(), EPSILON);
        assertEquals(1.0d, size.get("z").asNumber(), EPSILON);
        assertEquals(-0.5d, center.get("x").asNumber(), EPSILON);
        assertEquals(-0.5d, center.get("y").asNumber(), EPSILON);
        assertEquals(0.5d, center.get("z").asNumber(), EPSILON);
    }
}
