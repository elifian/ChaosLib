package dev.elifian.chaoslib.common.api.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.cache.object.GeoCube;
import dev.elifian.chaoslib.common.cache.object.GeoQuad;
import dev.elifian.chaoslib.common.cache.object.GeoVertex;
import dev.elifian.chaoslib.common.loading.json.raw.ModelProperties;
import dev.elifian.chaoslib.common.mixin.render.block.ModelPartAccessor;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartNames;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;
import org.joml.Vector3d;
import org.joml.Vector3f;
//#if MC >= 26.3
//$$ import net.minecraft.client.Minecraft;
//#endif

/**
 * Turns a baked vanilla entity model ({@link ModelPart} tree, as block entity renderers bake from their layer) into
 * one {@link BakedGeoModel} for {@link ChaosBlockEntityVisual}. Every part with cubes becomes a top-level bone named
 * after the part, so effects find the lid of a chest as bone "lid"; bone order follows {@link ModelPart#visit} and is
 * not part of the contract. Geometry is the part tree at its current pose, in blocks in the root part's space, with
 * the bone pivot at the part's origin in pixels. UVs are mapped into the material's atlas sprite.
 */
@ChaosApi.Since("3.1.0")
@ChaosApi.Experimental
public final class ChaosEntityModelGeometry {

    private ChaosEntityModelGeometry() {
    }

    /** Render thread only: the sprite comes from the loaded atlas. */
    public static BakedGeoModel bake(ModelPart root, Material material) {
        return bake(root, material, new PoseStack());
    }

    /**
     * Bakes the tree as a renderer draws it under {@code modelToDraw}, the transform from the root part's space into the
     * space the geometry should have, such as the renderer's own flips and turns. Positions, normals and bone pivots
     * come out in that space. The stack is left as it was. Render thread only.
     */
    public static BakedGeoModel bake(ModelPart root, Material material, PoseStack modelToDraw) {
        return bake(root, modelToDraw, sprite(material), false);
    }

    /**
     * {@link #bake(ModelPart, Material, PoseStack)} for a model its renderer draws without back-face culling, such as
     * the open shell of a shulker box, whose faces show from inside too.
     */
    public static BakedGeoModel bakeDoubleSided(ModelPart root, Material material, PoseStack modelToDraw) {
        return bake(root, modelToDraw, sprite(material), true);
    }

    private static TextureAtlasSprite sprite(Material material) {
        //#if MC >= 26.3
        //$$ return Minecraft.getInstance().getAtlasManager().get(material);
        //#else
        return material.sprite();
        //#endif
    }

    private static BakedGeoModel bake(ModelPart root, PoseStack modelToDraw, TextureAtlasSprite sprite, boolean isDoubleSided) {
        return bake(root, modelToDraw, sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1(), isDoubleSided);
    }

    /** {@link #bake(ModelPart, Material, PoseStack)} for a model whose UVs span a texture of its own instead of a sprite. */
    public static BakedGeoModel bake(ModelPart root, PoseStack modelToDraw) {
        return bake(root, modelToDraw, 0.0f, 0.0f, 1.0f, 1.0f, false);
    }

    /** {@link #bakeDoubleSided(ModelPart, Material, PoseStack)} for a model whose UVs span a texture of its own instead of a sprite. */
    public static BakedGeoModel bakeDoubleSided(ModelPart root, PoseStack modelToDraw) {
        return bake(root, modelToDraw, 0.0f, 0.0f, 1.0f, 1.0f, true);
    }

    /**
     * Bakes parts for a renderer that poses them per instance: bone i holds the own cubes of {@code parts.get(i)} in the
     * part's space, before its offset and rotation, and no parent, so a pose per bone places each part wherever its
     * renderer would. Parts outside {@code drawn} keep an empty bone, so models that split one part list by texture share
     * bone indices. UVs span the material's atlas sprite. Render thread only.
     *
     * @param doubleSided whether the renderer draws the parts without culling, so their faces show from inside too
     */
    @ChaosApi.Since("3.1.0")
    public static BakedGeoModel bakeParts(List<ModelPart> parts, BitSet drawn, Material material, boolean doubleSided) {
        TextureAtlasSprite sprite = sprite(material);
        return bakeParts(parts, drawn, sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1(), doubleSided);
    }

    /** {@link #bakeParts(List, BitSet, Material, boolean)} for parts whose UVs span a texture of their own instead of a sprite. */
    @ChaosApi.Since("3.1.0")
    public static BakedGeoModel bakeParts(List<ModelPart> parts, BitSet drawn, boolean doubleSided) {
        return bakeParts(parts, drawn, 0.0f, 0.0f, 1.0f, 1.0f, doubleSided);
    }

    private static BakedGeoModel bakeParts(List<ModelPart> parts, BitSet drawn, float u0, float v0, float u1, float v1, boolean isDoubleSided) {
        Recorder recorder = new Recorder(u0, v0, u1 - u0, v1 - v0, isDoubleSided);
        PoseStack.Pose partSpace = new PoseStack().last();
        List<GeoBone> bones = new ArrayList<>(parts.size());
        for (int i = 0; i < parts.size(); i++) {
            GeoBone bone = new GeoBone(null, "part" + i, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
            if (drawn.get(i)) {
                for (ModelPart.Cube cube : ((ModelPartAccessor) (Object) parts.get(i)).chaoslib$cubes()) recorder.cube(partSpace, bone, cube);
            }
            bones.add(bone);
        }
        return new BakedGeoModel(List.copyOf(bones), new ModelProperties(1, 1, true));
    }

    static BakedGeoModel bake(ModelPart root, float u0, float v0, float u1, float v1) {
        return bake(root, new PoseStack(), u0, v0, u1, v1, false);
    }

    static BakedGeoModel bake(ModelPart root, PoseStack modelToDraw, float u0, float v0, float u1, float v1, boolean isDoubleSided) {
        Recorder recorder = new Recorder(u0, v0, u1 - u0, v1 - v0, isDoubleSided);
        root.visit(modelToDraw, recorder::cube);
        return new BakedGeoModel(List.copyOf(recorder.bones.values()), new ModelProperties(1, 1, true));
    }

    /**
     * Records what {@link ModelPart.Cube} emits: one bulk vertex call per vertex, four per polygon, positions and
     * normals already in root space.
     */
    private static final class Recorder implements VertexConsumer {
        private final float u0;
        private final float v0;
        private final float uScale;
        private final float vScale;
        private final boolean isDoubleSided;
        private final Map<String, GeoBone> bones = new LinkedHashMap<>();
        private final List<GeoQuad> quads = new ArrayList<>();
        private final GeoVertex[] vertices = new GeoVertex[4];
        private final Vector3f min = new Vector3f();
        private final Vector3f max = new Vector3f();
        private int vertex;

        private Recorder(float u0, float v0, float uScale, float vScale, boolean isDoubleSided) {
            this.u0 = u0;
            this.v0 = v0;
            this.uScale = uScale;
            this.vScale = vScale;
            this.isDoubleSided = isDoubleSided;
        }

        private void cube(PoseStack.Pose pose, String path, int index, ModelPart.Cube cube) {
            this.min.set(Float.POSITIVE_INFINITY);
            this.max.set(Float.NEGATIVE_INFINITY);
            //#if MC >= 1.21.1
            //$$ cube.compile(pose, this, 0, 0, -1);
            //#else
            cube.compile(pose, this, 0, 0, 1.0f, 1.0f, 1.0f, 1.0f);
            //#endif
            if (this.quads.isEmpty()) return;
            Vector3d size = new Vector3d(this.max.x - this.min.x, this.max.y - this.min.y, this.max.z - this.min.z).mul(16.0d);
            GeoBone bone = this.bones.computeIfAbsent(path, key -> bone(key, pose));
            bone.getCubes().add(new GeoCube(this.quads.toArray(GeoQuad[]::new), new Vector3d(), new Vector3d(), size, 0.0d, false, this.isDoubleSided));
            this.quads.clear();
        }

        private void cube(PoseStack.Pose pose, GeoBone bone, ModelPart.Cube cube) {
            this.min.set(Float.POSITIVE_INFINITY);
            this.max.set(Float.NEGATIVE_INFINITY);
            //#if MC >= 1.21.1
            //$$ cube.compile(pose, this, 0, 0, -1);
            //#else
            cube.compile(pose, this, 0, 0, 1.0f, 1.0f, 1.0f, 1.0f);
            //#endif
            if (this.quads.isEmpty()) return;
            Vector3d size = new Vector3d(this.max.x - this.min.x, this.max.y - this.min.y, this.max.z - this.min.z).mul(16.0d);
            bone.getCubes().add(new GeoCube(this.quads.toArray(GeoQuad[]::new), new Vector3d(), new Vector3d(), size, 0.0d, false, this.isDoubleSided));
            this.quads.clear();
        }

        private static GeoBone bone(String path, PoseStack.Pose pose) {
            String name = path.isEmpty() ? PartNames.ROOT : path.substring(path.lastIndexOf('/') + 1);
            Vector3f pivot = pose.pose().getTranslation(new Vector3f()).mul(16.0f);
            return new GeoBone(null, name, pivot.x, pivot.y, pivot.z, 0.0f, 0.0f, 0.0f);
        }

        private void vertex(float x, float y, float z, float u, float v, float normalX, float normalY, float normalZ) {
            this.min.set(Math.min(this.min.x, x), Math.min(this.min.y, y), Math.min(this.min.z, z));
            this.max.set(Math.max(this.max.x, x), Math.max(this.max.y, y), Math.max(this.max.z, z));
            this.vertices[this.vertex] = new GeoVertex(x, y, z, this.u0 + u * this.uScale, this.v0 + v * this.vScale);
            if (++this.vertex < 4) return;
            this.vertex = 0;
            this.quads.add(new GeoQuad(this.vertices.clone(), normalX, normalY, normalZ, nearest(normalX, normalY, normalZ)));
        }

        private static Direction nearest(float normalX, float normalY, float normalZ) {
            //#if MC >= 26.3
            //$$ return Direction.getApproximateNearest(normalX, normalY, normalZ);
            //#else
            return Direction.getNearest(normalX, normalY, normalZ);
            //#endif
        }

        // The cube only uses the bulk vertex call; the single-attribute calls are never reached.
        //#if MC >= 1.21.1
        //$$ @Override
        //$$ public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float normalX, float normalY, float normalZ) {
            //$$ this.vertex(x, y, z, u, v, normalX, normalY, normalZ);
        //$$ }
//$$
        //$$ @Override
        //$$ public VertexConsumer addVertex(float x, float y, float z) {
            //$$ return this;
        //$$ }
//$$
        //$$ @Override
        //$$ public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            //$$ return this;
        //$$ }
//$$
        //$$ @Override
        //$$ public VertexConsumer setUv(float u, float v) {
            //$$ return this;
        //$$ }
//$$
        //$$ @Override
        //$$ public VertexConsumer setUv1(int u, int v) {
            //$$ return this;
        //$$ }
//$$
        //$$ @Override
        //$$ public VertexConsumer setUv2(int u, int v) {
            //$$ return this;
        //$$ }
//$$
        //$$ @Override
        //$$ public VertexConsumer setNormal(float normalX, float normalY, float normalZ) {
            //$$ return this;
        //$$ }
        //#else
        @Override
        public void vertex(float x, float y, float z, float red, float green, float blue, float alpha, float u, float v, int overlay, int light, float normalX, float normalY, float normalZ) {
            this.vertex(x, y, z, u, v, normalX, normalY, normalZ);
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float normalX, float normalY, float normalZ) {
            return this;
        }

        @Override
        public void endVertex() {
        }

        @Override
        public void defaultColor(int red, int green, int blue, int alpha) {
        }

        @Override
        public void unsetDefaultColor() {
        }
        //#endif

        //#if MC >= 26.3
        //$$ @Override
        //$$ public VertexConsumer setColor(int color) {
            //$$ return this;
        //$$ }
//$$
        //$$ @Override
        //$$ public VertexConsumer setUv3(float u, float v) {
            //$$ return this;
        //$$ }
//$$
        //$$ @Override
        //$$ public VertexConsumer setLineWidth(float width) {
            //$$ return this;
        //$$ }
        //#endif
    }
}
