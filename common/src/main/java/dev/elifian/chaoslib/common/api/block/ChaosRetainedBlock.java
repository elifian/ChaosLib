package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Block drawn by the retained engine without a block entity, described by the {@link ChaosRetainedAppearanceProvider}
 * it implements itself; adds the look of its block item.
 */
@ChaosApi.Since("2.2.0")
@ChaosApi.Removed(name = "getInteractionParts", descriptor = "(Lnet/minecraft/world/level/block/state/BlockState;)[Ljava/lang/String;", since = "3.1.0", replacement = "ChaosHitboxProvider with ChaosHitboxBuilder.retained() and bone(...), registered through ChaosHitboxes")
@ChaosApi.Removed(name = "usesInteractionFaces", descriptor = "(Lnet/minecraft/world/level/block/state/BlockState;Ljava/lang/String;)Z", since = "3.1.0", replacement = "ChaosHitboxProvider with ChaosHitboxBuilder.retained() and bone(...), registered through ChaosHitboxes")
@ChaosApi.Removed(name = "usesAnimatedInteractionPose", descriptor = "(Lnet/minecraft/world/level/block/state/BlockState;Ljava/lang/String;)Z", since = "3.1.0", replacement = "ChaosHitboxProvider with ChaosHitboxBuilder.retained() and bone(...), registered through ChaosHitboxes")
@ChaosApi.Removed(name = "hasAnimatedCollision", descriptor = "(Lnet/minecraft/world/level/block/state/BlockState;)Z", since = "3.1.0", replacement = "ChaosHitboxProvider with ChaosHitboxBuilder.retained() and bone(...), registered through ChaosHitboxes")
@ChaosApi.Removed(name = "carriesEntity", descriptor = "(Lnet/minecraft/world/level/block/state/BlockState;Ljava/lang/String;Lnet/minecraft/world/entity/Entity;)Z", since = "3.1.0", replacement = "ChaosHitboxProvider with ChaosHitboxBuilder.retained() and bone(...), registered through ChaosHitboxes")
public interface ChaosRetainedBlock extends ChaosRetainedAppearanceProvider {
    /** Link stub for mods built against 3.0; parts come from a ChaosHitboxProvider now. */
    @Deprecated(forRemoval = true)
    String[] NO_PARTS = new String[0];

    /**
     * State the block item is drawn with in hand, inventory and item frames. Defaults to the default state facing
     * south and attached to the floor, for the properties it has.
     */
    default BlockState getItemDisplayState(ItemStack stack) {
        BlockState state = ((Block) this).defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        }
        if (state.hasProperty(BlockStateProperties.ATTACH_FACE)) {
            state = state.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);
        }
        return state;
    }
}
