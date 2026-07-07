package dev.elifian.chaoslib.compat.oculus;

import dev.elifian.chaoslib.gpu.render.ChaosShaderRenderPhase;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraftforge.fml.ModList;

import java.util.function.Supplier;

public final class OculusCompat {
    private static Boolean oculusLoaded;

    private OculusCompat() {
    }

    public static boolean isOculusLoaded() {
        Boolean cached = oculusLoaded;
        if (cached != null) {
            return cached;
        }

        boolean loaded = ModList.get().isLoaded("oculus");
        oculusLoaded = loaded;
        return loaded;
    }

    public static boolean isOculusShaderPackActive() {
        return isOculusLoaded() && OculusBridge.isShaderPackActive();
    }

    public static RenderLayer wrapRenderLayer(RenderLayer renderLayer, ChaosShaderRenderPhase phase) {
        if (!isOculusShaderPackActive()) {
            return renderLayer;
        }

        return OculusBridge.wrapRenderLayer(renderLayer, phase);
    }

    public static RenderLayer wrapEntityRenderLayer(RenderLayer renderLayer) {
        return wrapRenderLayer(renderLayer, ChaosShaderRenderPhase.ENTITIES);
    }

    public static RenderLayer wrapBlockEntityRenderLayer(RenderLayer renderLayer) {
        return wrapRenderLayer(renderLayer, ChaosShaderRenderPhase.BLOCK_ENTITIES);
    }

    public static RenderLayer wrapOutlineRenderLayer(RenderLayer renderLayer) {
        return wrapRenderLayer(renderLayer, ChaosShaderRenderPhase.OUTLINE);
    }

    public static void withPhase(ChaosShaderRenderPhase phase, Runnable action) {
        if (!isOculusShaderPackActive()) {
            action.run();
            return;
        }

        OculusBridge.withPhase(phase, action);
    }

    public static <T> T withPhase(ChaosShaderRenderPhase phase, Supplier<T> action) {
        if (!isOculusShaderPackActive()) {
            return action.get();
        }

        return OculusBridge.withPhase(phase, action);
    }

    public static void withBlockEntityContext(BlockEntity blockEntity, Runnable action) {
        if (!isOculusShaderPackActive()) {
            action.run();
            return;
        }

        OculusBridge.withBlockEntityContext(blockEntity, action);
    }

    public static int currentRenderedEntityId() {
        if (!isOculusShaderPackActive()) {
            return 0;
        }

        return OculusBridge.currentRenderedEntityId();
    }

    public static int currentRenderedBlockEntityId() {
        if (!isOculusShaderPackActive()) {
            return 0;
        }

        return OculusBridge.currentRenderedBlockEntityId();
    }

    public static int currentRenderedItemId() {
        if (!isOculusShaderPackActive()) {
            return 0;
        }

        return OculusBridge.currentRenderedItemId();
    }

    public static boolean isShadowPassActive() {
        return isOculusShaderPackActive() && OculusBridge.isShadowPassActive();
    }

    public static void withVanillaVertexFormatState(Runnable action) {
        if (!isOculusShaderPackActive()) {
            action.run();
            return;
        }

        OculusBridge.withVanillaVertexFormatState(action);
    }

    public static void invalidateCaches() {
        if (!isOculusLoaded()) {
            return;
        }

        OculusBridge.clearCaches();
    }
}
