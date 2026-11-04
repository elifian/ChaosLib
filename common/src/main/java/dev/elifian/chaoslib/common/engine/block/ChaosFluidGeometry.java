//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityFluids;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.cache.object.GeoCube;
import dev.elifian.chaoslib.common.cache.object.GeoQuad;
import dev.elifian.chaoslib.common.cache.object.GeoVertex;
import dev.elifian.chaoslib.common.loading.json.raw.ModelProperties;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * Fluid box meshes at their full extent, tiled as Create's FluidRenderHelper.renderTiledFace tiles a box, so clamping
 * a vertex to smaller bounds and moving its UV along the face's gradient gives the quads Create emits for those bounds.
 * Render thread only.
 */
@ClientOnly
public final class ChaosFluidGeometry {
    private static final Map<Key, Mesh> MESHES = new HashMap<>();

    /**
     * @param model  one bone around the block centre, in blocks, the shape's offset applied
     * @param radius distance from the block centre that encloses every vertex
     */
    record Mesh(BakedGeoModel model, float radius) {
    }

    private record Key(TextureAtlasSprite sprite, float textureScale, int faces, AABB extent, Vec3 offset) {
    }

    private ChaosFluidGeometry() {
    }

    static Mesh mesh(ChaosBlockEntityFluids.Shape shape) {
        return MESHES.computeIfAbsent(new Key(shape.sprite(), shape.textureScale(), shape.faces(), shape.extent(), shape.offset()), ChaosFluidGeometry::bake);
    }

    /** U and V per block along a face, the shrink toward the sprite centre applied; the vertex hook moves clamped UVs by them. */
    static float uPerBlock(TextureAtlasSprite sprite, float textureScale) {
        return (1.0f - shrink(sprite, textureScale)) * (sprite.getU1() - sprite.getU0()) * textureScale;
    }

    static float vPerBlock(TextureAtlasSprite sprite, float textureScale) {
        return (1.0f - shrink(sprite, textureScale)) * (sprite.getV1() - sprite.getV0()) * textureScale;
    }

    public static void clear() {
        MESHES.clear();
    }

    private static float shrink(TextureAtlasSprite sprite, float textureScale) {
        return sprite.uvShrinkRatio() * 0.25f * textureScale;
    }

    private static Mesh bake(Key key) {
        AABB box = key.extent();
        float minX = (float) box.minX;
        float minY = (float) box.minY;
        float minZ = (float) box.minZ;
        float maxX = (float) box.maxX;
        float maxY = (float) box.maxY;
        float maxZ = (float) box.maxZ;
        Baker baker = new Baker(key);
        for (Direction side : Direction.values()) {
            if ((key.faces() & 1 << side.get3DDataValue()) == 0) continue;
            boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            switch (side.getAxis()) {
                case X -> baker.tile(side, minZ, minY, maxZ, maxY, positive ? maxX : minX);
                case Z -> baker.tile(side, minX, minY, maxX, maxY, positive ? maxZ : minZ);
                case Y -> baker.tile(side, minX, minZ, maxX, maxZ, positive ? maxY : minY);
            }
        }
        GeoBone bone = new GeoBone(null, "fluid", 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
        Vector3d size = new Vector3d(box.getXsize(), box.getYsize(), box.getZsize()).mul(16.0d);
        bone.getCubes().add(new GeoCube(baker.quads.toArray(GeoQuad[]::new), new Vector3d(), new Vector3d(), size, 0.0d, false));
        return new Mesh(new BakedGeoModel(List.of(bone), new ModelProperties(1, 1, true)), baker.radius);
    }

    private static final class Baker {
        private final List<GeoQuad> quads = new ArrayList<>();
        private final GeoVertex[] vertices = new GeoVertex[4];
        private final TextureAtlasSprite sprite;
        private final float textureScale;
        private final float offsetX;
        private final float offsetY;
        private final float offsetZ;
        private float radius;
        private int vertex;

        private Baker(Key key) {
            this.sprite = key.sprite();
            this.textureScale = key.textureScale();
            this.offsetX = (float) key.offset().x - 0.5f;
            this.offsetY = (float) key.offset().y - 0.5f;
            this.offsetZ = (float) key.offset().z - 0.5f;
        }

        // FluidRenderHelper.renderTiledFace with the same cells, UVs and vertex order.
        private void tile(Direction side, float left, float down, float right, float up, float depth) {
            boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            float shrink = shrink(this.sprite, this.textureScale);
            float centerU = this.sprite.getU0() + (this.sprite.getU1() - this.sprite.getU0()) * 0.5f * this.textureScale;
            float centerV = this.sprite.getV0() + (this.sprite.getV1() - this.sprite.getV0()) * 0.5f * this.textureScale;
            for (float x1 = left; x1 < right; ) {
                float f = Mth.floor(x1);
                float x2 = Math.min(f + 1.0f, right);
                float u1;
                float u2;
                if (side == Direction.NORTH || side == Direction.EAST) {
                    f = Mth.ceil(x2);
                    u1 = this.sprite.getU((f - x2) * this.textureScale);
                    u2 = this.sprite.getU((f - x1) * this.textureScale);
                } else {
                    u1 = this.sprite.getU((x1 - f) * this.textureScale);
                    u2 = this.sprite.getU((x2 - f) * this.textureScale);
                }
                u1 = Mth.lerp(shrink, u1, centerU);
                u2 = Mth.lerp(shrink, u2, centerU);
                for (float y1 = down; y1 < up; ) {
                    f = Mth.floor(y1);
                    float y2 = Math.min(f + 1.0f, up);
                    float v1;
                    float v2;
                    if (side == Direction.UP) {
                        v1 = this.sprite.getV((y1 - f) * this.textureScale);
                        v2 = this.sprite.getV((y2 - f) * this.textureScale);
                    } else {
                        f = Mth.ceil(y2);
                        v1 = this.sprite.getV((f - y2) * this.textureScale);
                        v2 = this.sprite.getV((f - y1) * this.textureScale);
                    }
                    v1 = Mth.lerp(shrink, v1, centerV);
                    v2 = Mth.lerp(shrink, v2, centerV);
                    switch (side.getAxis()) {
                        case X -> {
                            put(depth, y2, positive ? x2 : x1, u1, v1);
                            put(depth, y1, positive ? x2 : x1, u1, v2);
                            put(depth, y1, positive ? x1 : x2, u2, v2);
                            put(depth, y2, positive ? x1 : x2, u2, v1);
                        }
                        case Z -> {
                            put(positive ? x1 : x2, y2, depth, u1, v1);
                            put(positive ? x1 : x2, y1, depth, u1, v2);
                            put(positive ? x2 : x1, y1, depth, u2, v2);
                            put(positive ? x2 : x1, y2, depth, u2, v1);
                        }
                        case Y -> {
                            put(x1, depth, positive ? y1 : y2, u1, v1);
                            put(x1, depth, positive ? y2 : y1, u1, v2);
                            put(x2, depth, positive ? y2 : y1, u2, v2);
                            put(x2, depth, positive ? y1 : y2, u2, v1);
                        }
                    }
                    this.quads.add(new GeoQuad(this.vertices.clone(), side.getStepX(), side.getStepY(), side.getStepZ(), side));
                    y1 = y2;
                }
                x1 = x2;
            }
        }

        private void put(float x, float y, float z, float u, float v) {
            float centredX = x + this.offsetX;
            float centredY = y + this.offsetY;
            float centredZ = z + this.offsetZ;
            this.vertices[this.vertex++ & 3] = new GeoVertex(centredX, centredY, centredZ, u, v);
            this.radius = Math.max(this.radius, (float) Math.sqrt(centredX * centredX + centredY * centredY + centredZ * centredZ));
        }
    }
}
