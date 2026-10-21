package dev.elifian.chaoslib.common.util;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.cache.object.GeoCube;
import net.minecraft.client.Minecraft;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.joml.Matrix4f;

@ClientOnly
public final class RenderUtils {
    private RenderUtils() {
    }

    public static void translateMatrixToBone(PoseStack poseStack, GeoBone bone) {
        poseStack.translate(-bone.getPosX() / 16.0f, bone.getPosY() / 16.0f, bone.getPosZ() / 16.0f);
    }

    public static void rotateMatrixAroundBone(PoseStack poseStack, GeoBone bone) {
        if (bone.getRotZ() != 0.0f) rotate(poseStack, Axis.ZP, bone.getRotZ());
        if (bone.getRotY() != 0.0f) rotate(poseStack, Axis.YP, bone.getRotY());
        if (bone.getRotX() != 0.0f) rotate(poseStack, Axis.XP, bone.getRotX());
    }

    public static void rotateMatrixAroundCube(PoseStack poseStack, GeoCube cube) {
        float rotZ = (float) cube.rotation().z();
        float rotY = (float) cube.rotation().y();
        float rotX = (float) cube.rotation().x();

        if (rotZ != 0.0f) rotate(poseStack, Axis.ZP, rotZ);
        if (rotY != 0.0f) rotate(poseStack, Axis.YP, rotY);
        if (rotX != 0.0f) rotate(poseStack, Axis.XP, rotX);
    }

    private static void rotate(PoseStack poseStack, Axis axis, float angle) {
//#if MC >= 26.3
        //$$ poseStack.rotate(axis, angle);
//#else
        poseStack.mulPose(axis.rotation(angle));
//#endif
    }

    public static void scaleMatrixForBone(PoseStack poseStack, GeoBone bone) {
        poseStack.scale(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ());
    }

    public static void translateToPivotPoint(PoseStack poseStack, GeoBone bone) {
        poseStack.translate(bone.getPivotX() / 16.0f, bone.getPivotY() / 16.0f, bone.getPivotZ() / 16.0f);
    }

    public static void translateToPivotPoint(PoseStack poseStack, GeoCube cube) {
        poseStack.translate(cube.pivot().x() / 16.0f, cube.pivot().y() / 16.0f, cube.pivot().z() / 16.0f);
    }

    public static void translateAwayFromPivotPoint(PoseStack poseStack, GeoBone bone) {
        poseStack.translate(-bone.getPivotX() / 16.0f, -bone.getPivotY() / 16.0f, -bone.getPivotZ() / 16.0f);
    }

    public static void translateAwayFromPivotPoint(PoseStack poseStack, GeoCube cube) {
        poseStack.translate(-cube.pivot().x() / 16.0f, -cube.pivot().y() / 16.0f, -cube.pivot().z() / 16.0f);
    }

    public static void prepMatrixForBone(PoseStack poseStack, GeoBone bone) {
        translateMatrixToBone(poseStack, bone);
        translateToPivotPoint(poseStack, bone);
        rotateMatrixAroundBone(poseStack, bone);
        scaleMatrixForBone(poseStack, bone);
        translateAwayFromPivotPoint(poseStack, bone);
    }

    public static Matrix4f invertAndMultiplyMatrices(Matrix4f baseMatrix, Matrix4f inputMatrix) {
        Matrix4f matrix = new Matrix4f(inputMatrix);
        matrix.invert();
        matrix.mul(baseMatrix);
        return matrix;
    }

    public static float partialTick(Minecraft client) {
//#if MC >= 1.21.1
        //$$ return client.getTimer().getGameTimeDeltaPartialTick(false);
//#else
        return client.getFrameTime();
//#endif
    }
}
