package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public final class ChaosEnginePhase {
    private ChaosEnginePhase() {
    }

    public static float forPosition(int x, int y, int z) {
        int hash = x * 0x9E3779B1 ^ y * 0x85EBCA77 ^ z * 0xC2B2AE3D;
        hash ^= hash >>> 15;
        hash *= 0x2545F491;
        hash ^= hash >>> 13;
        return (hash >>> 8) / (float) (1 << 24);
    }
}
