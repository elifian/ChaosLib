package dev.elifian.chaoslib.common.engine.gpu;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ChaosGpuBindingsTest {
    @Test
    void growsPastEight() {
        ChaosGpuBindings bindings = new ChaosGpuBindings();
        for (int slot = 0; slot < 20; slot++) bindings.storage(slot * 3, null);

        assertEquals(20, bindings.size());
        assertEquals(ChaosGpuBindings.Kind.STORAGE, bindings.kind(19));
        assertEquals(57, bindings.slot(19));
    }

    @Test
    void imageKeepsLevelAndFormat() {
        ChaosGpuBindings bindings = new ChaosGpuBindings();
        bindings.storage(1, null);
        bindings.image(4, null, 2, true, ChaosGpuTextureFormat.R32F);

        assertEquals(ChaosGpuBindings.Kind.IMAGE, bindings.kind(1));
        assertEquals(4, bindings.slot(1));
        assertEquals(2, bindings.level(1));
        assertTrue(bindings.write(1));
        assertEquals(ChaosGpuTextureFormat.R32F, bindings.format(1));
        assertFalse(bindings.write(0));
    }

    @Test
    void clearStartsOver() {
        ChaosGpuBindings bindings = new ChaosGpuBindings();
        bindings.uniform(1, null)
                .textureBuffer(2, null)
                .clear()
                .feedback(5, null);

        assertEquals(1, bindings.size());
        assertEquals(ChaosGpuBindings.Kind.FEEDBACK, bindings.kind(0));
        assertEquals(5, bindings.slot(0));
    }
}
