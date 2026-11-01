package dev.elifian.chaoslib.common.compat.shaderpack;

import dev.elifian.chaoslib.common.api.render.ChaosSecondaryRegion;
import dev.elifian.chaoslib.common.api.render.ChaosSecondaryRegionOverlay;
import dev.elifian.chaoslib.common.api.render.ChaosSecondaryRegionPass;
import dev.elifian.chaoslib.common.api.render.ChaosShaderPackRenderer;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jetbrains.annotations.Nullable;
//#if MC < 26.3
import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuHostGlobals;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlInterop;
import dev.elifian.chaoslib.common.gpu.render.ChaosViewRotation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
//#endif

public final class ChaosShaderPackRendering {
    private static final CopyOnWriteArrayList<ChaosSecondaryRegionPass> SECONDARY_REGION_PASSES = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<ChaosSecondaryRegionOverlay> SECONDARY_REGION_OVERLAYS = new CopyOnWriteArrayList<>();

    private static volatile @Nullable ChaosShaderPackRenderer renderer;

    private ChaosShaderPackRendering() {
    }

    public static void register(ChaosShaderPackRenderer replacement) {
        renderer = Objects.requireNonNull(replacement, "renderer");
    }

    public static @Nullable ChaosShaderPackRenderer activeRenderer() {
        ChaosShaderPackRenderer current = renderer;
        return current != null && current.isActive() ? current : null;
    }

    public static boolean isShaderPackActive() {
//#if MC >= 26.3
        //$$ return activeRenderer() != null;
//#else
        return IrisCompatInternal.isIrisShaderPackActive() || activeRenderer() != null;
//#endif
    }

    public static boolean isShaderPackLoaded() {
        ChaosShaderPackRenderer current = renderer;
        return current != null && current.isLoaded();
    }

    public static boolean isSecondaryWorldSupported() {
        ChaosShaderPackRenderer current = renderer;
        return current == null || !current.isLoaded() || current.supportsSecondaryWorld();
    }

    public static void registerSecondaryRegionPass(ChaosSecondaryRegionPass pass) {
        SECONDARY_REGION_PASSES.addIfAbsent(Objects.requireNonNull(pass, "pass"));
    }

    public static void unregisterSecondaryRegionPass(ChaosSecondaryRegionPass pass) {
        SECONDARY_REGION_PASSES.remove(pass);
    }

    public static void renderSecondaryRegionPasses(float partialTick) {
        for (ChaosSecondaryRegionPass pass : SECONDARY_REGION_PASSES) pass.render(partialTick);
    }

    public static void registerSecondaryRegionOverlay(ChaosSecondaryRegionOverlay overlay) {
        SECONDARY_REGION_OVERLAYS.addIfAbsent(Objects.requireNonNull(overlay, "overlay"));
    }

    public static void unregisterSecondaryRegionOverlay(ChaosSecondaryRegionOverlay overlay) {
        SECONDARY_REGION_OVERLAYS.remove(overlay);
    }

    public static void drawSecondaryRegionOverlays() {
        for (ChaosSecondaryRegionOverlay overlay : SECONDARY_REGION_OVERLAYS) overlay.draw();
    }

    public static boolean enterSecondaryRegion(ChaosSecondaryRegion region) {
        ChaosShaderPackRenderer current = renderer;
        return current != null && current.isLoaded() && current.enterSecondaryRegion(region);
    }

    public static void exitSecondaryRegion() {
        ChaosShaderPackRenderer current = renderer;
        if (current != null && current.isLoaded()) current.exitSecondaryRegion();
    }

    public static boolean isRenderingShadow() {
        ChaosShaderPackRenderer current = activeRenderer();
//#if MC >= 26.3
        //$$ return current != null && current.isRenderingShadow();
//#else
        return current != null ? current.isRenderingShadow() : IrisCompatInternal.isShadowPassActive();
//#endif
    }

//#if MC < 26.3
    private static final Matrix4f TEXTURE_MATRIX_SCRATCH = new Matrix4f();

    public static void writeVanillaUniforms(ShaderInstance shader, Matrix4f projectionMatrix, Matrix4f modelViewMatrix) {
        ChaosGpuHostGlobals host = ChaosGpu.executor().hostGlobals();
        for (int unit = 0; unit < ChaosGpuLayout.HOST_SAMPLER_COUNT; unit++) {
            shader.setSampler("Sampler" + unit, ChaosGlInterop.id(host.shaderTexture(unit)));
        }
        if (shader.MODEL_VIEW_MATRIX != null) shader.MODEL_VIEW_MATRIX.set(modelViewMatrix);
        if (shader.PROJECTION_MATRIX != null) shader.PROJECTION_MATRIX.set(projectionMatrix);
        ChaosViewRotation.apply(shader);
        if (shader.TEXTURE_MATRIX != null) shader.TEXTURE_MATRIX.set(TEXTURE_MATRIX_SCRATCH.set(host.textureMatrix()));
        if (shader.COLOR_MODULATOR != null) {
            float[] color = host.shaderColor();
            shader.COLOR_MODULATOR.set(color[0], color[1], color[2], color[3]);
        }
        RenderSystem.setupShaderLights(shader);
        if (shader.FOG_START != null) shader.FOG_START.set(host.fogStart());
        if (shader.FOG_END != null) shader.FOG_END.set(host.fogEnd());
        if (shader.FOG_COLOR != null) shader.FOG_COLOR.set(host.fogColor());
        if (shader.FOG_SHAPE != null) shader.FOG_SHAPE.set(host.fogShape());
        if (shader.SCREEN_SIZE != null) {
            Minecraft client = Minecraft.getInstance();
            shader.SCREEN_SIZE.set(client.getWindow().getWidth(), client.getWindow().getHeight());
        }
        if (shader.GAME_TIME != null) shader.GAME_TIME.set(host.gameTime());
        if (shader.LINE_WIDTH != null) shader.LINE_WIDTH.set(host.lineWidth());
        if (shader.CHUNK_OFFSET != null) shader.CHUNK_OFFSET.set(0.0f, 0.0f, 0.0f);
    }
//#endif
}
