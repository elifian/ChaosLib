//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.block.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.joml.Matrix4f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ChaosSignVisualTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void standingSignsMatchTheVanillaRendererInAllSixteenRotations() {
        for (int rotation = 0; rotation < 16; rotation++) {
            BlockState state = Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rotation);
            PoseStack vanilla = new PoseStack();
            vanilla.translate(0.5f, 0.75f * 0.6666667f, 0.5f);
            vanilla.mulPose(Axis.YP.rotationDegrees(-((SignBlock) state.getBlock()).getYRotationDegrees(state)));
            vanilla.scale(0.6666667f, -0.6666667f, -0.6666667f);
            assertMatches(vanilla, state);
        }
    }

    @Test
    void wallSignsMatchTheVanillaRenderer() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockState state = Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, facing);
            PoseStack vanilla = new PoseStack();
            vanilla.translate(0.5f, 0.75f * 0.6666667f, 0.5f);
            vanilla.mulPose(Axis.YP.rotationDegrees(-((SignBlock) state.getBlock()).getYRotationDegrees(state)));
            vanilla.translate(0.0f, -0.3125f, -0.4375f);
            vanilla.scale(0.6666667f, -0.6666667f, -0.6666667f);
            assertMatches(vanilla, state);
        }
    }

    @Test
    void hangingSignsMatchTheVanillaRenderer() {
        for (int rotation = 0; rotation < 16; rotation++) assertHanging(Blocks.OAK_HANGING_SIGN.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, rotation));
        for (Direction facing : Direction.Plane.HORIZONTAL) assertHanging(Blocks.OAK_WALL_HANGING_SIGN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
    }

    @Test
    void formsShowTheVanillaParts() {
        assertEquals(ChaosSignVisual.Form.STANDING, ChaosSignVisual.Form.of(Blocks.OAK_SIGN.defaultBlockState()));
        assertEquals(ChaosSignVisual.Form.WALL, ChaosSignVisual.Form.of(Blocks.OAK_WALL_SIGN.defaultBlockState()));
        assertEquals(ChaosSignVisual.Form.CEILING, ChaosSignVisual.Form.of(Blocks.OAK_HANGING_SIGN.defaultBlockState()));
        assertEquals(ChaosSignVisual.Form.CEILING_ATTACHED, ChaosSignVisual.Form.of(Blocks.OAK_HANGING_SIGN.defaultBlockState().setValue(BlockStateProperties.ATTACHED, true)));
        assertEquals(ChaosSignVisual.Form.WALL_HANGING, ChaosSignVisual.Form.of(Blocks.OAK_WALL_HANGING_SIGN.defaultBlockState()));
    }

    private static void assertHanging(BlockState state) {
        PoseStack vanilla = new PoseStack();
        vanilla.translate(0.5, 0.9375, 0.5);
        vanilla.mulPose(Axis.YP.rotationDegrees(-((SignBlock) state.getBlock()).getYRotationDegrees(state)));
        vanilla.translate(0.0f, -0.3125f, 0.0f);
        vanilla.scale(1.0f, -1.0f, -1.0f);
        assertMatches(vanilla, state);
    }

    private static void assertMatches(PoseStack vanilla, BlockState state) {
        float turn = ChaosSignVisual.vanillaTurn(state);
        float yaw = ChaosVanillaVisual.quarterTurns(turn);
        ChaosSignVisual.Form form = ChaosSignVisual.Form.of(state);
        ChaosVanillaPose.assertSamePose(new Matrix4f(vanilla.last().pose()), ChaosVanillaPose.engine(yaw, pose -> ChaosSignVisual.modelPose(pose, form, turn - yaw)));
    }
}
