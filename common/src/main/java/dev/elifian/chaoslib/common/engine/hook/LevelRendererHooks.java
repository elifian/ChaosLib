package dev.elifian.chaoslib.common.engine.hook;

import dev.elifian.chaoslib.common.engine.ChaosEngine;

public final class LevelRendererHooks {
    private LevelRendererHooks() {
    }

    public static void markEngineSectionDirty(int sectionX, int sectionY, int sectionZ) {
        ChaosEngine.markSectionDirty(sectionX, sectionY, sectionZ);
    }

    public static void invalidateEngine() {
        ChaosEngine.invalidateAll();
    }
}
