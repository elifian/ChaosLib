//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityFluidTypes;
import java.util.Objects;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionfc;

/**
 * Draws the fluid boxes a block entity shows (tank contents, a basin's fluids, pipe streams) as retained GPU
 * instances. Each box is meshed once at its largest extent and the vertex shader clamps that mesh to the part filled
 * now, so a level change rewrites a few floats instead of rebuilding geometry, and a box that holds still costs no CPU
 * work per frame.
 *
 * Once per client tick the engine asks {@link #collect} for the boxes of every accepted block entity, matches them by
 * order with the previous tick, and interpolates their bounds over the tick, as a renderer reading a LerpedFloat with
 * the partial tick does. Report bounds as of the current tick.
 *
 * Faces tile the sprite as Create's FluidRenderHelper.renderTiledFace does: split at whole blocks of the extent's
 * frame, each block showing {@link Shape#textureScale} of the sprite, UVs pulled toward the sprite centre by its shrink
 * ratio. Boxes draw with terrain lighting and no directional shading after the opaque engine geometry, alpha blended
 * with depth writes like Create's fluid render type. Shader packs keep the CPU path: {@link #draws} is false then.
 *
 * All methods run on the render thread. Register once during client setup.
 */
@ChaosApi.Since("3.1.0")
@ChaosApi.Experimental
public interface ChaosBlockEntityFluids<B extends BlockEntity> {
    /**
     * Draws the fluids of every block entity of this type through the engine. Call once per type on the render thread
     * during client setup, before any level loads; a type may also have a {@link ChaosBlockEntityVisual} and
     * {@link ChaosBlockEntityItems}.
     */
    static <B extends BlockEntity> void register(BlockEntityType<B> type, ChaosBlockEntityFluids<? super B> fluids) {
        ChaosBlockEntityFluidTypes.register(type, fluids);
    }

    /** Whether the engine draws the fluids of this block entity, so its renderer skips them; any thread. */
    static boolean draws(BlockEntity blockEntity) {
        return ChaosBlockEntityFluidTypes.draws(blockEntity);
    }

    /** Whether the engine draws this block entity's fluids. The answer must not change without a renderer reload. */
    boolean accepts(B blockEntity);

    /** Reports the boxes of the block entity as of the current tick, in the same order every tick. */
    void collect(B blockEntity, Boxes boxes);

    /** Position whose light every box takes, read again when light in its section changes. */
    default BlockPos lightPos(B blockEntity) {
        return blockEntity.getBlockPos();
    }

    /**
     * Geometry of a box, meshed once per distinct shape. A vertex of the extent is clamped to the filled bounds, moved
     * by the shift along y and by the offset, then turned by the rotation around the block centre.
     *
     * @param textureScale part of the sprite one block shows: 1 for still fluid, 0.5 for flowing as Create streams
     * @param faces        bit {@code 1 << direction.get3DDataValue()} for each face drawn
     * @param extent       largest box the fluid fills, in blocks from the block entity's corner; tiling starts at its
     *                     whole-block grid
     * @param offset       blocks the box moves after tiling, for boxes tiled in a frame other than the block's
     * @param rotation     turns by multiples of 90 degrees only; the engine rounds to the nearest such turn
     */
    record Shape(TextureAtlasSprite sprite, float textureScale, int faces, AABB extent, Vec3 offset, Quaternionfc rotation) {
        public Shape {
            Objects.requireNonNull(sprite, "sprite");
            Objects.requireNonNull(extent, "extent");
            Objects.requireNonNull(offset, "offset");
            Objects.requireNonNull(rotation, "rotation");
            if (!(textureScale > 0.0f)) throw new IllegalArgumentException("textureScale must be positive: " + textureScale);
            if (faces <= 0 || faces > 0b111111) throw new IllegalArgumentException("faces must name at least one of the six faces: " + faces);
        }
    }

    interface Boxes {
        /**
         * Adds the next box.
         *
         * @param tint       ARGB multiplied into the sprite, as Create's fluid colour
         * @param luminosity block light 0-15 the fluid emits; the box takes the brighter of it and the block light
         * @param filled     part of the shape's extent filled now, in the extent's frame; empty boxes draw nothing
         * @param shiftY     blocks the filled part moves along y, for fluid textured from the extent's top while its
         *                   surface sinks, as Create's tanks translate the box down
         */
        void add(Shape shape, int tint, int luminosity, AABB filled, float shiftY);
    }
}
