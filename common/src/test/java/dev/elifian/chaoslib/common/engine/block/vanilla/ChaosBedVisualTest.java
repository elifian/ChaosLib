//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.block.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import org.joml.Matrix4f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

final class ChaosBedVisualTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void everyFacingMatchesTheVanillaRendererTransform() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            PoseStack vanilla = new PoseStack();
            vanilla.translate(0.0f, 0.5625f, 0.0f);
            vanilla.mulPose(Axis.XP.rotationDegrees(90.0f));
            vanilla.translate(0.5f, 0.5f, 0.5f);
            vanilla.mulPose(Axis.ZP.rotationDegrees(180.0f + facing.toYRot()));
            vanilla.translate(-0.5f, -0.5f, -0.5f);
            ChaosVanillaPose.assertSamePose(new Matrix4f(vanilla.last().pose()), ChaosVanillaPose.engine(ChaosVanillaVisual.yawDegrees(facing), ChaosBedVisual::modelPose));
        }
    }
}
