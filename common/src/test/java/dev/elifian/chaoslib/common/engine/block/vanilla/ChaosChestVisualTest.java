package dev.elifian.chaoslib.common.engine.block.vanilla;

import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ChaosChestVisualTest {
    private static final float EPSILON = 1.0e-6f;
    private static final BlockPos POS = BlockPos.ZERO;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void lidEasingMatchesVanilla() {
        for (float openness : new float[]{0.0f, 0.5f, 1.0f}) assertEquals(-vanillaLidXRot(openness), ChaosChestVisual.lidAngle(openness), EPSILON);
        assertEquals(0.0f, ChaosChestVisual.lidAngle(0.0f), EPSILON);
        assertEquals(0.875f * (float) (Math.PI / 2), ChaosChestVisual.lidAngle(0.5f), EPSILON);
        assertEquals((float) (Math.PI / 2), ChaosChestVisual.lidAngle(1.0f), EPSILON);
    }

    @Test
    void doubleChestTakesTheLargerOpenness() {
        ChestBlockEntity open = new ChestBlockEntity(POS, Blocks.CHEST.defaultBlockState());
        ChestBlockEntity closed = new ChestBlockEntity(POS.east(), Blocks.CHEST.defaultBlockState());
        open.triggerEvent(1, 1);
        for (int tick = 0; tick < 5; tick++) ChestBlockEntity.lidAnimateTick(null, POS, open.getBlockState(), open);

        float expected = open.getOpenNess(1.0f);
        assertEquals(0.5f, expected, 1.0e-5f);
        assertEquals(expected, ChaosChestVisual.openness(open, closed, 1.0f), EPSILON);
        assertEquals(expected, ChaosChestVisual.openness(closed, open, 1.0f), EPSILON);
        assertEquals(0.0f, ChaosChestVisual.openness(closed, null, 1.0f), EPSILON);
    }

    @Test
    void variantsPickTheirChestAtlasSprite() {
        ChestBlockEntity normal = new ChestBlockEntity(POS, Blocks.CHEST.defaultBlockState());
        TrappedChestBlockEntity trapped = new TrappedChestBlockEntity(POS, Blocks.TRAPPED_CHEST.defaultBlockState());
        EnderChestBlockEntity ender = new EnderChestBlockEntity(POS, Blocks.ENDER_CHEST.defaultBlockState());

        assertSprite("normal", normal, ChestType.SINGLE, false);
        assertSprite("normal_left", normal, ChestType.LEFT, false);
        assertSprite("normal_right", normal, ChestType.RIGHT, false);
        assertSprite("trapped", trapped, ChestType.SINGLE, false);
        assertSprite("trapped_left", trapped, ChestType.LEFT, false);
        assertSprite("christmas", normal, ChestType.SINGLE, true);
        assertSprite("christmas_right", trapped, ChestType.RIGHT, true);
        assertSprite("ender", ender, ChestType.SINGLE, false);
        assertSprite("ender", ender, ChestType.SINGLE, true);
        assertCopperSprites();
    }

    private static void assertSprite(String name, BlockEntity chest, ChestType type, boolean christmas) {
        Material sprite = ChaosChestVisual.vanillaSprite(chest, type, christmas);
        assertEquals(Sheets.CHEST_SHEET, sprite.atlasLocation());
        assertEquals("entity/chest/" + name, sprite.texture().getPath());
    }

    // ChestRenderer: the openness eased by a cubic, then lid.xRot = -(eased * PI / 2).
    private static float vanillaLidXRot(float openness) {
        float eased = 1.0f - openness;
        eased = 1.0f - eased * eased * eased;
        return -(eased * (float) (Math.PI / 2));
    }

    //#if MC >= 26.3
    //$$ private static void assertCopperSprites() {
        //$$ assertSprite("copper_exposed", new ChestBlockEntity(POS, Blocks.COPPER_CHEST.weathering().exposed().defaultBlockState()), ChestType.SINGLE, true);
        //$$ assertSprite("copper_oxidized_left", new ChestBlockEntity(POS, Blocks.COPPER_CHEST.waxed().oxidized().defaultBlockState()), ChestType.LEFT, false);
    //$$ }
    //#else
    // Copper chests arrive in 1.21.9.
    private static void assertCopperSprites() {
    }
    //#endif
}
