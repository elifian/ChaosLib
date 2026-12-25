package dev.elifian.chaoslib.common.engine.block.vanilla;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import org.joml.Matrix4f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ChaosBellVisualTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void bodyKeepsTheBlockSpaceOfTheVanillaRenderer() {
        ChaosVanillaPose.assertSamePose(new Matrix4f(), ChaosVanillaPose.engine(0.0f, ChaosBellVisual::modelPose));
    }

    @Test
    void swingAxisAndSignMatchTheVanillaRenderer() {
        float swing = 0.25f;
        for (Direction hit : Direction.values()) {
            float xRot = 0.0f;
            float zRot = 0.0f;
            if (hit == Direction.NORTH) xRot = -swing;
            else if (hit == Direction.SOUTH) xRot = swing;
            else if (hit == Direction.EAST) zRot = -swing;
            else if (hit == Direction.WEST) zRot = swing;
            assertEquals(xRot, swing * ChaosBellVisual.swingSignX(hit), hit.getName());
            assertEquals(zRot, swing * ChaosBellVisual.swingSignZ(hit), hit.getName());
        }
    }

    @Test
    void shakingBellCarriesItsTicksAndRestsWhenItStops() {
        BellBlockEntity bell = new BellBlockEntity(BlockPos.ZERO, Blocks.BELL.defaultBlockState());
        ChaosBellVisual visual = new ChaosBellVisual();
        float[] channels = new float[visual.channelCount()];
        bell.shaking = true;
        bell.clickDirection = Direction.WEST;
        bell.ticks = 7;
        visual.writeChannels(bell, channels);

        assertTrue(visual.moving(bell));
        assertArrayEquals(new float[]{7.0f, 8.0f, 0.0f, 1.0f}, channels);

        bell.shaking = false;
        visual.writeChannels(bell, channels);
        assertFalse(visual.moving(bell));
        assertEquals(0.0f, channels[2]);
        assertEquals(0.0f, channels[3]);
    }
}
