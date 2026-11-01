package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.engine.block.ChaosColoredLightVolume;
import dev.elifian.chaoslib.common.engine.block.ChaosEngineBlockScene;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedBlockEntityManager;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedRenderBackend;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedWorldIndex;
import dev.elifian.chaoslib.common.engine.entity.ChaosEngineEntityScene;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.jetbrains.annotations.Nullable;

/** The retained renderer state of one client level; a secondary one draws a level the player is not in, without entities or coloured light. */
@ClientOnly
final class ChaosEngineContext {
    final boolean secondary;
    final ChaosRetainedBlockEntityManager blockEntities = new ChaosRetainedBlockEntityManager();
    @Nullable ChaosEngineBlockScene scene;
    @Nullable ChaosRetainedRenderBackend backend;
    @Nullable ChaosRetainedWorldIndex retainedIndex;
    @Nullable ChaosColoredLightVolume coloredLightVolume;
    @Nullable ChaosEngineEntityScene entityScene;
    boolean initializationFailed;
    boolean framePrepared;

    ChaosEngineContext(boolean secondary) {
        this.secondary = secondary;
    }
}
