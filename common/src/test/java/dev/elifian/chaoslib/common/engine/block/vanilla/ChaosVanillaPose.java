package dev.elifian.chaoslib.common.engine.block.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Consumer;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Vanilla renderer transforms against a visual's draw-space pose plus the engine's placement. */
final class ChaosVanillaPose {
    private ChaosVanillaPose() {
    }

    /** The engine places draw space at the block centre, turned by rotateY of the instance yaw. */
    static Matrix4f engine(float yawDegrees, Consumer<PoseStack> modelToDraw) {
        PoseStack pose = new PoseStack();
        pose.translate(0.5f, 0.5f, 0.5f);
        rotate(pose, new Quaternionf().rotationY((float) Math.toRadians(yawDegrees)));
        modelToDraw.accept(pose);
        return new Matrix4f(pose.last().pose());
    }

    static void assertSamePose(Matrix4f vanilla, Matrix4f engine) {
        assertTrue(vanilla.equals(engine, 1.0e-5f), () -> "vanilla " + vanilla + " engine " + engine);
    }

    //#if MC >= 26.3
    //$$ static void rotate(PoseStack pose, Quaternionf rotation) {
        //$$ pose.rotate(rotation);
    //$$ }
    //#else
    static void rotate(PoseStack pose, Quaternionf rotation) {
        pose.mulPose(rotation);
    }
    //#endif
}
