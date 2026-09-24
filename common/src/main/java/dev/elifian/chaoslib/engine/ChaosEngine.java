package dev.elifian.chaoslib.engine;

import com.mojang.logging.LogUtils;
import dev.elifian.chaoslib.api.iris.IrisCompat;
import dev.elifian.chaoslib.engine.block.ChaosEngineBlockScene;
import dev.elifian.chaoslib.engine.block.ChaosRetainedLegacyBackend;
import dev.elifian.chaoslib.engine.block.ChaosRetainedBlockEntityManager;
import dev.elifian.chaoslib.engine.block.ChaosRetainedRenderBackend;
import dev.elifian.chaoslib.engine.block.ChaosRetainedWorldIndex;
import dev.elifian.chaoslib.engine.entity.ChaosEngineEntityScene;
import dev.elifian.chaoslib.engine.entity.ChaosRetainedEntityManager;
import dev.elifian.chaoslib.engine.entity.ChaosShaderPackEffectDraw;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.platform.Services;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderContext;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStage;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

@ClientOnly
public final class ChaosEngine {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int INITIAL_INSTANCE_CAPACITY = 4096;

    private static @Nullable ChaosEngineBlockScene scene;
    private static @Nullable ChaosRetainedRenderBackend backend;
    private static @Nullable ChaosRetainedWorldIndex retainedIndex;
    private static @Nullable ChaosEngineEntityScene entityScene;
    private static boolean initializationFailed;

    private ChaosEngine() {
    }

    public static void register() {
        Services.RENDER_EVENTS.registerWorldRenderStageListener(ChaosEngine::onWorldRenderStage);
    }

    public static @Nullable ChaosEngineBlockScene getScene() {
        return scene;
    }

    public static @Nullable ChaosRetainedWorldIndex getRetainedIndex() {
        return retainedIndex;
    }

    public static @Nullable ChaosEngineEntityScene getEntityScene() {
        return entityScene;
    }

    public static @Nullable ChaosRetainedRenderBackend getBlockBackend() {
        return backend;
    }

    public static boolean isActive() {
        return backend != null && ChaosEngineConfig.isEnabled();
    }

    public static void markSectionDirty(int sectionX, int sectionY, int sectionZ) {
        ChaosRetainedWorldIndex index = retainedIndex;
        if (index != null) {
            index.markSectionDirty(sectionX, sectionY, sectionZ);
        }
    }

    public static void markBlockChanged(int blockX, int blockY, int blockZ) {
        ChaosRetainedWorldIndex index = retainedIndex;
        if (index != null) {
            index.markBlockChanged(blockX, blockY, blockZ);
        }
    }

    public static void triggerBlockAnimation(int blockX, int blockY, int blockZ, float cycle) {
        ChaosRetainedWorldIndex index = retainedIndex;
        if (index != null) {
            index.triggerBlockAnimation(blockX, blockY, blockZ, cycle);
        }
    }

    public static void predictAnimation(
            int blockX, int blockY, int blockZ, float activeCycle, float idleCycle, BooleanSupplier isActive
    ) {
        ChaosRetainedWorldIndex index = retainedIndex;
        if (index != null) {
            index.predictAnimation(blockX, blockY, blockZ, activeCycle, idleCycle, isActive);
        }
    }

    public static boolean isLocalPlayerMenuOpen() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.containerMenu != player.inventoryMenu;
    }

    public static void markChunkDirty(int chunkX, int chunkZ) {
        ChaosRetainedWorldIndex index = retainedIndex;
        if (index != null) {
            index.markChunkDirty(chunkX, chunkZ);
        }
    }

    public static void invalidateAll() {
        ChaosRetainedWorldIndex index = retainedIndex;
        if (index != null) {
            index.clear();
        }
        if (scene != null) {
            scene.resetGpuAllocations();
        }
        if (entityScene != null) {
            entityScene.resetGpuAllocations();
        }
        ChaosRetainedBlockEntityManager.clear();
        ChaosRetainedEntityManager.clear();
    }

    public static void shutdown() {
        if (backend != null) {
            backend.close();
        }
        if (entityScene != null) {
            entityScene.close();
        }
        ChaosRetainedBlockEntityManager.clear();
        ChaosRetainedEntityManager.clear();
        backend = null;
        scene = null;
        retainedIndex = null;
        entityScene = null;
        initializationFailed = false;
        ChaosEngineCapabilities.invalidate();
    }

    private static void onWorldRenderStage(ChaosWorldRenderContext context) {
        ChaosShaderPackEffectDraw.flush();
        if (!ChaosEngineConfig.isEnabled() || initializationFailed) {
            return;
        }

        if (context.stage() == ChaosWorldRenderStage.AFTER_ENTITIES) {
            renderEntityScene(context);
            return;
        }

        if (context.stage() != ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES) {
            return;
        }

        if (!ensureInitialized()) {
            return;
        }

        ChaosRetainedRenderBackend activeBackend = backend;
        ChaosRetainedWorldIndex index = retainedIndex;
        if (activeBackend == null || index == null) {
            return;
        }

        try {
            index.setLevel(Minecraft.getInstance().level);
            ChaosRetainedBlockEntityManager.flush(activeBackend);
            index.processDirtySections(ChaosEngineConfig.getMaxSectionRefreshesPerFrame());
            activeBackend.render(context);
        } catch (RuntimeException exception) {
            LOGGER.error("ChaosEngine frame failed; disabling the retained renderer", exception);
            initializationFailed = true;
            shutdownQuietly();
        }
    }

    private static void renderEntityScene(ChaosWorldRenderContext context) {
        if (!ensureInitialized()) {
            return;
        }

        ChaosEngineEntityScene activeEntityScene = entityScene;
        if (activeEntityScene == null) {
            return;
        }

        try {
            ChaosRetainedEntityManager.updateBlends(activeEntityScene);
            if (!IrisCompat.isShaderPackActive()) {
                activeEntityScene.render(context);
            }
        } catch (RuntimeException exception) {
            LOGGER.error("ChaosEngine entity frame failed; disabling the retained renderer", exception);
            initializationFailed = true;
            shutdownQuietly();
        }
    }

    private static boolean ensureInitialized() {
        if (backend != null) {
            return true;
        }

        try {
            ChaosRetainedRenderBackend created;
            if (ChaosEngineCapabilities.isSupported()) {
                ChaosEngineBlockScene retained = new ChaosEngineBlockScene(INITIAL_INSTANCE_CAPACITY);
                scene = retained;
                created = retained;
                entityScene = new ChaosEngineEntityScene(INITIAL_INSTANCE_CAPACITY);
                LOGGER.info("ChaosEngine retained renderer initialised");
            } else {
                created = new ChaosRetainedLegacyBackend();
                LOGGER.info("ChaosEngine legacy TF/CPU retained-path renderer initialised");
            }
            backend = created;
            retainedIndex = new ChaosRetainedWorldIndex(created);
            return true;
        } catch (RuntimeException exception) {
            LOGGER.error("ChaosEngine initialisation failed", exception);
            initializationFailed = true;
            shutdownQuietly();
            return false;
        }
    }

    private static void shutdownQuietly() {
        try {
            if (backend != null) {
                backend.close();
            }
            if (entityScene != null) {
                entityScene.close();
            }
        } catch (RuntimeException exception) {
            LOGGER.warn("ChaosEngine teardown failed", exception);
        } finally {
            ChaosRetainedEntityManager.clear();
            backend = null;
            scene = null;
            retainedIndex = null;
            entityScene = null;
        }
    }
}

