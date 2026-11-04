//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.engine.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * Item geometry for retained block entity items, recorded from what ItemRenderer emits for the stack, so display
 * transforms, loader render passes and special models come out as on the CPU path. Render thread only.
 */
@ClientOnly
public final class ChaosItemGeometry {
    private static final Mesh REJECTED = new Mesh(new BakedGeoModel(List.of(), new ModelProperties(1, 1, true)), 0.0f);
    private static final Map<Key, Mesh> MESHES = new HashMap<>();

    /**
     * @param model  one bone in item model space after the display transform, in blocks
     * @param radius distance from the model origin that encloses every vertex
     */
    record Mesh(BakedGeoModel model, float radius) {
    }

    private record Key(Item item, DataComponentPatch components, ItemDisplayContext context, BakedModel model) {
    }

    private ChaosItemGeometry() {
    }

    /** Geometry of the stack in this context, or null when the engine cannot draw it. */
    static @Nullable Mesh mesh(ItemStack stack, ItemDisplayContext context) {
        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
        if (stack.isEmpty() || stack.hasFoil() || itemRenderer.getItemModelShaper().getItemModel(stack).getOverrides() != ItemOverrides.EMPTY) return null;
        BakedModel model = itemRenderer.getModel(stack, null, null, 0);
        Mesh mesh = MESHES.computeIfAbsent(new Key(stack.getItem(), stack.getComponentsPatch(), context, model), key -> record(itemRenderer, stack, context, model));
        return mesh == REJECTED ? null : mesh;
    }

    public static void clear() {
        MESHES.clear();
    }

    private static Mesh record(ItemRenderer itemRenderer, ItemStack stack, ItemDisplayContext context, BakedModel model) {
        if (model.isCustomRenderer()) return REJECTED;
        Recorder recorder = new Recorder(!(stack.getItem() instanceof BlockItem));
        itemRenderer.render(stack, context, false, new PoseStack(), recorder, 0, OverlayTexture.NO_OVERLAY, model);
        return recorder.mesh();
    }

    /**
     * Collects the quads of the render types the engine draws as cutout and fails on anything else: other render
     * types (glint, entity sheets of custom renderers, translucent block items), tint colours or baked light.
     */
    private static final class Recorder implements MultiBufferSource, VertexConsumer {
        private final boolean translucentAccepted;
        private final List<GeoQuad> quads = new ArrayList<>();
        private final GeoVertex[] vertices = new GeoVertex[4];
        private final Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
        private final Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
        private float radius;
        private boolean rejected;
        private int vertex;
        private float x;
        private float y;
        private float z;
        private float u;
        private float v;

        private Recorder(boolean translucentAccepted) {
            this.translucentAccepted = translucentAccepted;
        }

        @Override
        public VertexConsumer getBuffer(RenderType renderType) {
            boolean cutout = renderType == Sheets.cutoutBlockSheet() || renderType == Sheets.solidBlockSheet();
            boolean translucent = renderType == Sheets.translucentCullBlockSheet() || renderType == Sheets.translucentItemSheet();
            if (!cutout && !(translucent && this.translucentAccepted)) this.rejected = true;
            return this;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.x = x;
            this.y = y;
            this.z = z;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            if ((red & green & blue & alpha) != 255) this.rejected = true;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.u = u;
            this.v = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            if (u != 0 || v != 0) this.rejected = true;
            return this;
        }

        // VertexConsumer.addVertex sets the normal last and quads arrive as four vertices, so the normal ends a vertex
        // and every fourth one ends a quad.
        @Override
        public VertexConsumer setNormal(float normalX, float normalY, float normalZ) {
            this.vertices[this.vertex] = new GeoVertex(this.x, this.y, this.z, this.u, this.v);
            this.min.set(Math.min(this.min.x, this.x), Math.min(this.min.y, this.y), Math.min(this.min.z, this.z));
            this.max.set(Math.max(this.max.x, this.x), Math.max(this.max.y, this.y), Math.max(this.max.z, this.z));
            this.radius = Math.max(this.radius, (float) Math.sqrt(this.x * this.x + this.y * this.y + this.z * this.z));
            if (++this.vertex == 4) {
                this.quads.add(new GeoQuad(this.vertices.clone(), normalX, normalY, normalZ, Direction.getNearest(normalX, normalY, normalZ)));
                this.vertex = 0;
            }
            return this;
        }

        private Mesh mesh() {
            if (this.rejected || this.quads.isEmpty()) return REJECTED;
            GeoBone bone = new GeoBone(null, "item", 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
            Vector3d size = new Vector3d(this.max.x - this.min.x, this.max.y - this.min.y, this.max.z - this.min.z).mul(16.0d);
            bone.getCubes().add(new GeoCube(this.quads.toArray(GeoQuad[]::new), new Vector3d(), new Vector3d(), size, 0.0d, false));
            return new Mesh(new BakedGeoModel(List.of(bone), new ModelProperties(1, 1, true)), this.radius);
        }
    }
}
