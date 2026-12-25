//#file-if MC < 26.3
package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.cache.object.GeoCube;
import dev.elifian.chaoslib.common.cache.object.GeoQuad;
import dev.elifian.chaoslib.common.cache.object.GeoVertex;
import dev.elifian.chaoslib.common.loading.json.raw.ModelProperties;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * Turns baked block models into one {@link BakedGeoModel} for {@link ChaosBlockEntityVisual}: each part becomes a
 * top-level bone, so the effect sees the parts as bones 0, 1, 2... in the order they were added. UVs stay in the
 * block atlas.
 */
@ChaosApi.Since("3.0.0")
@ChaosApi.Experimental
public final class ChaosBlockModelGeometry {
    private static final Direction[] QUAD_SIDES = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null};

    private final List<GeoBone> bones = new ArrayList<>();
    private final RandomSource random = RandomSource.create();

    /**
     * Adds every quad of the model as one bone.
     *
     * @param transform maps model coordinates (0..1 across the block) to the visual's model space
     */
    public ChaosBlockModelGeometry part(String name, BakedModel model, @Nullable BlockState state, Matrix4fc transform) {
        GeoBone bone = new GeoBone(null, name, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
        List<GeoQuad> quads = new ArrayList<>();
        Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
        for (Direction side : QUAD_SIDES) {
            this.random.setSeed(42L);
            for (BakedQuad quad : model.getQuads(state, side, this.random)) quads.add(quad(quad, transform, min, max));
        }
        if (!quads.isEmpty()) {
            Vector3d size = new Vector3d(max.x - min.x, max.y - min.y, max.z - min.z).mul(16.0d);
            bone.getCubes().add(new GeoCube(quads.toArray(GeoQuad[]::new), new Vector3d(), new Vector3d(), size, 0.0d, false));
        }
        this.bones.add(bone);
        return this;
    }

    public BakedGeoModel build() {
        return new BakedGeoModel(List.copyOf(this.bones), new ModelProperties(1, 1, true));
    }

    private static GeoQuad quad(BakedQuad quad, Matrix4fc transform, Vector3f min, Vector3f max) {
        int[] data = quad.getVertices();
        int stride = data.length / 4;
        GeoVertex[] vertices = new GeoVertex[4];
        Vector3f position = new Vector3f();
        for (int i = 0; i < 4; i++) {
            int offset = i * stride;
            transform.transformPosition(Float.intBitsToFloat(data[offset]), Float.intBitsToFloat(data[offset + 1]), Float.intBitsToFloat(data[offset + 2]), position);
            min.min(position);
            max.max(position);
            vertices[i] = new GeoVertex(position.x, position.y, position.z, Float.intBitsToFloat(data[offset + 4]), Float.intBitsToFloat(data[offset + 5]));
        }
        Vector3f normal = bakedNormal(data[7], quad.getDirection());
        transform.transformDirection(normal).normalize();
        return new GeoQuad(vertices, normal.x, normal.y, normal.z, Direction.getNearest(normal.x, normal.y, normal.z));
    }

    /**
     * Forge and NeoForge bake the geometric normal into each vertex and putBulkData (so Flywheel models too) prefers it
     * to the face direction, which differs on rotated elements; vanilla leaves it zero.
     */
    private static Vector3f bakedNormal(int packed, Direction face) {
        if ((packed & 0xFFFFFF) == 0) return new Vector3f(face.getStepX(), face.getStepY(), face.getStepZ());
        return new Vector3f((byte) packed / 127.0f, (byte) (packed >> 8) / 127.0f, (byte) (packed >> 16) / 127.0f);
    }
}
