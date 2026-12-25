package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.ChaosEnginePoseBank;
import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityVisuals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Draws another mod's block entities as retained GPU instances: the model is uploaded once, and moving parts are
 * placed by the {@link Draw#effect} vertex hook from per-instance channels, so a frame costs no CPU work per block
 * entity.
 *
 * Channels are floats the hook reads through channels.glsl: chaosChannel(params, i) returns value i, and
 * chaosChannelLerp(params, i) blends values i and i + 1 from the upload tick to the next, so a (previous, current)
 * pair moves smoothly between ticks. The engine calls {@link #writeChannels} when it admits the block entity and then
 * once per client tick while {@link #moving} holds, plus one tick after it turns false to settle the rest pose, and
 * uploads only when a value changed. params.x of the hook holds the channel slot; y, z and w are {@link Draw}'s.
 *
 * All methods run on the render thread. Register once during client setup.
 */
@ChaosApi.Since("3.0.0")
@ChaosApi.Experimental
public interface ChaosBlockEntityVisual<B extends BlockEntity> {
    /** Maximum {@link #channelCount}. */
    int MAX_CHANNELS = ChaosEnginePoseBank.CHANNELS_PER_SLOT;

    /**
     * Draws every block entity of this type through the engine. Call once per type on the render thread during client
     * setup, before any level loads.
     */
    static <B extends BlockEntity> void register(BlockEntityType<? extends B> type, ChaosBlockEntityVisual<B> visual) {
        ChaosBlockEntityVisuals.register(type, visual);
    }

    /**
     * Whether the engine draws this block entity now: its type has a visual that accepts it, it lives in the client
     * level, the GPU-driven renderer is running and no shader pack is active. Other renderers of the block entity skip
     * it while this holds. Safe to call from any thread.
     */
    static boolean draws(BlockEntity blockEntity) {
        return ChaosBlockEntityVisuals.draws(blockEntity);
    }

    /**
     * Asks the visual for a new {@link #draw}, for models that depend on block entity data rather than the block state
     * (a material, a cover). Safe to call from any thread; the engine redraws at its next frame.
     */
    static void redraw(BlockEntity blockEntity) {
        ChaosEngine.blockEntities().markDirty(blockEntity);
    }

    /** False leaves the block entity to its usual renderer; the answer must not change without a renderer reload. */
    boolean accepts(B blockEntity);

    /** Model and placement for the current block state; asked again when the block state or light changes. */
    Draw draw(B blockEntity);

    /** Number of floats {@link #writeChannels} fills, at most {@link #MAX_CHANNELS}; 0 for a model without moving parts. */
    default int channelCount() {
        return 0;
    }

    /** Fills the channel values for the current tick. */
    default void writeChannels(B blockEntity, float[] channels) {
    }

    /**
     * Whether the channels change this tick. Asked when the engine admits the block entity (block state, light or
     * {@link #redraw}) and each tick while it holds; a static block entity then costs nothing per tick. Visuals written
     * before 3.1.0 animate every tick, hence the default.
     */
    @ChaosApi.Since("3.1.0")
    default boolean moving(B blockEntity) {
        return true;
    }

    /**
     * The packed light the instance is drawn with on every face when the world lights its block with {@code packedLight},
     * as a mod that hands a renderer its own light does; read again when the block state or light changes. The default
     * keeps the world's light and the per face light of {@link #lightPos}.
     */
    @ChaosApi.Since("3.1.0")
    @ChaosApi.Experimental
    default int light(B blockEntity, int packedLight) {
        return packedLight;
    }

    /**
     * Block whose light the faces pointing towards face take, read again when the block state or light changes.
     * Flywheel visuals relight from their own position unless a part picks a neighbour, as Create's fan lights its
     * propeller from the block in front and its shaft from the block behind.
     */
    default BlockPos lightPos(B blockEntity, Direction face) {
        return blockEntity.getBlockPos();
    }

    /**
     * What the block entity's usual renderer still draws while the engine draws it. Asked when the section holding the
     * block entity is meshed, from a chunk builder thread, and when the engine admits it. An answer that depends on
     * data changing without a block update, as sign text, needs a block update on the client whenever it flips
     * ({@code Level.sendBlockUpdated}), which meshes the section again; otherwise return {@link Residual#VANILLA}.
     * {@link Residual#NONE} keeps the block entity out of the section's renderer list, so it costs no CPU work per frame
     * and its breaking overlay is drawn separately. {@link Residual#VANILLA} keeps that renderer running for parts the
     * model lacks (items, text, overlays), which then skips its own body when {@link #draws} holds; visuals written
     * before 3.1.0 rely on that, hence the default. The breaking crack covers the engine-drawn body only with
     * {@link Residual#NONE}; with {@link Residual#VANILLA} it covers only what the usual renderer still draws.
     */
    @ChaosApi.Since("3.1.0")
    default Residual residual(B blockEntity) {
        return Residual.VANILLA;
    }

    @ChaosApi.Since("3.1.0")
    enum Residual {
        /** The usual renderer is skipped for this block entity. */
        NONE,
        /** The usual renderer runs and leaves the body to the engine. */
        VANILLA
    }

    /**
     * @param model         geometry in blocks around the block centre; keep one instance per variant, the engine caches
     *                      uploads by identity
     * @param modelId       id for render settings such as LOD distances
     * @param texture       atlas or texture the model's UVs address
     * @param effect        vertex hook that moves the parts
     * @param boundingRadius radius around the block centre that encloses every pose, for culling
     * @param yawDegrees     turn of the model about the vertical axis through the block centre, applied after the
     *                       effect, so a hook works in the model's own frame whatever the facing
     */
    record Draw(BakedGeoModel model, ResourceLocation modelId, ResourceLocation texture, ChaosShaderEffect effect, float boundingRadius, float effectY, float effectZ, float effectW, @ChaosApi.Since("3.1.0") float yawDegrees) {
        @ChaosApi.Since("3.1.0")
        public Draw {
        }

        /** Draw facing the model's own frame. */
        public Draw(BakedGeoModel model, ResourceLocation modelId, ResourceLocation texture, ChaosShaderEffect effect, float boundingRadius, float effectY, float effectZ, float effectW) {
            this(model, modelId, texture, effect, boundingRadius, effectY, effectZ, effectW, 0.0f);
        }
    }
}
