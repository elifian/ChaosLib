package dev.elifian.chaoslib.engine.block;

import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderContext;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Storage and drawing contract shared by the retained GL 4.3 and legacy TF/CPU retained paths. */
public interface ChaosRetainedRenderBackend extends AutoCloseable {
    int registerDraw(
            BakedGeoModel model,
            @Nullable GeoAnimationData animationData,
            @Nullable String clipName,
            ResourceLocation texture,
            RenderType renderType,
            @Nullable ChaosShaderEffect effect,
            float boundingRadius);

    /**
     * @param packedLight flat vanilla packed lightmap coordinate for the block's own position; used as-is
     *                     by backends without per-face lighting, and as the fallback for non-axis-aligned
     *                     geometry on backends that support it
     * @param faceLight    six vanilla packed lightmap coordinates, one per world face
     *                     (order: +X,-X,+Y,-Y,+Z,-Z), sampled one block into each neighbour; ignored by
     *                     backends without per-face lighting support
     * @param cullMask     bit i (matching the {@code faceLight} order) set means that face is fully
     *                     hidden behind an occluding neighbour voxel and never needs to be drawn; ignored
     *                     by backends without per-face occlusion support
     * @param triggered    use event-driven, non-looping animation sampling
     * @param restingCycle initial held animation cycle in {@code [0, 1]} for a triggered instance
     */
    int addInstance(
            int drawSlot,
            int blockX,
            int blockY,
            int blockZ,
            float offsetX,
            float offsetY,
            float offsetZ,
            float phaseSeconds,
            float animationSpeed,
            int tint,
            int packedLight,
            int yawSteps,
            int[] faceLight,
            int cullMask,
            boolean triggered,
            float restingCycle);

    void removeInstance(int drawSlot, int instanceSlot);

    /** Starts or reverses an event-driven animation while preserving its current interpolated pose. */
    void retrigger(int instanceSlot, boolean targetOpen);

    void clear();

    void render(ChaosWorldRenderContext context);

    @Override
    void close();
}
