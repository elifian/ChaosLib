package dev.elifian.chaoslib.engine.hook;

import dev.elifian.chaoslib.engine.ChaosEngine;

/**
 * Entry points used by the section invalidation mixin, so every injection stays a single call.
 */
public final class LevelRendererHooks {
    private LevelRendererHooks() {
    }

    /** Feeds Minecraft's own section invalidation into the retained engine index. */
    public static void markEngineSectionDirty(int sectionX, int sectionY, int sectionZ) {
        ChaosEngine.markSectionDirty(sectionX, sectionY, sectionZ);
    }

    /** Drops the whole retained engine index when the renderer rebuilds everything. */
    public static void invalidateEngine() {
        ChaosEngine.invalidateAll();
    }
}
