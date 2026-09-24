package dev.elifian.chaoslib.engine.block;

import com.google.gson.JsonParser;
import dev.elifian.chaoslib.api.block.ChaosRetainedAppearance;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ChaosRetainedInstanceDataTest {
    @Test
    void compactLightPacksNibbles() {
        assertEquals(0xD7, ChaosRetainedWorldIndex.compactLight((13 << 20) | (7 << 4)));
    }

    @Test
    void faceBitOrder() {
        assertEquals(0, ChaosRetainedWorldIndex.faceBit(Direction.EAST));
        assertEquals(1, ChaosRetainedWorldIndex.faceBit(Direction.WEST));
        assertEquals(2, ChaosRetainedWorldIndex.faceBit(Direction.UP));
        assertEquals(3, ChaosRetainedWorldIndex.faceBit(Direction.DOWN));
        assertEquals(4, ChaosRetainedWorldIndex.faceBit(Direction.SOUTH));
        assertEquals(5, ChaosRetainedWorldIndex.faceBit(Direction.NORTH));
    }

    @Test
    void faceLightWords() {
        int[] faceLight = {0x10, 0x32, 0x54, 0x76, 0x98, 0xBA};

        assertEquals(0x76543210, ChaosEngineBlockScene.packFaceLightWordA(faceLight));
        assertEquals(0xBA98, ChaosEngineBlockScene.packFaceLightWordB(faceLight));
    }

    @Test
    void flagsPackYawAndCull() {
        assertEquals(0x16F, ChaosEngineBlockScene.packFlags(3, 0b101101, false, false));
    }

    @Test
    void flagsPackTriggeredTarget() {
        assertEquals(0x7FD, ChaosEngineBlockScene.packFlags(2, 0x3F, true, true));
    }

    @Test
    void triggeredCycleBeforeStart() {
        assertEquals(0.0f, ChaosEngineBlockTable.interpolateTriggeredCycle(0.0f, 1.0f, 10.0f, 9.0f, 2.0f));
    }

    @Test
    void triggeredCycleMidway() {
        assertEquals(0.5f, ChaosEngineBlockTable.interpolateTriggeredCycle(0.0f, 1.0f, 10.0f, 10.25f, 2.0f));
    }

    @Test
    void triggeredCycleCapsAtTarget() {
        assertEquals(1.0f, ChaosEngineBlockTable.interpolateTriggeredCycle(0.0f, 1.0f, 10.0f, 11.0f, 2.0f));
    }

    @Test
    void triggeredCycleReverses() {
        assertEquals(0.25f, ChaosEngineBlockTable.interpolateTriggeredCycle(0.5f, 0.0f, 11.0f, 11.125f, 2.0f));
    }

    @Test
    void triggeredCycleReversalEnds() {
        assertEquals(0.0f, ChaosEngineBlockTable.interpolateTriggeredCycle(0.5f, 0.0f, 11.0f, 11.25f, 2.0f));
    }

    @Test
    void appearanceFlags() {
        ChaosRetainedAppearance appearance = ChaosRetainedAppearanceLoader.parse(JsonParser.parseString(
                "{\"model\":\"geo/cube.geo.json\",\"texture\":\"textures/cube.png\",\"bounding_radius\":1.0,"
                        + "\"occludes_neighbors\":true,\"triggered\":true}").getAsJsonObject(), "chaoslibtest");

        assertTrue(appearance.occludesNeighbors());
        assertTrue(appearance.triggered());
    }

    @Test
    void appearanceWithoutFlags() {
        ChaosRetainedAppearance appearance = ChaosRetainedAppearanceLoader.parse(JsonParser.parseString(
                "{\"model\":\"geo/cube.geo.json\",\"texture\":\"textures/cube.png\",\"bounding_radius\":1.0}")
                .getAsJsonObject(), "chaoslibtest");

        assertFalse(appearance.occludesNeighbors());
    }
}
