package dev.elifian.chaoslib.util;

import dev.elifian.chaoslib.cache.object.GeoBone;
import dev.elifian.chaoslib.cache.object.GeoCube;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public final class RenderUtils {
    private RenderUtils() {
    }

    public static void translateMatrixToBone(MatrixStack poseStack, GeoBone bone) {
        poseStack.translate(-bone.getPosX() / 16.0f, bone.getPosY() / 16.0f, bone.getPosZ() / 16.0f);
    }

    public static void rotateMatrixAroundBone(MatrixStack poseStack, GeoBone bone) {
        if (bone.getRotZ() != 0.0f) {
            poseStack.multiply(RotationAxis.POSITIVE_Z.rotation(bone.getRotZ()));
        }
        if (bone.getRotY() != 0.0f) {
            poseStack.multiply(RotationAxis.POSITIVE_Y.rotation(bone.getRotY()));
        }
        if (bone.getRotX() != 0.0f) {
            poseStack.multiply(RotationAxis.POSITIVE_X.rotation(bone.getRotX()));
        }
    }

    public static void rotateMatrixAroundCube(MatrixStack poseStack, GeoCube cube) {
        float rotZ = (float) cube.rotation().z();
        float rotY = (float) cube.rotation().y();
        float rotX = (float) cube.rotation().x();

        if (rotZ != 0.0f) {
            poseStack.multiply(RotationAxis.POSITIVE_Z.rotation(rotZ));
        }
        if (rotY != 0.0f) {
            poseStack.multiply(RotationAxis.POSITIVE_Y.rotation(rotY));
        }
        if (rotX != 0.0f) {
            poseStack.multiply(RotationAxis.POSITIVE_X.rotation(rotX));
        }
    }

    public static void scaleMatrixForBone(MatrixStack poseStack, GeoBone bone) {
        poseStack.scale(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ());
    }

    public static void translateToPivotPoint(MatrixStack poseStack, GeoBone bone) {
        poseStack.translate(bone.getPivotX() / 16.0f, bone.getPivotY() / 16.0f, bone.getPivotZ() / 16.0f);
    }

    public static void translateToPivotPoint(MatrixStack poseStack, GeoCube cube) {
        poseStack.translate(cube.pivot().x() / 16.0f, cube.pivot().y() / 16.0f, cube.pivot().z() / 16.0f);
    }

    public static void translateAwayFromPivotPoint(MatrixStack poseStack, GeoBone bone) {
        poseStack.translate(-bone.getPivotX() / 16.0f, -bone.getPivotY() / 16.0f, -bone.getPivotZ() / 16.0f);
    }

    public static void translateAwayFromPivotPoint(MatrixStack poseStack, GeoCube cube) {
        poseStack.translate(-cube.pivot().x() / 16.0f, -cube.pivot().y() / 16.0f, -cube.pivot().z() / 16.0f);
    }

    public static void prepMatrixForBone(MatrixStack poseStack, GeoBone bone) {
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
}
