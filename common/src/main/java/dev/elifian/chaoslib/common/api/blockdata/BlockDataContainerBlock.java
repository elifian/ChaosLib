package dev.elifian.chaoslib.common.api.blockdata;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

/**
 * Vanilla container automation for a block without a block entity, its inventory stored in {@link BlockData}.
 * Hoppers and droppers find it through {@link WorldlyContainerHolder} before looking for a block entity, as with
 * the composter. For comparators, delegate getAnalogOutputSignal to {@link #analogOutputSignal}; for drops, call
 * {@link #dropContents} from onRemove before super, while the position still holds its data.
 */
@ChaosApi.Since("2.2.0")
public interface BlockDataContainerBlock extends WorldlyContainerHolder {
    /** Storage field holding this block's inventory; create it once with {@link BlockDataContainer#key}. */
    DataKey<CompoundTag> containerKey();

    int containerSize();

    /** Open/close callbacks of menus over this container, null when the block does not react to opening. */
    @Nullable
    default BlockDataContainer.Viewers containerViewers() {
        return null;
    }

    /** Container at the position, null off the server, where block data does not exist. */
    default BlockDataContainer containerAt(LevelAccessor level, BlockPos pos) {
        return level instanceof ServerLevel serverLevel
                ? BlockDataContainer.of(serverLevel, pos, containerKey(), containerSize(), containerViewers())
                : null;
    }

    @Override
    default WorldlyContainer getContainer(BlockState state, LevelAccessor level, BlockPos pos) {
        return containerAt(level, pos);
    }

    /** Comparator output for this position, using vanilla's container fullness formula. */
    default int analogOutputSignal(Level level, BlockPos pos) {
        BlockDataContainer container = containerAt(level, pos);
        return container == null ? 0 : AbstractContainerMenu.getRedstoneSignalFromContainer(container);
    }

    /** Spills the inventory into the world; call from onRemove before super. */
    default void dropContents(Level level, BlockPos pos) {
        BlockDataContainer container = containerAt(level, pos);
        if (container != null) {
            Containers.dropContents(level, pos, container);
        }
    }
}
