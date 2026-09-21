package dev.elifian.chaoslib.engine;

import dev.elifian.chaoslib.platform.ClientOnly;

/**
 * Deterministic per-position animation phase, shared by the block and entity scenes. Because the GPU
 * derives the pose from this value plus a single global clock uniform, identical instances desynchronise
 * without any per-instance CPU state.
 */
@ClientOnly
public final class ChaosEnginePhase {
    private ChaosEnginePhase() {
    }

    /** Returns a phase in {@code [0, 1)} deterministically derived from an integer world position. */
    public static float forPosition(int x, int y, int z) {
        int hash = x * 0x9E3779B1 ^ y * 0x85EBCA77 ^ z * 0xC2B2AE3D;
        hash ^= hash >>> 15;
        hash *= 0x2545F491;
        hash ^= hash >>> 13;
        return (hash >>> 8) / (float) (1 << 24);
    }
}
