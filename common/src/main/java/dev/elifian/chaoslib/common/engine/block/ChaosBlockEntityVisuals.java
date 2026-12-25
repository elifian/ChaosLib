package dev.elifian.chaoslib.common.engine.block;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.api.render.ChaosRetainedBackend;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.config.ChaosLibRenderingOptions;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.ChaosRenderStrategy;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.Collection;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;

@ClientOnly
public final class ChaosBlockEntityVisuals {
    private static final ChaosBlockEntityVisualTable VISUALS = new ChaosBlockEntityVisualTable();
    // GL capabilities are bound to the render thread, but section meshing asks draws() from chunk builder threads.
    // Read once at registration, which runs on the render thread before any level loads.
    private static boolean multiDrawIndirect;

    private ChaosBlockEntityVisuals() {
    }

    public static <B extends BlockEntity> void register(BlockEntityType<? extends B> type, ChaosBlockEntityVisual<B> visual) {
        RenderSystem.assertOnRenderThread();
        if (visual.channelCount() > ChaosBlockEntityVisual.MAX_CHANNELS) throw new IllegalArgumentException("Block entity visual for " + type + " asks for " + visual.channelCount() + " channels");
        VISUALS.add(type, BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type).toString(), visual, ChaosLibClientConfig.rendering());
        captureCapabilities();
    }

    /**
     * Applies the master switch and the disabled type list; render thread. Returns the types whose switch flipped, for
     * {@link ChaosRetainedBlockEntityManager#switchTypes}.
     */
    public static Set<BlockEntityType<?>> configure(ChaosLibRenderingOptions rendering) {
        return VISUALS.configure(rendering);
    }

    /** Every registered type with its visual, in registration order. */
    public static Collection<ChaosBlockEntityVisualTable.Entry> registered() {
        return VISUALS.entries();
    }

    // GL capabilities are bound to the render thread, so every registry captures them while registering.
    static void captureCapabilities() {
        multiDrawIndirect = ChaosRenderStrategy.supportsMultiDrawIndirect(ChaosGpu.executor());
    }

    static @Nullable ChaosBlockEntityVisual<BlockEntity> resolve(BlockEntityType<?> type) {
        ChaosBlockEntityVisualTable.Entry entry = VISUALS.get(type);
        return entry == null ? null : entry.visual();
    }

    public static boolean hasVisual(BlockEntity blockEntity) {
        return VISUALS.get(blockEntity.getType()) != null;
    }

    // Any thread. A config switch hands the switched types over section by section
    // (ChaosRetainedBlockEntityManager.switchTypes); every other change of the answer (engine failure, pack switch,
    // resource reload) reloads the level renderer, which meshes the sections and admits the block entities again.
    public static boolean draws(BlockEntity blockEntity) {
        return draws(VISUALS.get(blockEntity.getType()), blockEntity);
    }

    /**
     * Whether the engine draws the block entity whole, leaving its usual renderer nothing, so section meshing keeps it
     * out of the section's block entity list; any thread.
     */
    public static boolean replacesRenderer(BlockEntity blockEntity) {
        ChaosBlockEntityVisualTable.Entry entry = VISUALS.get(blockEntity.getType());
        return draws(entry, blockEntity) && entry.visual().residual(blockEntity) == ChaosBlockEntityVisual.Residual.NONE;
    }

    /** The residual of the engine's live instance of the block entity, null without one; render thread. */
    public static ChaosBlockEntityVisual.@Nullable Residual liveResidual(BlockEntity blockEntity) {
        return ((ChaosBlockEntityLiveVisual) blockEntity).chaoslib$liveResidual();
    }

    /**
     * Whether the usual renderer skips a block entity its section lists; render thread, once per listed block entity
     * and frame. A list meshed before the engine took the block entity over still holds it. A list meshed after the
     * engine stopped drawing it whole holds it as well, and meeting it there hands it back: the instance draws this
     * frame and is refreshed at the next flush, before the renderer draws it, so no frame shows it twice or not at all.
     */
    public static boolean skipsRenderer(BlockEntity blockEntity) {
        ChaosBlockEntityLiveVisual live = (ChaosBlockEntityLiveVisual) blockEntity;
        if (live.chaoslib$liveResidual() != ChaosBlockEntityVisual.Residual.NONE) return false;
        if (!replacesRenderer(blockEntity)) {
            live.chaoslib$setLiveResidual(null);
            ChaosEngine.blockEntities().handBack(blockEntity);
        }
        return true;
    }

    private static boolean draws(@Nullable ChaosBlockEntityVisualTable.Entry entry, BlockEntity blockEntity) {
        return entry != null && entry.enabled() && engineDraws(blockEntity) && entry.visual().accepts(blockEntity);
    }

    /**
     * Whether the GPU-driven engine draws block entities of this level now; any thread. An Iris or Oculus pack without a
     * ChaosLib pack renderer leaves them to vanilla; its switch reloads the level renderer, which admits them again.
     */
    static boolean engineDraws(BlockEntity blockEntity) {
        return blockEntity.getLevel() == Minecraft.getInstance().level && ChaosEngine.isRunning() && ChaosRenderStrategy.select(ChaosRetainedBackend.preferred(), multiDrawIndirect) == ChaosRenderStrategy.GPU_DRIVEN && !ChaosShaderPackRendering.isForeignShaderPackActive();
    }
}
