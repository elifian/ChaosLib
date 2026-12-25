package dev.elifian.chaoslib.common.engine.block.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import org.joml.Matrix4f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

final class ChaosShulkerBoxVisualTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void everyFacingMatchesTheVanillaRendererTransform() {
        for (Direction facing : Direction.values()) {
            PoseStack vanilla = new PoseStack();
            vanilla.translate(0.5f, 0.5f, 0.5f);
            vanilla.scale(0.9995f, 0.9995f, 0.9995f);
            ChaosVanillaPose.rotate(vanilla, facing.getRotation());
            vanilla.scale(1.0f, -1.0f, -1.0f);
            vanilla.translate(0.0f, -1.0f, 0.0f);
            ChaosVanillaPose.assertSamePose(new Matrix4f(vanilla.last().pose()), ChaosVanillaPose.engine(0.0f, pose -> ChaosShulkerBoxVisual.modelPose(pose, facing)));
        }
    }

    @Test
    void undyedAndDyedBoxesUseTheirVanillaSprites() {
        assertEquals(Sheets.DEFAULT_SHULKER_TEXTURE_LOCATION, ChaosShulkerBoxVisual.sprite(null));
        assertEquals(Sheets.DEFAULT_SHULKER_TEXTURE_LOCATION.atlasLocation(), ChaosShulkerBoxVisual.sprite(DyeColor.RED).atlasLocation());
        assertEquals("entity/shulker/shulker_red", ChaosShulkerBoxVisual.sprite(DyeColor.RED).texture().getPath());
    }

    @Test
    void closedBoxRestsWithTheLidDown() {
        ShulkerBoxBlockEntity box = new ShulkerBoxBlockEntity(BlockPos.ZERO, Blocks.SHULKER_BOX.defaultBlockState());
        ChaosShulkerBoxVisual visual = new ChaosShulkerBoxVisual();
        float[] channels = new float[visual.channelCount()];
        visual.writeChannels(box, channels);

        assertFalse(visual.moving(box));
        assertArrayEquals(new float[]{0.0f, 0.0f}, channels);
    }
}
