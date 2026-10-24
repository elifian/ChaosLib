//#file-if MC < 26.3
package dev.elifian.chaoslib.common.api.iris;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.common.gpu.render.ChaosShaderRenderPhase;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Entry point for optional Iris shader-pack integration.
 *
 * @deprecated Iris support is no longer developed; ChaosLib only supports Avel from now on.
 */
@Deprecated
@ChaosApi.Since("2.2.0")
public final class IrisCompat {
    private IrisCompat() {
    }

    public static boolean isIrisLoaded() {
        return IrisCompatInternal.isIrisLoaded();
    }

    public static boolean isShaderPackActive() {
        return IrisCompatInternal.isIrisShaderPackActive();
    }

    public static boolean isShadowPassActive() {
        return IrisCompatInternal.isShadowPassActive();
    }

    /** Iris-aware copy of the layer drawn in the given phase, or the layer itself without Iris. */
    public static RenderType wrapRenderLayer(RenderType renderLayer, IrisRenderPhase phase) {
        return IrisCompatInternal.wrapRenderLayer(renderLayer, internalPhase(phase));
    }

    public static RenderType wrapEntityRenderLayer(RenderType renderLayer) {
        return IrisCompatInternal.wrapEntityRenderLayer(renderLayer);
    }

    /** Entity layer that switches to shadowRenderLayer while Iris renders its shadow map. */
    public static RenderType wrapEntityRenderLayer(RenderType renderLayer, RenderType shadowRenderLayer) {
        return IrisCompatInternal.wrapEntityRenderLayer(renderLayer, shadowRenderLayer);
    }

    public static RenderType wrapBlockEntityRenderLayer(RenderType renderLayer) {
        return IrisCompatInternal.wrapBlockEntityRenderLayer(renderLayer);
    }

    public static RenderType wrapOutlineRenderLayer(RenderType renderLayer) {
        return IrisCompatInternal.wrapOutlineRenderLayer(renderLayer);
    }

    /** Runs an immediate custom draw inside an Iris pipeline phase. */
    public static void withPhase(IrisRenderPhase phase, Runnable action) {
        IrisCompatInternal.withPhase(internalPhase(phase), action);
    }

    public static <T> T withPhase(IrisRenderPhase phase, Supplier<T> action) {
        return IrisCompatInternal.withPhase(internalPhase(phase), action);
    }

    /** Runs block-entity rendering with the Iris material id of the block entity's state. */
    public static void withBlockEntityContext(BlockEntity blockEntity, Runnable action) {
        IrisCompatInternal.withBlockEntityContext(blockEntity, action);
    }

    /** Iris material-map id of the entity being rendered, 0 without Iris. */
    public static int currentRenderedEntityId() {
        return IrisCompatInternal.currentRenderedEntityId();
    }

    /** Iris material-map id of the block entity being rendered, 0 without Iris. */
    public static int currentRenderedBlockEntityId() {
        return IrisCompatInternal.currentRenderedBlockEntityId();
    }

    /** Iris material-map id of the item being rendered, 0 without Iris. */
    public static int currentRenderedItemId() {
        return IrisCompatInternal.currentRenderedItemId();
    }

    /** Runs vertex submission with Iris extended vertex-format writes disabled. */
    public static void withVanillaVertexFormatState(Runnable action) {
        IrisCompatInternal.withVanillaVertexFormatState(action);
    }

    public static boolean isRenderingLevel() {
        return IrisCompatInternal.isRenderingLevel();
    }

    public static void unlockDepthColorState() {
        IrisCompatInternal.unlockDepthColorState();
    }

    public static boolean bindDefaultFramebuffer() {
        return IrisCompatInternal.bindDefaultFramebuffer();
    }

    public static void restoreFramebuffer() {
        IrisCompatInternal.restoreFramebuffer();
    }

    /** Clears cached Iris wrappers and compiled shader-pack delegates. */
    public static void invalidateCaches() {
        IrisCompatInternal.invalidateCaches();
    }

    static @Nullable ShaderInstance shadowShader(IrisRenderPhase phase) {
        return IrisCompatInternal.getShadowShader(internalPhase(phase));
    }

    private static ChaosShaderRenderPhase internalPhase(IrisRenderPhase phase) {
        return switch (phase) {
            case NONE -> ChaosShaderRenderPhase.NONE;
            case ENTITIES -> ChaosShaderRenderPhase.ENTITIES;
            case BLOCK_ENTITIES -> ChaosShaderRenderPhase.BLOCK_ENTITIES;
            case OUTLINE -> ChaosShaderRenderPhase.OUTLINE;
        };
    }
}
