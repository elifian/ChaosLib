package dev.elifian.chaoslib.gpu.shader;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class ChaosGpuShaderSourcesTest {
    @Test
    void relativeInclude() {
        assertEquals("#version 150\n// common include\nfloat helper() { return 1.0; }\n\nvoid main() { float v = helper(); }\n\n",
                ChaosGpuShaderSources.load("chaoslibtest/shader/main.glsl"));
    }

    @Test
    void absoluteInclude() {
        assertEquals("// common include\nfloat helper() { return 1.0; }\n\n\n",
                ChaosGpuShaderSources.load("chaoslibtest/shader/absolute.glsl"));
    }

    @Test
    void recursiveInclude() {
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> ChaosGpuShaderSources.load("chaoslibtest/shader/cycle_a.glsl"));

        assertEquals("Recursive ChaosLib shader include detected: chaoslibtest/shader/cycle_a.glsl", error.getMessage());
    }

    @Test
    void missingResource() {
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> ChaosGpuShaderSources.load("chaoslibtest/shader/none.glsl"));

        assertEquals("Missing ChaosLib shader resource: chaoslibtest/shader/none.glsl", error.getMessage());
    }
}
