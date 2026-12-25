//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.util;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh.UvRegion;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

@ClientOnly
public final class GeoSubmitRenderer {
    private static final int TRANSFORM_STRIDE = 12;
    private static final int FLAG_STRIDE = 2;

    private GeoSubmitRenderer() {
    }

    public static void submitModel(SubmitNodeCollector collector, PoseStack poseStack, RenderType renderType, BakedGeoModel model, int packedLight, int packedOverlay, int tint) {
        submitModel(collector, poseStack, renderType, model, null, null, packedLight, null, packedOverlay, tint);
    }

    /**
     * Captures the posed bones now and draws them when the collector runs. Bone lights are indexed in depth-first bone
     * order, as {@link GeoImmediateRenderer#forEachBone} counts; null lights every bone with packedLight.
     */
    public static void submitModel(SubmitNodeCollector collector, PoseStack poseStack, RenderType renderType, BakedGeoModel model, @Nullable Set<String> includedBones, @Nullable UvRegion uvRegion, int packedLight, @Nullable int[] boneLights, int packedOverlay, int tint) {
        List<GeoBone> bones = model.orderedBones();
        float[] transforms = new float[bones.size() * TRANSFORM_STRIDE];
        boolean[] flags = new boolean[bones.size() * FLAG_STRIDE];
        for (int i = 0; i < bones.size(); i++) {
            capture(bones.get(i), transforms, i * TRANSFORM_STRIDE, flags, i * FLAG_STRIDE);
        }

        collector.submitCustomGeometry(poseStack, renderType, (pose, buffer) -> {
            for (int i = 0; i < bones.size(); i++) {
                restore(bones.get(i), transforms, i * TRANSFORM_STRIDE, flags, i * FLAG_STRIDE);
            }
            PoseStack modelPose = new PoseStack();
            modelPose.last().set(pose);
            if (includedBones == null && uvRegion == null && boneLights == null) {
                GeoImmediateRenderer.renderModel(model, modelPose, buffer, packedLight, packedOverlay, tint);
                return;
            }
            GeoImmediateRenderer.forEachBone(model, modelPose, (index, bone, bonePose) -> {
                if (includedBones == null || includedBones.contains(bone.getName())) {
                    GeoImmediateRenderer.renderCubes(bonePose, bone, buffer, uvRegion, boneLights == null ? packedLight : boneLights[index], packedOverlay, tint);
                }
            });
        });
    }

    private static void capture(GeoBone bone, float[] transforms, int transformOffset, boolean[] flags, int flagOffset) {
        transforms[transformOffset] = bone.getPosX();
        transforms[transformOffset + 1] = bone.getPosY();
        transforms[transformOffset + 2] = bone.getPosZ();
        transforms[transformOffset + 3] = bone.getPivotX();
        transforms[transformOffset + 4] = bone.getPivotY();
        transforms[transformOffset + 5] = bone.getPivotZ();
        transforms[transformOffset + 6] = bone.getRotX();
        transforms[transformOffset + 7] = bone.getRotY();
        transforms[transformOffset + 8] = bone.getRotZ();
        transforms[transformOffset + 9] = bone.getScaleX();
        transforms[transformOffset + 10] = bone.getScaleY();
        transforms[transformOffset + 11] = bone.getScaleZ();
        flags[flagOffset] = bone.isHidden();
        flags[flagOffset + 1] = bone.isHidingChildren();
    }

    private static void restore(GeoBone bone, float[] transforms, int transformOffset, boolean[] flags, int flagOffset) {
        bone.setPosX(transforms[transformOffset]);
        bone.setPosY(transforms[transformOffset + 1]);
        bone.setPosZ(transforms[transformOffset + 2]);
        bone.setPivotX(transforms[transformOffset + 3]);
        bone.setPivotY(transforms[transformOffset + 4]);
        bone.setPivotZ(transforms[transformOffset + 5]);
        bone.setRotX(transforms[transformOffset + 6]);
        bone.setRotY(transforms[transformOffset + 7]);
        bone.setRotZ(transforms[transformOffset + 8]);
        bone.setScaleX(transforms[transformOffset + 9]);
        bone.setScaleY(transforms[transformOffset + 10]);
        bone.setScaleZ(transforms[transformOffset + 11]);
        bone.setHidden(flags[flagOffset]);
        bone.setChildrenHidden(flags[flagOffset + 1]);
    }
}
