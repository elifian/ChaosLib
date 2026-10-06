package dev.elifian.chaoslib.common.molang.query.scoreboard;

import dev.elifian.chaoslib.common.molang.MolangQueryNames;
import dev.elifian.chaoslib.common.molang.MolangRuntime;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class MolangScoreboardQueryProviderTest {
    private static final double EPSILON = 1.0e-9d;

    private final MolangScoreboardQueryProvider provider = new MolangScoreboardQueryProvider(new MolangScoreboardQueryProvider.Access() {
        private final Map<String, Integer> scores = Map.of("kills:dummy", 42, "kills:other", 7);

        @Override
        public Integer getScore(String objective, String scoreHolder) {
            return scores.get(objective + ":" + scoreHolder);
        }

        @Override
        public String getCurrentScoreHolder() {
            return "dummy";
        }
    });

    @Test
    void currentHolderScore() {
        assertEquals(42.0d, score("kills"), EPSILON);
    }

    @Test
    void explicitHolderScore() {
        assertEquals(7.0d, score("kills", "other"), EPSILON);
    }

    @Test
    void missingScoreIsZero() {
        assertEquals(0.0d, score("deaths"), EPSILON);
        assertEquals(0.0d, score("kills", "nobody"), EPSILON);
    }

    private double score(String... args) {
        List<MolangRuntime.MolangValue> values = Arrays.stream(args).map(MolangRuntime.MolangValue::string).toList();
        return provider.callQuery(MolangQueryNames.SCOREBOARD, values).asNumber();
    }
}
