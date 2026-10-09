package dev.elifian.chaoslib.common.engine.block;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ChaosRetainedPendingFinishesTest {
    @Test
    void firesWhenCycleReached() {
        ChaosRetainedWorldIndex.PendingFinishes pending = new ChaosRetainedWorldIndex.PendingFinishes();
        List<Long> fired = new ArrayList<>();
        pending.put(7L, 1.0f);

        pending.poll(pos -> true, pos -> 1.0f, (pos, cycle) -> fired.add(pos));

        assertEquals(List.of(7L), fired);
        assertTrue(pending.isEmpty());
    }

    @Test
    void waitsBelowCycle() {
        ChaosRetainedWorldIndex.PendingFinishes pending = new ChaosRetainedWorldIndex.PendingFinishes();
        List<Long> fired = new ArrayList<>();
        pending.put(7L, 1.0f);

        pending.poll(pos -> true, pos -> 0.4f, (pos, cycle) -> fired.add(pos));

        assertEquals(List.of(), fired);
        assertFalse(pending.isEmpty());
    }

    @Test
    void dropsUnretained() {
        ChaosRetainedWorldIndex.PendingFinishes pending = new ChaosRetainedWorldIndex.PendingFinishes();
        List<Long> fired = new ArrayList<>();
        pending.put(7L, 1.0f);

        pending.poll(pos -> false, pos -> 1.0f, (pos, cycle) -> fired.add(pos));

        assertEquals(List.of(), fired);
        assertTrue(pending.isEmpty());
    }

    @Test
    void restartDuringFinish() {
        ChaosRetainedWorldIndex.PendingFinishes pending = new ChaosRetainedWorldIndex.PendingFinishes();
        List<Long> fired = new ArrayList<>();
        pending.put(7L, 1.0f);

        pending.poll(pos -> true, pos -> 1.0f, (pos, cycle) -> {
            fired.add(pos);
            pending.put(pos, 0.0f);
        });

        assertEquals(List.of(7L), fired);
        assertFalse(pending.isEmpty());

        pending.poll(pos -> true, pos -> 0.0f, (pos, cycle) -> fired.add(pos));

        assertEquals(List.of(7L, 7L), fired);
        assertTrue(pending.isEmpty());
    }
}
