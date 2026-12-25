package dev.elifian.chaoslib.common.engine.binding;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChaosLazyIndexTest {
    @Test
    void buildOvertakenByInvalidationIsNotServed() {
        AtomicInteger builds = new AtomicInteger();
        ChaosLazyIndex<?>[] self = new ChaosLazyIndex<?>[1];
        ChaosLazyIndex<Integer> index = new ChaosLazyIndex<>(() -> {
            int build = builds.incrementAndGet();
            // Another thread registers while the first build runs.
            if (build == 1) self[0].invalidate();
            return build;
        });
        self[0] = index;

        assertEquals(2, index.get());
        assertEquals(2, index.get());
        assertEquals(2, builds.get());
    }

    @Test
    void invalidationAfterBuildRebuildsOnNextRead() {
        AtomicInteger builds = new AtomicInteger();
        ChaosLazyIndex<Integer> index = new ChaosLazyIndex<>(builds::incrementAndGet);

        assertEquals(1, index.get());
        index.invalidate();

        assertEquals(2, index.get());
    }
}
