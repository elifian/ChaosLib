package dev.elifian.chaoslib.common.engine.block.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.compat.emf.EmfCompat;
import dev.elifian.chaoslib.common.engine.block.ChaosPosedDraw;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures.Look;
import dev.elifian.chaoslib.common.mixin.render.block.ModelPartAccessor;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Poses the parts of one Entity Model Features model variant for every block entity drawn with it: the vanilla inputs,
 * then EMF's animation, then each part's transform as its render call applies it. Bone i is part i in depth-first order
 * from the renderer's parts; a part draws under the same rule as EMF's renderLikeVanilla: a hidden part hides its
 * children, a part that skips drawing hides only its own cubes. Render thread only.
 */
@ClientOnly
final class ChaosVanillaRig<B extends BlockEntity, K> implements ChaosPosedDraw.Rig<B> {
    private static final Matrix4f HIDDEN = new Matrix4f().zero();

    private final ChaosVanillaVisual<B, K> visual;
    private final ChaosVanillaVisual.Rendered rendered;
    private final int variant;
    private final boolean animated;
    private final boolean varies;
    private final ModelPart[] parts;
    private final int[] parents;
    // Parts' transforms of the last pose, which their children build on.
    private final Matrix4f[] partToDraw;
    private final boolean[] shown;
    private final PoseStack stack = new PoseStack();
    // The block entity and partial tick of the pose running, read by inputs, which EMF runs inside the render state.
    private @Nullable B posing;
    private float partialTick;
    private final Runnable inputs = this::setInputs;
    final List<ChaosPosedDraw.Layer> layers;
    final float boundingRadius;

    /**
     * Bakes the variant the parts of rendered show now, one layer per texture, under the visual's surface for the look.
     * An animation that reads only the vanilla inputs leaves the rig still, posed again only while the inputs move.
     */
    ChaosVanillaRig(ChaosVanillaVisual<B, K> visual, ChaosVanillaVisual.Rendered rendered, int variant, float boundingRadius, B blockEntity, Map<ResourceLocation, @Nullable Look> ownLooks) {
        this.visual = visual;
        this.rendered = rendered;
        this.variant = variant;
        ModelPart first = rendered.parts().get(0);
        this.animated = EmfCompat.animated(first) && !EmfCompat.inputsOnly(blockEntity, first, () -> visual.setInputs(blockEntity, rendered.parts(), 1.0f));
        this.varies = EmfCompat.varies(first);
        List<ModelPart> flat = new ArrayList<>();
        IntArrayList parents = new IntArrayList();
        List<@Nullable ResourceLocation> textures = new ArrayList<>();
        for (ModelPart part : rendered.parts()) flatten(part, -1, null, flat, parents, textures);
        this.parts = flat.toArray(ModelPart[]::new);
        this.parents = parents.toIntArray();
        this.partToDraw = new Matrix4f[this.parts.length];
        for (int i = 0; i < this.parts.length; i++) this.partToDraw[i] = new Matrix4f();
        this.shown = new boolean[this.parts.length];
        this.layers = visual.posedLayers(flat, textures, rendered, ownLooks);
        this.walk();
        this.boundingRadius = Math.max(boundingRadius, this.restExtent());
    }

    private static void flatten(ModelPart part, int parent, @Nullable ResourceLocation inherited, List<ModelPart> parts, IntArrayList parents, List<@Nullable ResourceLocation> textures) {
        int index = parts.size();
        ResourceLocation override = EmfCompat.texture(part);
        ResourceLocation texture = override != null ? override : inherited;
        parts.add(part);
        parents.add(parent);
        textures.add(texture);
        for (ModelPart child : ((ModelPartAccessor) (Object) part).chaoslib$children().values()) flatten(child, index, texture, parts, parents, textures);
    }

    @Override
    public int boneCount() {
        return this.parts.length;
    }

    @Override
    public boolean animated() {
        return this.animated;
    }

    @Override
    public boolean varies() {
        return this.varies;
    }

    @Override
    public boolean variantChanged(B blockEntity) {
        return EmfCompat.variantDue(blockEntity) && EmfCompat.variant(blockEntity, this.rendered.parts().get(0)) != this.variant;
    }

    @Override
    public boolean pose(B blockEntity, float partialTick, Matrix4f[] bones) {
        this.posing = blockEntity;
        this.partialTick = partialTick;
        int posed = EmfCompat.animate(blockEntity, this.rendered.parts().get(0), this.inputs);
        this.posing = null;
        if (posed != this.variant) return false;
        this.walk();
        for (int i = 0; i < this.parts.length; i++) bones[i].set(this.shown[i] && !this.parts[i].skipDraw ? this.partToDraw[i] : HIDDEN);
        return true;
    }

    private void setInputs() {
        this.visual.setInputs(this.posing, this.rendered.parts(), this.partialTick);
    }

    private void walk() {
        Matrix4f pose = this.stack.last().pose();
        for (int i = 0; i < this.parts.length; i++) {
            int parent = this.parents[i];
            ModelPart part = this.parts[i];
            this.shown[i] = (parent < 0 || this.shown[parent]) && part.visible;
            pose.set(parent < 0 ? this.rendered.modelToDraw() : this.partToDraw[parent]);
            part.translateAndRotate(this.stack);
            this.partToDraw[i].set(pose);
        }
    }

    // Farthest cube corner from the block centre in the pose the parts hold at the bake.
    private float restExtent() {
        Vector3f corner = new Vector3f();
        float extent = 0.0f;
        for (int i = 0; i < this.parts.length; i++) {
            for (ModelPart.Cube cube : ((ModelPartAccessor) (Object) this.parts[i]).chaoslib$cubes()) {
                for (int c = 0; c < 8; c++) {
                    corner.set((c & 1) == 0 ? cube.minX : cube.maxX, (c & 2) == 0 ? cube.minY : cube.maxY, (c & 4) == 0 ? cube.minZ : cube.maxZ).div(16.0f);
                    extent = Math.max(extent, this.partToDraw[i].transformPosition(corner).length());
                }
            }
        }
        return extent;
    }
}
