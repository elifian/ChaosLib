package dev.elifian.chaoslib.common.molang;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class MolangRuntimeEvaluationTest {
    private static final double EPSILON = 1.0e-9d;

    @Test
    void literalMathFolds() {
        MolangRuntime.MolangExpression expression = MolangRuntime.parse("2 * (3 + 4) - 1");

        assertTrue(MolangRuntime.isConstant(expression));
        assertEquals(13.0d, MolangRuntime.constantValue(expression).asNumber(), EPSILON);
    }

    @Test
    void queryIsNotConstant() {
        assertFalse(MolangRuntime.isConstant(MolangRuntime.parse("math.sin(query.anim_time * 90)")));
    }

    @Test
    void pathsIgnoreCase() {
        MolangRuntime.MutableContext context = new MolangRuntime.MutableContext();
        context.withValue("variable.speed", 3.0d);

        assertEquals(3.0d, MolangRuntime.parse("V.Speed").evaluateNumber(context), EPSILON);
        assertEquals(7.0d, MolangRuntime.parse("T.Local = 7; return temp.local;").evaluateNumber(context), EPSILON);
    }

    @Test
    void negateDivideModCompare() {
        MolangRuntime.MutableContext context = new MolangRuntime.MutableContext();
        context.withValue("variable.speed", 2.0d);

        assertEquals(1.0d, MolangRuntime.parse("-(variable.speed * 6 - 2) / 2 % 5 > -4").evaluateNumber(context), EPSILON);
    }

    @Test
    void sqrtAbsMaxMin() {
        MolangRuntime.MutableContext context = new MolangRuntime.MutableContext();
        context.withValue("variable.speed", 4.0d);

        assertEquals(2.0d, MolangRuntime.parse("math.sqrt(variable.speed)").evaluateNumber(context), EPSILON);
        assertEquals(4.0d, MolangRuntime.parse("math.abs(-variable.speed)").evaluateNumber(context), EPSILON);
        assertEquals(4.0d, MolangRuntime.parse("math.max(variable.speed, 1, 2, 3)").evaluateNumber(context), EPSILON);
        assertEquals(1.0d, MolangRuntime.parse("math.min(variable.speed, 1, 2, 3)").evaluateNumber(context), EPSILON);
    }

    @Test
    void nestedMathCalls() {
        MolangRuntime.MutableContext context = new MolangRuntime.MutableContext();
        context.withValue("variable.radians", Math.PI / 2.0d);

        assertEquals(1.0d, MolangRuntime.parse("math.sin(math.to_deg(variable.radians))").evaluateNumber(context), EPSILON);
    }

    @Test
    void queryCallArguments() {
        MolangRuntime.MutableContext context = new MolangRuntime.MutableContext();
        context.withQueryResolver(new MolangQueryResolver() {
            @Override
            public MolangRuntime.MolangValue resolveValue(String normalizedPath, MolangRuntime.Context queryContext) {
                return null;
            }

            @Override
            public MolangRuntime.MolangValue resolveCall(
                    String normalizedName,
                    List<MolangRuntime.MolangValue> args,
                    MolangRuntime.Context queryContext
            ) {
                return MolangRuntime.MolangValue.number(args.get(0).asNumber() * 2.0d);
            }
        });

        assertEquals(4.0d, MolangRuntime.parse("query.doubled(2)").evaluateNumber(context), EPSILON);
        assertEquals(10.0d, MolangRuntime.parse("q.doubled(5)").evaluateNumber(context), EPSILON);
    }
}
