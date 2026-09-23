package dev.elifian.chaoslib.util;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.cache.object.GeoBone;
import dev.elifian.chaoslib.cache.object.GeoCube;
import dev.elifian.chaoslib.cache.object.GeoQuad;
import dev.elifian.chaoslib.cache.object.GeoVertex;
import dev.elifian.chaoslib.platform.ClientOnly;

/**
 * Plain CPU immediate-mode bone/cube walk for a posed {@link BakedGeoModel}, shared by every context the
 * retained GPU population engine cannot reach: item held in hand, on the ground, in an item frame, in a GUI
 * slot, or a not-yet-admitted retained entity. Those contexts draw one model at a time through an ordinary
 * {@link PoseStack}, so there is no population cost to avoid - re-walking the bone tree on the CPU here is
 * the same amount of work any vanilla block/item/entity model already does.
 *
 * <p>Callers are responsible for posing the model (resetting/applying an animation clip) before calling
 * this; it only draws the bones as they currently stand.
 */
@ClientOnly
public final class GeoImmediateRenderer {
    private GeoImmediateRenderer() {
    }

    /** Draws every top-level bone of {@code model} with a flat RGBA8 tint. */
    public static void renderModel(
            BakedGeoModel model,
            PoseStack poseStack,
            VertexConsumer buffer,
            int packedLight,
            int packedOverlay,
            int tint
    ) {
        float red = ((tint >>> 24) & 0xFF) / 255.0f;
        float green = ((tint >>> 16) & 0xFF) / 255.0f;
        float blue = ((tint >>> 8) & 0xFF) / 255.0f;
        float alpha = (tint & 0xFF) / 255.0f;

        for (GeoBone bone : model.topLevelBones()) {
            renderBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        }
    }

    /** Receives each visible bone of a {@link #forEachBone} walk, with the pose stack placed at that bone. */
    @FunctionalInterface
    public interface BoneVisitor {
        /** @param index the bone's position in the model's pre-order bone walk, hidden bones included */
        void visit(int index, GeoBone bone, PoseStack poseStack);
    }

    /**
     * Walks the visible bones of {@code model} parent-first, placing {@code poseStack} at each, so callers
     * that need per-bone draws (e.g. a per-bone uniform) can emit one bone's cubes at a time through
     * {@link #renderCubes}.
     */
    public static void forEachBone(BakedGeoModel model, PoseStack poseStack, BoneVisitor visitor) {
        int[] counter = {0};
        for (GeoBone bone : model.topLevelBones()) {
            visitBone(poseStack, bone, visitor, counter);
        }
    }

    private static void visitBone(PoseStack poseStack, GeoBone bone, BoneVisitor visitor, int[] counter) {
        int index = counter[0]++;
        if (bone.isHidden()) {
            skipIndices(bone, counter);
            return;
        }

        poseStack.pushPose();
        RenderUtils.prepMatrixForBone(poseStack, bone);
        if (bone.isHidingChildren()) {
            skipIndices(bone, counter);
        } else {
            visitor.visit(index, bone, poseStack);
            for (GeoBone child : bone.getChildBones()) {
                visitBone(poseStack, child, visitor, counter);
            }
        }
        poseStack.popPose();
    }

    private static void skipIndices(GeoBone bone, int[] counter) {
        for (GeoBone child : bone.getChildBones()) {
            counter[0]++;
            skipIndices(child, counter);
        }
    }

    /** Draws only {@code bone}'s own cubes (not its children) at the current pose with a flat RGBA8 tint. */
    public static void renderCubes(
            PoseStack poseStack,
            GeoBone bone,
            VertexConsumer buffer,
            int packedLight,
            int packedOverlay,
            int tint
    ) {
        float red = ((tint >>> 24) & 0xFF) / 255.0f;
        float green = ((tint >>> 16) & 0xFF) / 255.0f;
        float blue = ((tint >>> 8) & 0xFF) / 255.0f;
        float alpha = (tint & 0xFF) / 255.0f;
        for (GeoCube cube : bone.getCubes()) {
            renderCube(poseStack, cube, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        }
    }

    private static void renderBone(
            PoseStack poseStack,
            GeoBone bone,
            VertexConsumer buffer,
            int packedLight,
            int packedOverlay,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        if (bone.isHidden()) {
            return;
        }

        poseStack.pushPose();
        RenderUtils.prepMatrixForBone(poseStack, bone);

        if (!bone.isHidingChildren()) {
            for (GeoCube cube : bone.getCubes()) {
                renderCube(poseStack, cube, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            }

            for (GeoBone child : bone.getChildBones()) {
                renderBone(poseStack, child, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            }
        }

        poseStack.popPose();
    }

    private static void renderCube(
            PoseStack poseStack,
            GeoCube cube,
            VertexConsumer buffer,
            int packedLight,
            int packedOverlay,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        poseStack.pushPose();
        RenderUtils.translateToPivotPoint(poseStack, cube);
        RenderUtils.rotateMatrixAroundCube(poseStack, cube);
        RenderUtils.translateAwayFromPivotPoint(poseStack, cube);

        PoseStack.Pose pose = poseStack.last();
        for (GeoQuad quad : cube.quads()) {
            if (quad == null) {
                continue;
            }

            for (GeoVertex vertex : quad.vertices()) {
//#if MC >= 1.21.1
                buffer.addVertex(pose, vertex.x(), vertex.y(), vertex.z())
                        .setColor(red, green, blue, alpha)
                        .setUv(vertex.texU(), vertex.texV())
                        .setOverlay(packedOverlay)
                        .setLight(packedLight)
                        .setNormal(pose, quad.normalX(), quad.normalY(), quad.normalZ());
//#else
                //$$ buffer.vertex(pose.pose(), vertex.x(), vertex.y(), vertex.z())
                        //$$ .color(red, green, blue, alpha)
                        //$$ .uv(vertex.texU(), vertex.texV())
                        //$$ .overlayCoords(packedOverlay)
                        //$$ .uv2(packedLight)
                        //$$ .normal(pose.normal(), quad.normalX(), quad.normalY(), quad.normalZ())
                        //$$ .endVertex();
//#endif
            }
        }

        poseStack.popPose();
    }
}
