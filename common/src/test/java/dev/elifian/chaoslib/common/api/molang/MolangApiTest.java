package dev.elifian.chaoslib.common.api.molang;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class MolangApiTest {
    private static final double EPSILON = 1.0e-9d;

    @Test
    void providerValueAndCall() {
        MolangApiQueryProvider provider = new MolangApiQueryProvider() {
            @Override
            public MolangValue getQueryValue(String normalizedPath) {
                return "query.foo".equals(normalizedPath) ? Molang.number(7.0d) : null;
            }

            @Override
            public MolangValue callQuery(String normalizedName, List<MolangValue> args) {
                return "query.double".equals(normalizedName) ? Molang.number(args.get(0).asNumber() * 2.0d) : null;
            }
        };
        MolangMutableContext context = Molang.mutableContext().withQueryProvider(provider);

        assertEquals(13.0d, Molang.parse("query.foo + query.double(3)").evaluateNumber(context), EPSILON);
    }

    @Test
    void standardQueries() {
        MolangMutableContext context = Molang.mutableContext().withQueryResolver(Molang.standardResolver());

        assertEquals(1.0d, Molang.parse("query.all(4, 4, 4)").evaluateNumber(context), EPSILON);
        assertEquals(0.0d, Molang.parse("query.any(4, 1, 2)").evaluateNumber(context), EPSILON);
        assertEquals(1.0d, Molang.parse("query.in_range(2, 1, 3)").evaluateNumber(context), EPSILON);
        assertEquals(3.0d, Molang.parse("query.count(1, 2, 3)").evaluateNumber(context), EPSILON);
    }

    @Test
    void suppliedValue() {
        MolangMutableContext context = Molang.mutableContext().withReadonlyValueSupplier("variable.energy", () -> Molang.number(6.0d));

        assertEquals(12.0d, Molang.parse("variable.energy * 2").evaluateNumber(context), EPSILON);
    }

    @Test
    void constantValue() {
        MolangExpression expression = Molang.constant(42.0d);

        assertTrue(Molang.isConstant(expression));
        assertEquals(42.0d, Molang.constantValue(expression).asNumber(), EPSILON);
    }
}
