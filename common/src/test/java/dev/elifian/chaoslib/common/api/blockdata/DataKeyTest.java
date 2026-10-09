package dev.elifian.chaoslib.common.api.blockdata;

import dev.elifian.chaoslib.common.util.IdentifierUtil;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class DataKeyTest {
    @Test
    void denseWidthBoundaries() {
        assertEquals(DataKey.DenseWidth.BYTE, DataKey.DenseWidth.widthFor(255));
        assertEquals(DataKey.DenseWidth.SHORT, DataKey.DenseWidth.widthFor(256));
        assertEquals(DataKey.DenseWidth.SHORT, DataKey.DenseWidth.widthFor(65535));
        assertEquals(DataKey.DenseWidth.INT, DataKey.DenseWidth.widthFor(65536));
    }

    @Test
    void denseIntWidth() {
        assertEquals(DataKey.DenseWidth.SHORT, DataKey.denseInt(id("width_short"), 60000, 0).denseWidth());
    }

    @Test
    void defaultValues() {
        assertEquals(42, DataKey.denseInt(id("default_int"), 100, 42).defaultValue());
        assertTrue(DataKey.denseBoolean(id("default_bool"), true).defaultValue());
    }

    @Test
    void defaultAboveMaxRejected() {
        assertThrows(IllegalArgumentException.class, () -> DataKey.denseInt(id("default_high"), 10, 11));
    }

    @Test
    void negativeMaxRejected() {
        assertThrows(IllegalArgumentException.class, () -> DataKey.denseInt(id("max_negative"), -1, 0));
    }

    @Test
    void equalityByIdentity() {
        DataKey<Integer> a = DataKey.denseInt(id("equal_a"), 10, 0);
        DataKey<Boolean> b = DataKey.denseBoolean(id("equal_b"), false);

        assertEquals(a, a);
        assertNotEquals(a, b);
    }

    @Test
    void duplicateIdRejected() {
        ResourceLocation id = id("duplicate");
        DataKey.denseInt(id, 10, 0);

        assertThrows(IllegalStateException.class, () -> DataKey.denseBoolean(id, false));
    }

    private static ResourceLocation id(String path) {
        return IdentifierUtil.id("chaoslib_test", path);
    }
}
