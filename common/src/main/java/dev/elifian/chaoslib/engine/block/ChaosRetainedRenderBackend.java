package dev.elifian.chaoslib.engine.block;

import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderContext;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public interface ChaosRetainedRenderBackend extends AutoCloseable {
    int registerDraw(
            BakedGeoModel model,
            @Nullable GeoAnimationData animationData,
            @Nullable String clipName,
            ResourceLocation texture,
            RenderType renderType,
            @Nullable ChaosShaderEffect effect,
            float boundingRadius);

    int addInstance(
            int drawSlot,
            int blockX,
            int blockY,
            int blockZ,
            float offsetX,
            float offsetY,
            float offsetZ,
            float scale,
            float phaseSeconds,
            float animationSpeed,
            int tint,
            int packedLight,
            int yawSteps,
            int[] faceLight,
            int cullMask,
            boolean triggered,
            float restingCycle,
            float effectX,
            float effectY,
            float effectZ,
            float effectW);

    void removeInstance(int drawSlot, int instanceSlot);

    void retrigger(int instanceSlot, boolean targetOpen);

    void clear();

    void render(ChaosWorldRenderContext context);

    @Override
    void close();
}
