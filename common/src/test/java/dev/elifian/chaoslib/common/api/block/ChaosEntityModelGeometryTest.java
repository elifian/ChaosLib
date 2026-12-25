package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.cache.object.GeoCube;
import dev.elifian.chaoslib.common.cache.object.GeoQuad;
import dev.elifian.chaoslib.common.cache.object.GeoVertex;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
//#if MC >= 26.3
//$$ import net.minecraft.client.model.object.chest.ChestModel;
//#else
import net.minecraft.client.renderer.blockentity.ChestRenderer;
//#endif

final class ChaosEntityModelGeometryTest {
    private static final float EPSILON = 1.0e-5f;
    private static final float U0 = 0.5f;
    private static final float V0 = 0.25f;
    private static final float U1 = 0.75f;
    private static final float V1 = 0.5f;

    @Test
    void chestPartsBecomeNamedBones() {
        BakedGeoModel model = ChaosEntityModelGeometry.bake(chest(), U0, V0, U1, V1);

        assertEquals(Set.of("bottom", "lid", "lock"), model.boneNames());
        assertEquals(3, model.topLevelBones().size());
        for (GeoBone bone : model.topLevelBones()) {
            assertEquals(1, bone.getCubes().size());
            assertEquals(6, bone.getCubes().get(0).quads().length);
        }
    }

    @Test
    void lidPivotsAtItsHinge() {
        GeoBone lid = ChaosEntityModelGeometry.bake(chest(), U0, V0, U1, V1).getBone("lid").orElseThrow();

        assertEquals(0.0f, lid.getPivotX(), EPSILON);
        assertEquals(9.0f, lid.getPivotY(), EPSILON);
        assertEquals(1.0f, lid.getPivotZ(), EPSILON);
    }

    @Test
    void chestGeometryKeepsVanillaBlockBounds() {
        float[] bounds = bounds(ChaosEntityModelGeometry.bake(chest(), U0, V0, U1, V1), false);

        assertEquals(1.0f / 16.0f, bounds[0], EPSILON);
        assertEquals(0.0f, bounds[1], EPSILON);
        assertEquals(1.0f / 16.0f, bounds[2], EPSILON);
        assertEquals(15.0f / 16.0f, bounds[3], EPSILON);
        assertEquals(14.0f / 16.0f, bounds[4], EPSILON);
        assertEquals(1.0f, bounds[5], EPSILON);
    }

    @Test
    void chestUvsLandInsideTheSprite() {
        float[] bounds = bounds(ChaosEntityModelGeometry.bake(chest(), U0, V0, U1, V1), true);

        // The 64x64 chest texture uses u 0..56 and v 0..43.
        assertEquals(U0, bounds[0], EPSILON);
        assertEquals(V0, bounds[1], EPSILON);
        assertEquals(U0 + (U1 - U0) * 56.0f / 64.0f, bounds[3], EPSILON);
        assertEquals(V0 + (V1 - V0) * 43.0f / 64.0f, bounds[4], EPSILON);
    }

    /** Minimum then maximum of the positions (x, y, z) or of the UVs (u, v, unused). */
    private static float[] bounds(BakedGeoModel model, boolean uv) {
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (GeoBone bone : model.topLevelBones()) {
            for (GeoCube cube : bone.getCubes()) {
                for (GeoQuad quad : cube.quads()) {
                    for (GeoVertex vertex : quad.vertices()) {
                        float[] point = uv ? new float[]{vertex.texU(), vertex.texV(), 0.0f} : new float[]{vertex.x(), vertex.y(), vertex.z()};
                        for (int i = 0; i < 3; i++) {
                            bounds[i] = Math.min(bounds[i], point[i]);
                            bounds[i + 3] = Math.max(bounds[i + 3], point[i]);
                        }
                    }
                }
            }
        }
        return bounds;
    }

    private static ModelPart chest() {
        //#if MC >= 26.3
        //$$ return ChestModel.createSingleBodyLayer().bakeRoot();
        //#else
        return ChestRenderer.createSingleBodyLayer().bakeRoot();
        //#endif
    }
}
