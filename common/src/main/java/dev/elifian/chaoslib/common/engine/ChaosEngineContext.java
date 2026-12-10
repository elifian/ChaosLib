package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.engine.block.ChaosColoredLightVolume;
import dev.elifian.chaoslib.common.engine.block.ChaosEngineBlockScene;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedBlockEntityManager;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedRenderBackend;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedWorldIndex;
import dev.elifian.chaoslib.common.engine.entity.ChaosEngineEntityScene;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.jetbrains.annotations.Nullable;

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
    /** Whether the backend was built while an Iris or Oculus pack without a ChaosLib pack renderer ran. */
    boolean foreignShaderPack;

    ChaosEngineContext(boolean secondary) {
        this.secondary = secondary;
    }
}
