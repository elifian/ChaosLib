package dev.elifian.chaoslib.engine.block;

import com.google.gson.JsonParser;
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
        assertEquals(0x16F, ChaosEngineBlockScene.packFlags(3, 0b101101));
    }

    @Test
    void appearanceFlags() {
        ChaosRetainedAppearance appearance = ChaosRetainedAppearanceLoader.parse(JsonParser.parseString(
                "{\"model\":\"geo/cube.geo.json\",\"texture\":\"textures/cube.png\",\"bounding_radius\":1.0,"
                        + "\"occludes_neighbors\":true}").getAsJsonObject(), "chaoslibtest");

        assertTrue(appearance.occludesNeighbors());
    }

    @Test
    void appearanceWithoutFlags() {
        ChaosRetainedAppearance appearance = ChaosRetainedAppearanceLoader.parse(JsonParser.parseString(
                "{\"model\":\"geo/cube.geo.json\",\"texture\":\"textures/cube.png\",\"bounding_radius\":1.0}")
                .getAsJsonObject(), "chaoslibtest");

        assertFalse(appearance.occludesNeighbors());
    }
}
