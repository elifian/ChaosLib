package dev.elifian.chaoslib.common.compat.iris;

import dev.elifian.chaoslib.common.gpu.render.ChaosShaderRenderPhase;
//#if MC >= 1.21.1
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.layer.BlockEntityRenderStateShard;
import net.irisshaders.iris.layer.EntityRenderStateShard;
import net.irisshaders.iris.layer.GbufferPrograms;
import net.irisshaders.iris.layer.IsOutlineRenderStateShard;
import net.irisshaders.iris.layer.OuterWrappedRenderType;
import net.irisshaders.iris.pipeline.WorldRenderingPhase;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.irisshaders.iris.shadows.ShadowRenderingState;
import net.irisshaders.iris.uniforms.CapturedRenderingState;
import net.irisshaders.iris.vertices.ImmediateState;
//#endif
import net.minecraft.client.renderer.RenderType;
//#if MC >= 1.21.1
import net.minecraft.world.level.block.state.BlockState;
//#endif
import net.minecraft.world.level.block.entity.BlockEntity;

//#if MC >= 1.21.1
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
//#endif
import java.util.function.Supplier;

//#if MC >= 1.21.1
@Deprecated
final class IrisBridge {
    private static final Map<ChaosShaderRenderPhase, Map<RenderType, RenderType>> PHASED_RENDER_LAYER_CACHE =
            new EnumMap<>(ChaosShaderRenderPhase.class);
//#else
//$$ /** Entry point into the active shader pack's rendering state. */
//$$ public final class IrisBridge {
    //$$ public interface Provider {
        //$$ boolean isShaderPackActive();
//$$
        //$$ RenderType wrapRenderLayer(RenderType renderLayer, ChaosShaderRenderPhase phase);
//$$
        //$$ int currentRenderedEntityId();
//$$
        //$$ int currentRenderedBlockEntityId();
//$$
        //$$ int currentRenderedItemId();
//$$
        //$$ void withPhase(ChaosShaderRenderPhase phase, Runnable action);
//$$
        //$$ <T> T withPhase(ChaosShaderRenderPhase phase, Supplier<T> action);
//$$
        //$$ void withBlockEntityContext(BlockEntity blockEntity, Runnable action);
//$$
        //$$ boolean isShadowPassActive();
//$$
        //$$ void withVanillaVertexFormatState(Runnable action);
//$$
        //$$ boolean isRenderingLevel();
//$$
        //$$ void unlockDepthColorState();
//$$
        //$$ boolean bindDefaultFramebuffer();
//$$
        //$$ void restoreFramebuffer();
//$$
        //$$ void clearCaches();
    //$$ }
//$$
    //$$ private static volatile Provider provider;
//#endif

    private IrisBridge() {
    }

//#if MC >= 1.21.1
    static {
        PHASED_RENDER_LAYER_CACHE.put(ChaosShaderRenderPhase.ENTITIES, new ConcurrentHashMap<>());
        PHASED_RENDER_LAYER_CACHE.put(ChaosShaderRenderPhase.BLOCK_ENTITIES, new ConcurrentHashMap<>());
        PHASED_RENDER_LAYER_CACHE.put(ChaosShaderRenderPhase.OUTLINE, new ConcurrentHashMap<>());
//#else
    //$$ public static void setProvider(Provider newProvider) {
        //$$ provider = newProvider;
//#endif
    }

    static boolean isShaderPackActive() {
//#if MC >= 1.21.1
        return IrisApi.getInstance().isShaderPackInUse();
//#else
        //$$ Provider current = provider;
        //$$ return current != null && current.isShaderPackActive();
//#endif
    }

    static RenderType wrapRenderLayer(RenderType renderLayer, ChaosShaderRenderPhase phase) {
//#if MC >= 1.21.1
        if (renderLayer == null) {
            return null;
        }

        Map<RenderType, RenderType> cache = PHASED_RENDER_LAYER_CACHE.get(phase);
        if (cache == null) {
            return renderLayer;
        }

        return cache.computeIfAbsent(renderLayer, key -> wrapRenderLayerInternal(key, phase));
//#else
        //$$ Provider current = provider;
        //$$ return current == null ? renderLayer : current.wrapRenderLayer(renderLayer, phase);
//#endif
    }

    static int currentRenderedEntityId() {
//#if MC >= 1.21.1
        return CapturedRenderingState.INSTANCE.getCurrentRenderedEntity();
//#else
        //$$ Provider current = provider;
        //$$ return current == null ? -1 : current.currentRenderedEntityId();
//#endif
    }

    static int currentRenderedBlockEntityId() {
//#if MC >= 1.21.1
        return CapturedRenderingState.INSTANCE.getCurrentRenderedBlockEntity();
//#else
        //$$ Provider current = provider;
        //$$ return current == null ? -1 : current.currentRenderedBlockEntityId();
//#endif
    }

    static int currentRenderedItemId() {
//#if MC >= 1.21.1
        return CapturedRenderingState.INSTANCE.getCurrentRenderedItem();
//#else
        //$$ Provider current = provider;
        //$$ return current == null ? -1 : current.currentRenderedItemId();
//#endif
    }

    static void withPhase(ChaosShaderRenderPhase phase, Runnable action) {
//#if MC >= 1.21.1
        if (GbufferPrograms.getCurrentPhase() == mapPhase(phase)) {
//#else
        //$$ Provider current = provider;
        //$$ if (current == null) {
//#endif
            action.run();
//#if MC >= 1.21.1
            return;
        }

        beginPhase(phase);
        try {
            action.run();
        } finally {
            endPhase(phase);
//#else
        //$$ } else {
            //$$ current.withPhase(phase, action);
//#endif
        }
    }

    static <T> T withPhase(ChaosShaderRenderPhase phase, Supplier<T> action) {
//#if MC >= 1.21.1
        if (GbufferPrograms.getCurrentPhase() == mapPhase(phase)) {
            return action.get();
        }

        beginPhase(phase);
        try {
            return action.get();
        } finally {
            endPhase(phase);
        }
//#else
        //$$ Provider current = provider;
        //$$ return current == null ? action.get() : current.withPhase(phase, action);
//#endif
    }

    static void withBlockEntityContext(BlockEntity blockEntity, Runnable action) {
//#if MC >= 1.21.1
        Object2IntMap<BlockState> blockStateIds = WorldRenderingSettings.INSTANCE.getBlockStateIds();
        if (blockStateIds == null) {
//#else
        //$$ Provider current = provider;
        //$$ if (current == null) {
//#endif
            action.run();
//#if MC >= 1.21.1
            return;
        }

        CapturedRenderingState renderingState = CapturedRenderingState.INSTANCE;
        int previousBlockEntity = renderingState.getCurrentRenderedBlockEntity();
        int blockEntityId = blockStateIds.getOrDefault(blockEntity.getBlockState(), -1);
        renderingState.setCurrentBlockEntity(blockEntityId);
        try {
            action.run();
        } finally {
            renderingState.setCurrentBlockEntity(previousBlockEntity);
//#else
        //$$ } else {
            //$$ current.withBlockEntityContext(blockEntity, action);
//#endif
        }
    }

    static boolean isShadowPassActive() {
//#if MC >= 1.21.1
        return ShadowRenderingState.areShadowsCurrentlyBeingRendered();
//#else
        //$$ Provider current = provider;
        //$$ return current != null && current.isShadowPassActive();
//#endif
    }

    static void withVanillaVertexFormatState(Runnable action) {
//#if MC >= 1.21.1
        boolean previous = ImmediateState.renderWithExtendedVertexFormat;
        ImmediateState.renderWithExtendedVertexFormat = false;
        try {
//#else
        //$$ Provider current = provider;
        //$$ if (current == null) {
//#endif
            action.run();
//#if MC >= 1.21.1
        } finally {
            ImmediateState.renderWithExtendedVertexFormat = previous;
//#else
        //$$ } else {
            //$$ current.withVanillaVertexFormatState(action);
//#endif
        }
    }

    static boolean isRenderingLevel() {
//#if MC >= 1.21.1
        return ImmediateState.isRenderingLevel;
//#else
        //$$ Provider current = provider;
        //$$ return current != null && current.isRenderingLevel();
//#endif
    }

    static void unlockDepthColorState() {
//#if MC >= 1.21.1
//#else
        //$$ Provider current = provider;
        //$$ if (current != null) {
            //$$ current.unlockDepthColorState();
        //$$ }
//#endif
    }

    static boolean bindDefaultFramebuffer() {
//#if MC >= 1.21.1
        return false;
//#else
        //$$ Provider current = provider;
        //$$ if (current != null) {
            //$$ return current.bindDefaultFramebuffer();
        //$$ }
        //$$ return false;
//#endif
    }

    static void restoreFramebuffer() {
//#if MC >= 1.21.1
//#else
        //$$ Provider current = provider;
        //$$ if (current != null) {
            //$$ current.restoreFramebuffer();
        //$$ }
//#endif
    }

    static void clearCaches() {
//#if MC >= 1.21.1
        for (Map<RenderType, RenderType> cache : PHASED_RENDER_LAYER_CACHE.values()) {
            cache.clear();
//#else
        //$$ Provider current = provider;
        //$$ if (current != null) {
            //$$ current.clearCaches();
//#endif
        }
    }
//#if MC >= 1.21.1

    private static RenderType wrapRenderLayerInternal(RenderType renderLayer, ChaosShaderRenderPhase phase) {
        return switch (phase) {
            case ENTITIES -> OuterWrappedRenderType.wrapExactlyOnce(
                    "chaoslib:entities/" + renderLayer,
                    renderLayer,
                    EntityRenderStateShard.INSTANCE
            );
            case BLOCK_ENTITIES -> OuterWrappedRenderType.wrapExactlyOnce(
                    "chaoslib:block_entities/" + renderLayer,
                    renderLayer,
                    BlockEntityRenderStateShard.INSTANCE
            );
            case OUTLINE -> OuterWrappedRenderType.wrapExactlyOnce(
                    "chaoslib:outline/" + renderLayer,
                    renderLayer,
                    IsOutlineRenderStateShard.INSTANCE
            );
            default -> renderLayer;
        };
    }

    private static void beginPhase(ChaosShaderRenderPhase phase) {
        switch (phase) {
            case ENTITIES -> GbufferPrograms.beginEntities();
            case BLOCK_ENTITIES -> GbufferPrograms.beginBlockEntities();
            case OUTLINE -> GbufferPrograms.beginOutline();
            default -> GbufferPrograms.setOverridePhase(mapPhase(phase));
        }
    }

    private static void endPhase(ChaosShaderRenderPhase phase) {
        switch (phase) {
            case ENTITIES -> GbufferPrograms.endEntities();
            case BLOCK_ENTITIES -> GbufferPrograms.endBlockEntities();
            case OUTLINE -> GbufferPrograms.endOutline();
            default -> GbufferPrograms.setOverridePhase(null);
        }
    }

    private static WorldRenderingPhase mapPhase(ChaosShaderRenderPhase phase) {
        return switch (phase) {
            case ENTITIES -> WorldRenderingPhase.ENTITIES;
            case BLOCK_ENTITIES -> WorldRenderingPhase.BLOCK_ENTITIES;
            case OUTLINE -> WorldRenderingPhase.OUTLINE;
            case NONE -> WorldRenderingPhase.NONE;
        };
    }
//#endif
}
