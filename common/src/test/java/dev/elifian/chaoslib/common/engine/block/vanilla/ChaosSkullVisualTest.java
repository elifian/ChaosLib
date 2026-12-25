package dev.elifian.chaoslib.common.engine.block.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import org.joml.Matrix4f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ChaosSkullVisualTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void floorHeadsMatchTheVanillaRendererInAllSixteenRotations() {
        for (int rotation = 0; rotation < 16; rotation++) {
            PoseStack vanilla = new PoseStack();
            vanilla.translate(0.5f, 0.0f, 0.5f);
            vanilla.scale(-1.0f, -1.0f, 1.0f);
            ChaosVanillaPose.rotate(vanilla, Axis.YP.rotation(RotationSegment.convertToDegrees(rotation) * ((float) Math.PI / 180)));
            assertMatches(vanilla, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, rotation));
        }
    }

    @Test
    void wallHeadsMatchTheVanillaRenderer() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            PoseStack vanilla = new PoseStack();
            vanilla.translate(0.5f - facing.getStepX() * 0.25f, 0.25f, 0.5f - facing.getStepZ() * 0.25f);
            vanilla.scale(-1.0f, -1.0f, 1.0f);
            ChaosVanillaPose.rotate(vanilla, Axis.YP.rotation(RotationSegment.convertToDegrees(RotationSegment.convertToSegment(facing.getOpposite())) * ((float) Math.PI / 180)));
            assertMatches(vanilla, Blocks.SKELETON_WALL_SKULL.defaultBlockState().setValue(WallSkullBlock.FACING, facing));
        }
    }

    @Test
    void playerDragonAndPiglinHeadsStayVanilla() {
        ChaosSkullVisual visual = new ChaosSkullVisual();
        for (Block block : new Block[]{Blocks.SKELETON_SKULL, Blocks.WITHER_SKELETON_WALL_SKULL, Blocks.ZOMBIE_HEAD, Blocks.CREEPER_WALL_HEAD}) assertTrue(visual.acceptsState(skull(block)));
        for (Block block : new Block[]{Blocks.PLAYER_HEAD, Blocks.DRAGON_WALL_HEAD, Blocks.PIGLIN_HEAD}) assertFalse(visual.acceptsState(skull(block)));
    }

    private static SkullBlockEntity skull(Block block) {
        return new SkullBlockEntity(BlockPos.ZERO, block.defaultBlockState());
    }

    private static void assertMatches(PoseStack vanilla, BlockState state) {
        Direction wall = ChaosSkullVisual.wall(state);
        float turn = ChaosSkullVisual.vanillaTurn(state, wall);
        float yaw = ChaosSkullVisual.yawDegrees(wall, turn);
        ChaosVanillaPose.assertSamePose(new Matrix4f(vanilla.last().pose()), ChaosVanillaPose.engine(yaw, pose -> ChaosSkullVisual.modelPose(pose, wall, turn - yaw)));
    }
}
