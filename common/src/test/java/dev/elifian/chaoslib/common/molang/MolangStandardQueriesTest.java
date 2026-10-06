package dev.elifian.chaoslib.common.molang;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class MolangStandardQueriesTest {
    private static final double EPSILON = 1.0e-9d;

    @Test
    void allComparesToFirst() {
        assertEquals(1.0d, call(MolangQueryNames.ALL, 5, 5, 5), EPSILON);
        assertEquals(0.0d, call(MolangQueryNames.ALL, 5, 5, 6), EPSILON);
    }

    @Test
    void anyComparesToFirst() {
        assertEquals(1.0d, call(MolangQueryNames.ANY, 5, 3, 5), EPSILON);
        assertEquals(0.0d, call(MolangQueryNames.ANY, 5, 3, 4), EPSILON);
    }

    @Test
    void approxEqUsesOneUlp() {
        assertEquals(1.0d, call(MolangQueryNames.APPROX_EQ, 1.0d, Math.nextUp(1.0d)), EPSILON);
        assertEquals(0.0d, call(MolangQueryNames.APPROX_EQ, 1.0d, 1.001d), EPSILON);
    }

    @Test
    void countFlattensArrays() {
        MolangRuntime.MolangValue array = MolangRuntime.MolangValue.array(List.of(
                MolangRuntime.MolangValue.number(1), MolangRuntime.MolangValue.number(2), MolangRuntime.MolangValue.number(3)));

        List<MolangRuntime.MolangValue> args = List.of(MolangRuntime.MolangValue.number(9), array);

        assertEquals(4.0d, MolangStandardQueries.resolveCall(MolangQueryNames.COUNT, args).asNumber(), EPSILON);
    }

    @Test
    void inRangeIsInclusive() {
        assertEquals(1.0d, call(MolangQueryNames.IN_RANGE, 3, 1, 3), EPSILON);
        assertEquals(0.0d, call(MolangQueryNames.IN_RANGE, 4, 1, 3), EPSILON);
    }

    @Test
    void noiseIsZeroAtOrigin() {
        assertEquals(0.0d, call(MolangQueryNames.NOISE, 0, 0, 0), EPSILON);
    }

    @Test
    void logReturnsArgument() {
        assertEquals(7.0d, call(MolangQueryNames.LOG, 7), EPSILON);
    }

    private static double call(String name, double... values) {
        List<MolangRuntime.MolangValue> args = new ArrayList<>(values.length);
        for (double value : values) {
            args.add(MolangRuntime.MolangValue.number(value));
        }
        return MolangStandardQueries.resolveCall(name, args).asNumber();
    }
}
