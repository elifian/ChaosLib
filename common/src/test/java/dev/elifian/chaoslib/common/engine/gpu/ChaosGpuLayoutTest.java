package dev.elifian.chaoslib.common.engine.gpu;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ChaosGpuLayoutTest {
    @Test
    void injectAfterVersion() {
        String header = "// #version 100\n/* #version 150\n */\n#version 430 core\n";

        assertEquals(header + ChaosGpuLayout.defines() + "int x;\n", ChaosGpuLayout.inject(header + "int x;\n"));
    }

    @Test
    void injectAfterBareVersion() {
        assertEquals("#version 150\n" + ChaosGpuLayout.defines(), ChaosGpuLayout.inject("#version 150"));
    }

    @Test
    void injectWithoutVersion() {
        assertEquals(ChaosGpuLayout.defines() + "int x;\n", ChaosGpuLayout.inject("int x;\n"));
    }

    @Test
    void resolveReplacesNames() {
        assertEquals("a = 2 + 8;", ChaosGpuLayout.resolve("a = CHAOS_UNIT_LIGHTMAP + CHAOS_WORKGROUP_HIZ;"));
    }

    @Test
    void mat4Size() {
        assertEquals("16 64", ChaosGpuLayout.resolve("CHAOS_MAT4_FLOATS CHAOS_MAT4_BYTES"));
    }
}
