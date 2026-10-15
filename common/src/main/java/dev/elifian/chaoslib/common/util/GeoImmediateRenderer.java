package dev.elifian.chaoslib.common.util;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.cache.object.GeoCube;
import dev.elifian.chaoslib.common.cache.object.GeoQuad;
import dev.elifian.chaoslib.common.cache.object.GeoVertex;
import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public final class GeoImmediateRenderer {
    private GeoImmediateRenderer() {
    }

    public static int renderModel(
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

        int vertices = 0;
        for (GeoBone bone : model.topLevelBones()) {
            vertices += renderBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        }
        return vertices;
    }

    @FunctionalInterface
    public interface BoneVisitor {
        void visit(int index, GeoBone bone, PoseStack poseStack);
    }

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

    public static int renderCubes(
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
        int vertices = 0;
        for (GeoCube cube : bone.getCubes()) {
            vertices += renderCube(poseStack, cube, buffer, packedLight, packedOverlay, red, green, blue, alpha);
        }
        return vertices;
    }

    private static int renderBone(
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
            return 0;
        }

        poseStack.pushPose();
        RenderUtils.prepMatrixForBone(poseStack, bone);

        int vertices = 0;
        if (!bone.isHidingChildren()) {
            for (GeoCube cube : bone.getCubes()) {
                vertices += renderCube(poseStack, cube, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            }

            for (GeoBone child : bone.getChildBones()) {
                vertices += renderBone(poseStack, child, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            }
        }

        poseStack.popPose();
        return vertices;
    }

    private static int renderCube(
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
        int vertices = 0;
        for (GeoQuad quad : cube.quads()) {
            if (quad == null) {
                continue;
            }
            vertices += quad.vertices().length;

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
        return vertices;
    }
}
