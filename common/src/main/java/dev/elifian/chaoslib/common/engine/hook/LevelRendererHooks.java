package dev.elifian.chaoslib.common.engine.hook;

import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaVisuals;

public final class LevelRendererHooks {
    private LevelRendererHooks() {
    }

    public static void markEngineSectionDirty(int sectionX, int sectionY, int sectionZ) {
        ChaosEngine.markSectionDirty(sectionX, sectionY, sectionZ);
    }

    public static void invalidateEngine() {
        ChaosEngine.invalidateAll();
    }

    /** The level renderer lets go of the level the player left, which nothing may keep alive at the title screen. */
    public static void leaveLevel() {
        ChaosEngine.leaveLevel();
        ChaosVanillaVisuals.forgetLevel();
    }
}
