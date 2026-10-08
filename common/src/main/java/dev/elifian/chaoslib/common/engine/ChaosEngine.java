package dev.elifian.chaoslib.common.engine;

import com.mojang.logging.LogUtils;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.engine.block.ChaosColoredLightVolume;
import dev.elifian.chaoslib.common.engine.block.ChaosEngineBlockScene;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedLegacyBackend;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedBlockEntityManager;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedRenderBackend;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedWorldIndex;
import dev.elifian.chaoslib.common.engine.entity.ChaosEngineEntityScene;
import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityManager;
import dev.elifian.chaoslib.common.engine.entity.ChaosShaderPackEffectDraw;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

@ClientOnly
public final class ChaosEngine {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int INITIAL_INSTANCE_CAPACITY = 4096;

    private static @Nullable ChaosEngineBlockScene scene;
    private static @Nullable ChaosRetainedRenderBackend backend;
    private static @Nullable ChaosRetainedWorldIndex retainedIndex;
    private static @Nullable ChaosColoredLightVolume coloredLightVolume;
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

    public static @Nullable ChaosColoredLightVolume getColoredLightVolume() {
        return coloredLightVolume;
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
        ChaosColoredLightVolume lightVolume = coloredLightVolume;
        ClientLevel level = Minecraft.getInstance().level;
        if (lightVolume != null && level != null) {
            lightVolume.onBlockChanged(level, new BlockPos(blockX, blockY, blockZ));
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
        coloredLightVolume = null;
        entityScene = null;
        initializationFailed = false;
        ChaosGpu.executor().flushDeletions();
    }

    private static void onWorldRenderStage(ChaosWorldRenderContext context) {
        if (context.stage() == ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES) {
            ChaosGpu.executor().endFrame();
        }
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
            ChaosColoredLightVolume lightVolume = coloredLightVolume;
            if (lightVolume != null && Minecraft.getInstance().level != null) {
                lightVolume.update(Minecraft.getInstance().level);
            }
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
            if (!ChaosShaderPackRendering.isShaderPackActive()) {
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
            ChaosRenderStrategy strategy = ChaosRenderStrategy.select();
            if (strategy == ChaosRenderStrategy.GPU_DRIVEN) {
                ChaosEngineBlockScene retained = new ChaosEngineBlockScene(INITIAL_INSTANCE_CAPACITY);
                scene = retained;
                created = retained;
                entityScene = new ChaosEngineEntityScene(INITIAL_INSTANCE_CAPACITY);
                LOGGER.info("ChaosEngine retained renderer initialised (strategy={}, executor={})", strategy, ChaosGpu.executor().name());
            } else {
                created = new ChaosRetainedLegacyBackend();
                LOGGER.info("ChaosEngine retained renderer initialised (strategy={}, executor={})", strategy, ChaosGpu.executor().name());
            }
            backend = created;
            retainedIndex = new ChaosRetainedWorldIndex(created);
            coloredLightVolume = new ChaosColoredLightVolume(retainedIndex);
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

