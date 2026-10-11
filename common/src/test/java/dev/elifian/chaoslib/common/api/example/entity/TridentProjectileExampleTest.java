package dev.elifian.chaoslib.common.api.example.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class TridentProjectileExampleTest {
    @Test
    void flightRollInterpolates() {
        assertEquals(189.0f, TridentFlightMath.rollDegrees(5, 0, false, 0.25f), 1.0e-6f);
    }

    @Test
    void impactRollFreezes() {
        assertEquals(180.0f, TridentFlightMath.rollDegrees(5, 0, true, 0.0f), 1.0e-6f);
        assertEquals(180.0f, TridentFlightMath.rollDegrees(20, 15, true, 0.5f), 1.0e-6f);
    }
}
