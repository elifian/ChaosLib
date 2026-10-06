package dev.elifian.chaoslib.common.molang;

import dev.elifian.chaoslib.common.api.molang.Molang;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class MolangRuntimeMathTest {
    private static final double EPSILON = 1.0e-9d;

    @Test
    void sinUsesDegrees() {
        assertEquals(1.0d, eval("math.sin(90)"), EPSILON);
    }

    @Test
    void cosUsesDegrees() {
        assertEquals(-1.0d, eval("math.cos(180)"), EPSILON);
    }

    @Test
    void atanReturnsDegrees() {
        assertEquals(45.0d, eval("math.atan(1)"), EPSILON);
    }

    @Test
    void modWrapsNegative() {
        assertEquals(359.0d, eval("math.mod(-1, 360)"), EPSILON);
    }

    @Test
    void minAngleWraps() {
        assertEquals(20.0d, eval("math.min_angle(350, 10)"), EPSILON);
    }

    @Test
    void lerpRotateWraps() {
        assertEquals(360.0d, eval("math.lerprotate(350, 10, 0.5)"), EPSILON);
    }

    @Test
    void zeroIsFalse() {
        assertEquals(2.0d, eval("0 ? 1 : 2"), EPSILON);
        assertEquals(1.0d, eval("0.000001 ? 1 : 2"), EPSILON);
    }

    private static double eval(String expression) {
        return Molang.parse(expression).evaluateNumber(Molang.mutableContext());
    }
}
