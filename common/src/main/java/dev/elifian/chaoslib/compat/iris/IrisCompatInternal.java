package dev.elifian.chaoslib.compat.iris;

import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.gpu.render.ChaosShaderRenderPhase;
import dev.elifian.chaoslib.platform.Services;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public final class IrisCompatInternal {
    private static Boolean irisLoaded;

    private IrisCompatInternal() {
    }

    public static boolean isIrisLoaded() {
        Boolean cached = irisLoaded;
        if (cached != null) {
            return cached;
        }

//#if MC >= 1.21.1
        boolean loaded = Services.PLATFORM.isModLoaded("iris");
//#else
        //$$ boolean loaded = Services.PLATFORM.isModLoaded("iris")
                //$$ || Services.PLATFORM.isModLoaded("oculus");
//#endif
        irisLoaded = loaded;
        return loaded;
    }

    public static boolean isIrisShaderPackActive() {
        return isIrisLoaded() && IrisBridge.isShaderPackActive();
    }

    public static RenderType wrapRenderLayer(RenderType renderLayer, ChaosShaderRenderPhase phase) {
        if (!isIrisShaderPackActive()) {
            return renderLayer;
        }

        return IrisBridge.wrapRenderLayer(renderLayer, phase);
    }

    public static RenderType wrapEntityRenderLayer(RenderType renderLayer) {
        return wrapRenderLayer(renderLayer, ChaosShaderRenderPhase.ENTITIES);
    }

    public static RenderType wrapEntityRenderLayer(RenderType renderLayer, RenderType shadowRenderLayer) {
        return wrapEntityRenderLayer(isShadowPassActive() ? shadowRenderLayer : renderLayer);
    }

    public static RenderType wrapBlockEntityRenderLayer(RenderType renderLayer) {
        return wrapRenderLayer(renderLayer, ChaosShaderRenderPhase.BLOCK_ENTITIES);
    }

    public static RenderType wrapOutlineRenderLayer(RenderType renderLayer) {
        return wrapRenderLayer(renderLayer, ChaosShaderRenderPhase.OUTLINE);
    }

    public static void withPhase(ChaosShaderRenderPhase phase, Runnable action) {
        if (!isIrisShaderPackActive()) {
            action.run();
            return;
        }

        IrisBridge.withPhase(phase, action);
    }

    public static <T> T withPhase(ChaosShaderRenderPhase phase, Supplier<T> action) {
        if (!isIrisShaderPackActive()) {
            return action.get();
        }

        return IrisBridge.withPhase(phase, action);
    }

    public static void withBlockEntityContext(BlockEntity blockEntity, Runnable action) {
        if (!isIrisShaderPackActive()) {
            action.run();
            return;
        }

        IrisBridge.withBlockEntityContext(blockEntity, action);
    }

    public static int currentRenderedEntityId() {
        if (!isIrisShaderPackActive()) {
            return 0;
        }

        return IrisBridge.currentRenderedEntityId();
    }

    public static int currentRenderedBlockEntityId() {
        if (!isIrisShaderPackActive()) {
            return 0;
        }

        return IrisBridge.currentRenderedBlockEntityId();
    }

    public static int currentRenderedItemId() {
        if (!isIrisShaderPackActive()) {
            return 0;
        }

        return IrisBridge.currentRenderedItemId();
    }

    public static boolean isShadowPassActive() {
        return isIrisShaderPackActive() && IrisBridge.isShadowPassActive();
    }

    public static @Nullable ShaderInstance getShadowShader(ChaosShaderRenderPhase phase) {
        if (!isShadowPassActive()) {
            return null;
        }

//#if MC >= 1.21.1
        return ChaosIrisShaderPackProgramCompiler.getShadowShader(phase);
//#else
        //$$ return ChaosShaderPackPrograms.getShadowShader(phase);
//#endif
    }

    /** Resolves the shader pack program that hosts the ChaosLib retained engine vertex module. */
    public static @Nullable ShaderInstance getEngineShader(RenderType renderLayer) {
        if (!isIrisShaderPackActive()) {
            return null;
        }

//#if MC >= 1.21.1
        return ChaosIrisShaderPackProgramCompiler.getEngineShader(
                ChaosShaderRenderPhase.BLOCK_ENTITIES, renderLayer);
//#else
        //$$ return ChaosShaderPackPrograms.getEngineShader(
                //$$ ChaosShaderRenderPhase.BLOCK_ENTITIES, renderLayer);
//#endif
    }

    /**
     * Resolves the pack's entity program with {@code effect} woven in, or {@code null} without a pack or
     * when the pack's program cannot host it. {@code glow} selects the pack's glowing-entity program, which
     * keeps only the effect's emissive pixels.
     */
    public static @Nullable ShaderInstance getEffectShader(
            RenderType renderLayer, ChaosShaderEffect effect, boolean glow) {
        if (!isIrisShaderPackActive()) {
            return null;
        }

//#if MC >= 1.21.1
        return ChaosIrisShaderPackProgramCompiler.getEffectShader(renderLayer, effect, glow);
//#else
        //$$ return ChaosShaderPackPrograms.getEffectShader(renderLayer, effect, glow);
//#endif
    }

    /** Warms the engine-flavor block-entity programs once the shader pack pipeline is active. */
    public static void warmEngineShaders() {
        if (!isIrisShaderPackActive()) {
            return;
        }

//#if MC >= 1.21.1
        ChaosIrisShaderPackProgramCompiler.warmEngineShaders();
//#else
        //$$ ChaosShaderPackPrograms.warmEngineShaders();
//#endif
    }

    public static void withVanillaVertexFormatState(Runnable action) {
        if (!isIrisShaderPackActive()) {
            action.run();
            return;
        }

        IrisBridge.withVanillaVertexFormatState(action);
    }

    public static boolean isRenderingLevel() {
        return isIrisShaderPackActive() && IrisBridge.isRenderingLevel();
    }

    public static void unlockDepthColorState() {
        if (!isIrisShaderPackActive()) {
            return;
        }

        IrisBridge.unlockDepthColorState();
    }

    public static boolean bindDefaultFramebuffer() {
        if (!isIrisShaderPackActive() || isShadowPassActive()) {
            return false;
        }

        return IrisBridge.bindDefaultFramebuffer();
    }

    public static void restoreFramebuffer() {
        if (!isIrisShaderPackActive() || isShadowPassActive()) {
            return;
        }

        IrisBridge.restoreFramebuffer();
    }

    public static void invalidateCaches() {
        if (!isIrisLoaded()) {
            return;
        }

        IrisBridge.clearCaches();
    }
}
