//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityItemTypes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.joml.Matrix4fc;

/**
 * Draws the items a block entity shows (on a depot or belt, in a basin, in a machine's hand) as retained GPU
 * instances: item geometry is recorded from ItemRenderer once per item kind, and an instance is written only when its
 * item or transform changes, so a frame costs no CPU work per item.
 *
 * Once per client tick the engine asks {@link #collect} for the placements of every accepted block entity, matches
 * them by order with the previous tick, and blends each moved item over the tick from its previous transform to the
 * new one, as a renderer lerping with the partial tick does. Report transforms as of the current tick.
 *
 * The engine draws a stack only when ItemRenderer would draw it with plain block-atlas geometry: no enchantment glint,
 * no tint colours, no custom item renderer, no model overrides (compasses, clocks, bows), no translucent block items,
 * no emissive quads. {@link Placements#add} returns false for the rest, and the block entity's renderer keeps drawing
 * those, skipping the stacks {@link #draws(BlockEntity, ItemStack)} reports.
 *
 * All methods run on the render thread. Register once during client setup.
 */
@ChaosApi.Since("3.0.0")
@ChaosApi.Experimental
public interface ChaosBlockEntityItems<B extends BlockEntity> {
    /**
     * Draws the items of every block entity of this type through the engine. Call once per type on the render thread
     * during client setup, before any level loads; a type may also have a {@link ChaosBlockEntityVisual}.
     */
    static <B extends BlockEntity> void register(BlockEntityType<B> type, ChaosBlockEntityItems<? super B> items) {
        ChaosBlockEntityItemTypes.register(type, items);
    }

    /**
     * Whether the engine draws this block entity's items now: its type has items that accept it, it lives in the client
     * level, the GPU-driven renderer is running and no shader pack is active. Safe to call from any thread.
     */
    static boolean draws(BlockEntity blockEntity) {
        return ChaosBlockEntityItemTypes.draws(blockEntity);
    }

    /**
     * Whether the engine drew a stack of the same item and components for this block entity at the last tick, so its
     * renderer skips this one. Ignores the count: placements carry their own copies. Render thread only.
     */
    static boolean draws(BlockEntity blockEntity, ItemStack stack) {
        return ChaosEngine.blockEntities().items().draws(blockEntity, stack);
    }

    /** False leaves every item of the block entity to its renderer; the answer must not change without a renderer reload. */
    boolean accepts(B blockEntity);

    /** Adds the items to draw at the current tick; the engine calls it once per tick and when light or state changes. */
    void collect(B blockEntity, Placements placements);

    interface Placements {
        /**
         * Places one copy of the stack as {@code ItemRenderer.render(stack, context, false, poseStack, ...)} would
         * draw it with the pose stack at {@code transform}.
         *
         * @param transform pose relative to the block's lower corner, as a block entity renderer's pose stack starts;
         *                  read during the call only
         * @return false when the engine cannot draw this stack; the block entity's renderer must draw it
         */
        boolean add(ItemStack stack, ItemDisplayContext context, Matrix4fc transform);

        /**
         * Places one copy as {@link #add(ItemStack, ItemDisplayContext, Matrix4fc)} does, for items that travel along
         * the block entity: matched with the previous tick by key instead of order, so an item leaving does not make the
         * others blend from their neighbours' places, and lit by its own light instead of the block entity's.
         *
         * @param key         the same object every tick the item stays (a belt's transported stack); copies of one item share it and are added in a row
         * @param packedLight light at the item, as LevelRenderer.getLightColor packs it
         * @return false when the engine cannot draw this stack; the block entity's renderer must draw it
         */
        @ChaosApi.Since("3.1.0")
        boolean add(Object key, ItemStack stack, ItemDisplayContext context, Matrix4fc transform, int packedLight);
    }
}
