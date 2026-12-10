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
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostState;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.ClientServices;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.slf4j.Logger;
//#if MC < 26.3
import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityCracks;
import dev.elifian.chaoslib.common.engine.entity.ChaosShaderPackEffectDraw;
//#endif
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.renderer.hook.TerrainColorLightHooks;
//#endif

@ClientOnly
public final class ChaosEngine {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String FRAME_FAILED = "ChaosEngine frame failed; disabling the retained renderer";
    private static final int INITIAL_INSTANCE_CAPACITY = 4096;
    private static final ChaosGpuHostState HOST_STATE = new ChaosGpuHostState();
    private static final ChaosEngineContext PRIMARY = new ChaosEngineContext(false);
    private static final Map<ClientLevel, ChaosEngineContext> SECONDARY = new IdentityHashMap<>();

    private static ChaosEngineContext active = PRIMARY;

    private ChaosEngine() {
    }

    public static void register() {
        ClientServices.RENDER_EVENTS.registerWorldRenderStageListener(ChaosEngine::onWorldRenderStage);
    }

    public static void enter(ClientLevel level) {
        active = SECONDARY.computeIfAbsent(level, key -> new ChaosEngineContext(true));
    }

    public static void exit() {
        active = PRIMARY;
    }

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

    /** The client level's retained renderer is enabled and has not failed; any thread. */
    public static boolean isRunning() {
        return ChaosEngineConfig.isEnabled() && !PRIMARY.initializationFailed;
    }

    public static void markSectionDirty(int sectionX, int sectionY, int sectionZ) {
        ChaosRetainedWorldIndex index = active.retainedIndex;
        if (index != null) index.markSectionDirty(sectionX, sectionY, sectionZ);
        active.blockEntities.markSectionDirty(sectionX, sectionY, sectionZ);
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

    /** Drops everything that belongs to the level the player left, the light volume and its GPU memory included; render thread. */
    public static void leaveLevel() {
        invalidateAll();
        active.blockEntities.forgetLevel();
        if (active.retainedIndex != null) active.retainedIndex.setLevel(null);
        if (active.coloredLightVolume != null) active.coloredLightVolume.forgetLevel();
        ChaosGpuWorldLightVolumeStorage.invalidateAll();
//#if MC < 26.3
        ChaosSectionTransforms.INSTANCE.follow(null);
//#endif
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
//#if MC < 26.3
                if (running) renderBlockOutlines(engine, context);
//#endif
                if (engine.secondary) return;
                flushEffectDraws();
                if (running) renderEntityScene(context);
            }
            case AFTER_BLOCK_ENTITIES -> {
                if (!engine.secondary) ChaosGpu.endFrame();
                flushEffectDraws();
                if (running) renderBlockScene(engine, context);
//#if MC < 26.3
                if (!engine.secondary) ChaosBlockEntityCracks.render(context);
//#endif
            }
            case AFTER_LEVEL -> {
//#if MC >= 26.3
                //$$ if (running) renderBlockOutlines(engine, context);
//#endif
                endSectionTransformsFrame();
            }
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
            // Prepared here, under the captured pipeline: done lazily inside Sodium's chunk setupState, the volume's compute pass stayed bound for the terrain draw.
//#if MC >= 26.3
            //$$ TerrainColorLightHooks.prepare();
//#else
            ChaosGpuWorldLightVolumeStorage.ensureColorVolumeReady();
//#endif
        } finally {
            gpu.restoreHostState(HOST_STATE);
        }
    }

    private static void prepareBlockScene(ChaosEngineContext engine, ChaosWorldRenderContext context) {
        followForeignShaderPack(engine);
        if (!ensureInitialized(engine) || engine.backend == null || engine.retainedIndex == null) return;
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        guarded(engine, FRAME_FAILED, () -> {
            updateRetainedWorld(engine, context);
            gpu.forgetHostBindings();
            gpu.captureHostState(HOST_STATE, ChaosGpuHostState.PIPELINE);
            try {
                engine.backend.prepare(context);
            } finally {
                gpu.restoreHostState(HOST_STATE);
            }
            engine.framePrepared = true;
        });
    }

    // The GPU-driven block scene draws into targets an Iris or Oculus pack never reads, so such a pack gets the legacy block backend, whose draws go through the pack's programs; switching the pack builds the engine again.
    private static void followForeignShaderPack(ChaosEngineContext engine) {
        if (engine.backend == null || engine.foreignShaderPack == ChaosShaderPackRendering.isForeignShaderPackActive()) return;
        close(engine);
        handBack();
    }

    private static void renderBlockScene(ChaosEngineContext engine, ChaosWorldRenderContext context) {
        if (!ensureInitialized(engine) || engine.backend == null || engine.retainedIndex == null) return;
        guarded(engine, FRAME_FAILED, () -> {
            if (!engine.framePrepared) updateRetainedWorld(engine, context);
            engine.framePrepared = false;
            engine.backend.render(context);
        });
    }

    // Outline draws write no depth. On 1.20.1 and 1.21.1 the game post-processes its outline target before the block entities stage, so they go before the block entity loop; on 26.3 every stage but the last runs before the solid pass, whose terrain would cover them.
    private static void renderBlockOutlines(ChaosEngineContext engine, ChaosWorldRenderContext context) {
        if (!ensureInitialized(engine) || engine.backend == null) return;
        guarded(engine, FRAME_FAILED, () -> engine.backend.renderOutlines(context));
    }

    private static void updateRetainedWorld(ChaosEngineContext engine, ChaosWorldRenderContext context) {
        ClientLevel level = Minecraft.getInstance().level;
        engine.retainedIndex.setLevel(level);
        engine.blockEntities.flush(engine.backend, context);
        engine.retainedIndex.processDirtySections(ChaosEngineConfig.getMaxSectionRefreshesPerFrame());
        engine.retainedIndex.advanceAnimatedTextures();
        if (engine.coloredLightVolume != null && level != null) engine.coloredLightVolume.update(level);
    }

    private static void guarded(ChaosEngineContext engine, String message, Runnable frame) {
        try {
            frame.run();
        } catch (RuntimeException exception) {
            LOGGER.error(message, exception);
            engine.initializationFailed = true;
            engine.framePrepared = false;
            shutdownQuietly(engine);
            handBack();
        }
    }

    /** Reloads the level renderer after a failure, so the renderers ChaosLib took block entities from ask again. */
    public static void handBack() {
        Minecraft client = Minecraft.getInstance();
//#if MC >= 26.3
        //$$ client.schedule(client.levelExtractor::allChanged);
//#else
        client.tell(client.levelRenderer::allChanged);
//#endif
    }

    private static void renderEntityScene(ChaosWorldRenderContext context) {
        ChaosEngineContext engine = active;
        if (!ensureInitialized(engine)) return;

        ChaosEngineEntityScene activeEntityScene = engine.entityScene;
        if (activeEntityScene == null) return;

        guarded(engine, "ChaosEngine entity frame failed; disabling the retained renderer", () -> {
            ChaosRetainedEntityManager.updateTransientPoses(activeEntityScene, context);
            if (!ChaosShaderPackRendering.isShaderPackActive() || activeEntityScene.drawsWithShaderPack()) {
                activeEntityScene.render(context);
            }
        });
    }

    public static void renderEntityShadow(Camera camera, Matrix4f projection, Matrix4f modelView, float partialTick, float maxDistance) {
        ChaosEngineContext engine = active;
        ChaosEngineEntityScene activeEntityScene = engine.entityScene;
        if (!ChaosEngineConfig.isEnabled() || activeEntityScene == null || !activeEntityScene.drawsWithShaderPack()) {
            return;
        }
        guarded(engine, "ChaosEngine entity shadow failed; disabling the retained renderer", () -> activeEntityScene.renderShadow(camera, projection, modelView, partialTick, maxDistance));
    }

    /**
     * Draws the retained block entity instances into the shader pack's shadow target; the host's own shadow walk skips
     * the block entities ChaosBlockEntityVisuals.replacesRenderer reports.
     */
    public static void renderBlockShadow(Camera camera, Matrix4f projection, Matrix4f modelView, float partialTick, float maxDistance) {
        ChaosEngineContext engine = active;
        ChaosEngineBlockScene activeScene = engine.scene;
        if (!ChaosEngineConfig.isEnabled() || activeScene == null || !activeScene.drawsWithShaderPack()) return;
        guarded(engine, "ChaosEngine block shadow failed; disabling the retained renderer", () -> activeScene.renderShadow(camera, projection, modelView, partialTick, maxDistance));
    }

    private static void logCapabilities() {
        ChaosGpuExecutor executor = ChaosGpu.executor();
        LOGGER.info("ChaosEngine gpu: renderer={} multiDrawIndirect={} compute={} shaderStorage={} bufferClear={} textureBuffer={}", executor.renderer(), executor.supports(ChaosGpuFeature.MULTI_DRAW_INDIRECT), executor.supports(ChaosGpuFeature.COMPUTE), executor.supports(ChaosGpuFeature.SHADER_STORAGE), executor.supports(ChaosGpuFeature.BUFFER_CLEAR), executor.supports(ChaosGpuFeature.TEXTURE_BUFFER));
    }

    private static boolean ensureInitialized(ChaosEngineContext engine) {
        if (engine.backend != null) return true;

        try {
            ChaosRetainedRenderBackend created;
            engine.foreignShaderPack = ChaosShaderPackRendering.isForeignShaderPackActive();
            ChaosRenderStrategy strategy = ChaosRenderStrategy.select();
            if (strategy == ChaosRenderStrategy.GPU_DRIVEN && !engine.foreignShaderPack) {
                ChaosEngineBlockScene retained = new ChaosEngineBlockScene(INITIAL_INSTANCE_CAPACITY);
                engine.scene = retained;
                created = retained;
            } else {
                created = new ChaosRetainedLegacyBackend();
            }
            // Under a foreign pack the entity scene only poses; its entities are drawn by renderImmediate.
            if (strategy == ChaosRenderStrategy.GPU_DRIVEN && !engine.secondary) engine.entityScene = new ChaosEngineEntityScene(INITIAL_INSTANCE_CAPACITY);
            LOGGER.info("ChaosEngine retained renderer initialised (strategy={}, foreignShaderPack={}, executor={}, secondary={})", strategy, engine.foreignShaderPack, ChaosGpu.executor().name(), engine.secondary);
            logCapabilities();
            engine.backend = created;
            engine.retainedIndex = new ChaosRetainedWorldIndex(created);
            if (!engine.secondary) engine.coloredLightVolume = new ChaosColoredLightVolume(engine.retainedIndex);
            return true;
        } catch (RuntimeException exception) {
            LOGGER.error("ChaosEngine initialisation failed", exception);
            engine.initializationFailed = true;
            shutdownQuietly(engine);
            handBack();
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

    /** Draws the retained blocks of the legacy backend into the shadow pass of an Iris or Oculus pack, which flushes bufferSource. */
    public static void renderForeignBlockShadow(MultiBufferSource bufferSource, Camera camera, Matrix4f shadowView, Matrix4f shadowProjection, float partialTick) {
        ChaosEngineContext engine = active;
        if (!ChaosEngineConfig.isEnabled() || engine.initializationFailed || !engine.foreignShaderPack || !(engine.backend instanceof ChaosRetainedLegacyBackend legacy)) return;
        guarded(engine, FRAME_FAILED, () -> legacy.drawShadow(bufferSource, camera, shadowView, shadowProjection, partialTick));
    }
//#else
    //$$ private static void beginSectionTransformsFrame(ChaosWorldRenderContext context) {
    //$$ }
//$$
    //$$ /** The legacy backend's CPU-posed instances while the dynamic Geo shader cannot draw, as level features. */
    //$$ public static void submitBlockScene(ChaosWorldRenderContext context, MultiBufferSource collector) {
        //$$ ChaosEngineContext engine = active;
        //$$ if (!ChaosEngineConfig.isEnabled() || engine.initializationFailed || !(engine.backend instanceof ChaosRetainedLegacyBackend legacy)) return;
        //$$ guarded(engine, FRAME_FAILED, () -> legacy.submit(context, collector));
    //$$ }
//#endif
}
