package dev.elifian.chaoslib.common.api.locomotion;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Leg topology of a gait: which legs pair up, which step on the same beat and in what order they are considered. The
 * default {@link #pairs()} expects legs in left/right pairs from front to back and steps diagonals together; supply a
 * custom pattern for other bodies, such as a hexapod tripod. Indices outside the leg count mean "no such leg".
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Experimental
public interface GeoGaitPattern {
    /** The order legs are considered for stepping each tick. */
    int[] stepOrder(int legCount);

    /** The leg paired with this one across the body, or an out-of-range index if none. */
    int partner(int leg);

    /** The leg one beat ahead of this one, or an out-of-range index if none. */
    int diagonalFront(int leg);

    /** The leg one beat behind this one, or an out-of-range index if none. */
    int diagonalBack(int leg);

    /** Whether this leg steps on the first beat rather than the second. */
    boolean leadsPhase(int leg);

    /** Legs in left/right pairs from front to back, left first, stepping diagonals together. */
    static GeoGaitPattern pairs() {
        return Pairs.INSTANCE;
    }

    final class Pairs implements GeoGaitPattern {
        private static final Pairs INSTANCE = new Pairs();

        private Pairs() {
        }

        @Override
        public int[] stepOrder(int legCount) {
            int[] order = new int[legCount];
            int next = 0;
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < legCount; i++) {
                    if (this.leadsPhase(i) == (pass == 0)) order[next++] = i;
                }
            }
            return order;
        }

        @Override
        public int partner(int leg) {
            return leg % 2 == 0 ? leg + 1 : leg - 1;
        }

        @Override
        public int diagonalFront(int leg) {
            return leg % 2 == 0 ? leg - 1 : leg - 3;
        }

        @Override
        public int diagonalBack(int leg) {
            return leg % 2 == 0 ? leg + 3 : leg + 1;
        }

        @Override
        public boolean leadsPhase(int leg) {
            boolean left = leg % 2 == 0;
            return (leg / 2) % 2 == 0 ? left : !left;
        }
    }
}
