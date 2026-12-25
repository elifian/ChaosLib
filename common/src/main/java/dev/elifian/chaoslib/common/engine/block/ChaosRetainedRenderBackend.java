package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;

public interface ChaosRetainedRenderBackend extends AutoCloseable {
    /** {@link #acquireChannels} result of a backend that cannot move parts on the GPU. */
    int NO_CHANNELS = -1;

    /**
     * @param blockEntityBlock block whose block entity the draw shows, which shader packs read material ids from; null
     *                         for anything else
     */
    int registerDraw(BakedGeoModel model, @Nullable GeoAnimationData animationData, @Nullable String clipName, ResourceLocation texture, RenderType renderType, @Nullable ChaosShaderEffect effect, float boundingRadius, ResourceLocation modelId, Matrix4fc root, @Nullable Block blockEntityBlock);

    int addInstance(int drawSlot, int blockX, int blockY, int blockZ, float offsetX, float offsetY, float offsetZ, float scale, float phaseSeconds, float animationSpeed, int tint, int packedLight, float yawDegrees, int[] faceLight, int cullMask, boolean triggered, float restingCycle, float effectX, float effectY, float effectZ, float effectW);

    void removeInstance(int drawSlot, int instanceSlot);

    /** Replaces the light an {@link #addInstance} instance was added with. */
    void relight(int instanceSlot, int packedLight, int[] faceLight);

    void retrigger(int instanceSlot, float targetCycle);
    float animationCycle(int instanceSlot);

    /** Channel slot whose index goes to the effect as parameter x, or {@link #NO_CHANNELS}. */
    int acquireChannels();

    /** Uploads the values channels.glsl reads for this slot, stamped with the render tick they belong to. */
    void writeChannels(int slot, float stamp, float[] values);

    void releaseChannels(int slot);

    /**
     * A draw whose instances bring their own poses, see {@link #addPosedInstance} and {@link #addBonedInstance}; every
     * bone moves. Only the GPU-driven backend supports posed draws.
     *
     * @param blockEntityBlock block whose block entity the draw shows, null for anything else
     */
    int registerPosedDraw(BakedGeoModel model, ResourceLocation texture, RenderType renderType, @Nullable ChaosShaderEffect effect, ResourceLocation modelId, @Nullable Block blockEntityBlock);

    /** Consecutive pose matrices; free them with {@link #releasePoses} and the same count. */
    int acquirePoses(int count);

    /** Sets matrix index of a pose run: model space to the block, relative to the block centre. */
    void writePose(int poses, int index, Matrix4fc pose);

    void releasePoses(int poses, int count);

    /**
     * Instance of a one-bone posed draw placed by a run of two poses, buckets 0 and 1, showing bucket 0, lit by
     * packedLight on every face.
     */
    int addPosedInstance(int drawSlot, int blockX, int blockY, int blockZ, int posePair, float boundingRadius, int packedLight);

    /**
     * Instance of a posed draw whose bone i takes matrix poses + i, turned by yawDegrees about the block centre and lit
     * per face like {@link #addInstance}. Rewrite its poses at will; draws sharing the run move together.
     */
    int addBonedInstance(int drawSlot, int blockX, int blockY, int blockZ, int poses, float yawDegrees, float boundingRadius, int packedLight, int[] faceLight);

    /**
     * Moves a posed instance over one tick from the pose it shows now to bucket's pose; rewrite the other bucket only
     * after the move ends.
     */
    void blendPosedInstance(int instanceSlot, int bucket, float boundingRadius);

    void clear();

    void prepare(ChaosWorldRenderContext context);

    void render(ChaosWorldRenderContext context);

    /**
     * Draws the draws whose effect is {@link ChaosShaderEffect#outline}, once per {@link #prepare}: before the game
     * post-processes its entity outline target where it has one in the world pass, after the game's solid and translucent
     * passes on 26.3.
     */
    void renderOutlines(ChaosWorldRenderContext context);

    @Override
    void close();
}
