package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.api.render.ChaosRetainedBackend;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ChaosRenderStrategyTest {
    @Test
    void legacyIsPortable() {
        assertEquals(ChaosRenderStrategy.PORTABLE, ChaosRenderStrategy.select(ChaosRetainedBackend.LEGACY, true));
    }
}
