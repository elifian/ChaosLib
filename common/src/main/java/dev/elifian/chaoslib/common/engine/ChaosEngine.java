package dev.elifian.chaoslib.common.engine;

import com.mojang.logging.LogUtils;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.engine.block.ChaosColoredLightVolume;
import dev.elifian.chaoslib.common.engine.block.ChaosEngineBlockScene;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedBlockEntityManager;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedLegacyBackend;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedRenderBackend;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedWorldIndex;
import dev.elifian.chaoslib.common.engine.entity.ChaosEngineEntityScene;
import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityManager;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostState;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.slf4j.Logger;
//#if MC < 26.3
import dev.elifian.chaoslib.common.engine.entity.ChaosShaderPackEffectDraw;
//#endif
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.renderer.hook.TerrainColorLightHooks;
//#endif

/**
 * The retained renderer. The state of the level the player is in lives in the primary context; a mod that draws another
 * client level (a portal view) {@linkplain #enter enters} a secondary context for that level while it feeds and renders
 * it, and {@linkplain #exit exits} afterwards. Hooks that fire in between reach the entered context through the same static calls.
 */
@ClientOnly
public final class ChaosEngine {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int INITIAL_INSTANCE_CAPACITY = 4096;
    private static final ChaosGpuHostState HOST_STATE = new ChaosGpuHostState();
    private static final ChaosEngineContext PRIMARY = new ChaosEngineContext(false);
    private static final Map<ClientLevel, ChaosEngineContext> SECONDARY = new IdentityHashMap<>();

    private static ChaosEngineContext active = PRIMARY;

    private ChaosEngine() {
    }

    public static void register() {
        Services.RENDER_EVENTS.registerWorldRenderStageListener(ChaosEngine::onWorldRenderStage);
    }

    /** Routes every engine call to the retained state of {@code level} until {@link #exit()}; not reentrant. */
    public static void enter(ClientLevel level) {
        active = SECONDARY.computeIfAbsent(level, key -> new ChaosEngineContext(true));
    }

    public static void exit() {
        active = PRIMARY;
    }

    /** Frees the retained state of a level entered before; call on the render thread. */
    public static void release(ClientLevel level) {
        ChaosEngineContext context = SECONDARY.remove(level);
        if (context == null) return;
        if (active == context) active = PRIMARY;
        close(context);
        ChaosGpu.executor().flushDeletions();
    }

    public static @Nullable ChaosEngineBlockScene getScene() {
        return active.scene;
    }

    public static @Nullable ChaosRetainedWorldIndex getRetainedIndex() {
        return active.retainedIndex;
    }

    public static @Nullable ChaosColoredLightVolume getColoredLightVolume() {
        return active.coloredLightVolume;
    }

    public static @Nullable ChaosEngineEntityScene getEntityScene() {
        return active.entityScene;
    }

    public static @Nullable ChaosRetainedRenderBackend getBlockBackend() {
        return active.backend;
    }

    public static ChaosRetainedBlockEntityManager blockEntities() {
        return active.blockEntities;
    }

    public static boolean isSecondary() {
        return active.secondary;
    }

    public static boolean isActive() {
        return active.backend != null && ChaosEngineConfig.isEnabled();
    }

    public static void markSectionDirty(int sectionX, int sectionY, int sectionZ) {
        ChaosRetainedWorldIndex index = active.retainedIndex;
        if (index != null) index.markSectionDirty(sectionX, sectionY, sectionZ);
    }

    public static void markSectionChanged(int sectionX, int sectionY, int sectionZ) {
        ChaosRetainedWorldIndex index = active.retainedIndex;
        if (index != null) index.markSectionChanged(sectionX, sectionY, sectionZ);
    }

    public static void markBlockChanged(int blockX, int blockY, int blockZ) {
        ChaosRetainedWorldIndex index = active.retainedIndex;
        if (index != null) index.markBlockChanged(blockX, blockY, blockZ);
        ChaosColoredLightVolume lightVolume = active.coloredLightVolume;
        ClientLevel level = Minecraft.getInstance().level;
        if (lightVolume != null && level != null) {
            lightVolume.onBlockChanged(level, new BlockPos(blockX, blockY, blockZ));
        }
    }

    public static void triggerBlockAnimation(int blockX, int blockY, int blockZ, float cycle) {
        ChaosRetainedWorldIndex index = active.retainedIndex;
        if (index != null) index.triggerBlockAnimation(blockX, blockY, blockZ, cycle);
    }

    public static void predictAnimation(int blockX, int blockY, int blockZ, float activeCycle, float idleCycle, BooleanSupplier isActive) {
        ChaosRetainedWorldIndex index = active.retainedIndex;
        if (index != null) index.predictAnimation(blockX, blockY, blockZ, activeCycle, idleCycle, isActive);
    }

    public static boolean isLocalPlayerMenuOpen() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.containerMenu != player.inventoryMenu;
    }

    public static void markChunkDirty(int chunkX, int chunkZ) {
        ChaosRetainedWorldIndex index = active.retainedIndex;
        if (index != null) index.markChunkDirty(chunkX, chunkZ);
    }

    public static void invalidateAll() {
        ChaosEngineContext context = active;
        ChaosRetainedWorldIndex index = context.retainedIndex;
        if (index != null) index.clear();
        if (context.scene != null) context.scene.resetGpuAllocations();
        if (context.entityScene != null) context.entityScene.resetGpuAllocations();
        context.blockEntities.clear();
        if (!context.secondary) ChaosRetainedEntityManager.clear();
    }

    public static void shutdown() {
        active = PRIMARY;
        for (ChaosEngineContext context : new ArrayList<>(SECONDARY.values())) close(context);
        SECONDARY.clear();
        close(PRIMARY);
        PRIMARY.initializationFailed = false;
        PRIMARY.framePrepared = false;
        ChaosGpu.executor().flushDeletions();
    }

    private static void close(ChaosEngineContext context) {
        if (context.backend != null) context.backend.close();
        if (context.entityScene != null) context.entityScene.close();
        context.blockEntities.clear();
        if (!context.secondary) ChaosRetainedEntityManager.clear();
        context.backend = null;
        context.scene = null;
        context.retainedIndex = null;
        context.coloredLightVolume = null;
        context.entityScene = null;
    }

    private static void onWorldRenderStage(ChaosWorldRenderContext context) {
        ChaosEngineContext engine = active;
        boolean running = ChaosEngineConfig.isEnabled() && !engine.initializationFailed;
        switch (context.stage()) {
            case AFTER_SKY -> {
                if (engine.secondary) {
                    if (running) prepareBlockScene(engine, context);
                    return;
                }
                beginSectionTransformsFrame(context);
                if (running) prepareBlockScene(engine, context);
                propagateColoredLight();
            }
            case AFTER_ENTITIES -> {
                if (engine.secondary) return;
                flushEffectDraws();
                if (running) renderEntityScene(context);
            }
            case AFTER_BLOCK_ENTITIES -> {
                if (!engine.secondary) ChaosGpu.endFrame();
                flushEffectDraws();
                if (running) renderBlockScene(engine, context);
            }
            case AFTER_LEVEL -> endSectionTransformsFrame();
        }
    }

    private static void endSectionTransformsFrame() {
//#if MC < 26.3
        ChaosSectionTransforms.INSTANCE.endFrame();
//#endif
    }

    private static void flushEffectDraws() {
//#if MC < 26.3
        ChaosShaderPackEffectDraw.flush();
//#endif
    }

    private static void propagateColoredLight() {
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        gpu.captureHostState(HOST_STATE, ChaosGpuHostState.PIPELINE);
        try {
            ChaosGpuWorldLightVolumeStorage.propagate();
//#if MC >= 26.3
            //$$ TerrainColorLightHooks.prepare();
//#endif
        } finally {
            gpu.restoreHostState(HOST_STATE);
        }
    }

    private static void prepareBlockScene(ChaosEngineContext engine, ChaosWorldRenderContext context) {
        if (!ensureInitialized(engine) || engine.backend == null || engine.retainedIndex == null) return;
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        try {
            updateRetainedWorld(engine, context.partialTick());
            gpu.forgetHostBindings();
            gpu.captureHostState(HOST_STATE, ChaosGpuHostState.PIPELINE);
            try {
                engine.backend.prepare(context);
            } finally {
                gpu.restoreHostState(HOST_STATE);
            }
            engine.framePrepared = true;
        } catch (RuntimeException exception) {
            disableAfterFailure(engine, "ChaosEngine frame failed; disabling the retained renderer", exception);
        }
    }

    private static void renderBlockScene(ChaosEngineContext engine, ChaosWorldRenderContext context) {
        if (!ensureInitialized(engine) || engine.backend == null || engine.retainedIndex == null) return;
        try {
            if (!engine.framePrepared) updateRetainedWorld(engine, context.partialTick());
            engine.framePrepared = false;
            engine.backend.render(context);
        } catch (RuntimeException exception) {
            disableAfterFailure(engine, "ChaosEngine frame failed; disabling the retained renderer", exception);
        }
    }

    private static void updateRetainedWorld(ChaosEngineContext engine, float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        engine.retainedIndex.setLevel(level);
        engine.blockEntities.flush(engine.backend);
        engine.retainedIndex.processDirtySections(ChaosEngineConfig.getMaxSectionRefreshesPerFrame());
        engine.retainedIndex.advanceAnimatedTextures();
        if (engine.coloredLightVolume != null && level != null) engine.coloredLightVolume.update(level, partialTick);
    }

    private static void disableAfterFailure(ChaosEngineContext engine, String message, RuntimeException exception) {
        LOGGER.error(message, exception);
        engine.initializationFailed = true;
        engine.framePrepared = false;
        shutdownQuietly(engine);
    }

    private static void renderEntityScene(ChaosWorldRenderContext context) {
        ChaosEngineContext engine = active;
        if (!ensureInitialized(engine)) return;

        ChaosEngineEntityScene activeEntityScene = engine.entityScene;
        if (activeEntityScene == null) return;

        try {
            ChaosRetainedEntityManager.updateTransientPoses(activeEntityScene, context);
            if (!ChaosShaderPackRendering.isShaderPackActive() || activeEntityScene.drawsWithShaderPack()) {
                activeEntityScene.render(context);
            }
        } catch (RuntimeException exception) {
            disableAfterFailure(engine, "ChaosEngine entity frame failed; disabling the retained renderer", exception);
        }
    }

    public static void renderEntityShadow(Camera camera, Matrix4f projection, Matrix4f modelView, float partialTick, float maxDistance) {
        ChaosEngineContext engine = active;
        ChaosEngineEntityScene activeEntityScene = engine.entityScene;
        if (!ChaosEngineConfig.isEnabled() || activeEntityScene == null || !activeEntityScene.drawsWithShaderPack()) {
            return;
        }
        try {
            activeEntityScene.renderShadow(camera, projection, modelView, partialTick, maxDistance);
        } catch (RuntimeException exception) {
            disableAfterFailure(engine, "ChaosEngine entity shadow failed; disabling the retained renderer", exception);
        }
    }

    private static boolean ensureInitialized(ChaosEngineContext engine) {
        if (engine.backend != null) return true;

        try {
            ChaosRetainedRenderBackend created;
            ChaosRenderStrategy strategy = ChaosRenderStrategy.select();
            if (strategy == ChaosRenderStrategy.GPU_DRIVEN) {
                ChaosEngineBlockScene retained = new ChaosEngineBlockScene(INITIAL_INSTANCE_CAPACITY);
                engine.scene = retained;
                created = retained;
                if (!engine.secondary) engine.entityScene = new ChaosEngineEntityScene(INITIAL_INSTANCE_CAPACITY);
            } else {
                created = new ChaosRetainedLegacyBackend();
            }
            LOGGER.info("ChaosEngine retained renderer initialised (strategy={}, executor={}, secondary={})", strategy, ChaosGpu.executor().name(), engine.secondary);
            engine.backend = created;
            engine.retainedIndex = new ChaosRetainedWorldIndex(created);
            if (!engine.secondary) engine.coloredLightVolume = new ChaosColoredLightVolume(engine.retainedIndex);
            return true;
        } catch (RuntimeException exception) {
            LOGGER.error("ChaosEngine initialisation failed", exception);
            engine.initializationFailed = true;
            shutdownQuietly(engine);
            return false;
        }
    }

    private static void shutdownQuietly(ChaosEngineContext engine) {
        try {
            close(engine);
        } catch (RuntimeException exception) {
            LOGGER.warn("ChaosEngine teardown failed", exception);
        }
    }

//#if MC < 26.3
    private static void beginSectionTransformsFrame(ChaosWorldRenderContext context) {
        if (context.camera() != null) {
            ChaosSectionTransforms.INSTANCE.beginFrame(Minecraft.getInstance().level, context.viewMatrix(), context.camera().getPosition());
        }
    }
//#else
    //$$ private static void beginSectionTransformsFrame(ChaosWorldRenderContext context) {
    //$$ }
//#endif
}
