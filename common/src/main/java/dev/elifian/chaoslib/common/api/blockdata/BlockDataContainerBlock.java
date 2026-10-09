package dev.elifian.chaoslib.common.api.blockdata;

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
 * Opts a plain {@code Block} into vanilla container automation without giving it a {@code BlockEntity}.
 *
 * <p>Implement this on a {@code Block} that stores its inventory in {@link BlockData} and the block is
 * immediately visible to everything that consumes a {@code Container} through a block rather than through a
 * block entity:
 * <ul>
 *     <li><b>hoppers and droppers</b> - {@code HopperBlockEntity#getContainerAt} checks
 *     {@link WorldlyContainerHolder} <i>before</i> it looks for a block entity, which is the same door
 *     {@code ComposterBlock} uses;</li>
 *     <li><b>comparators</b> - override {@code hasAnalogOutputSignal}/{@code getAnalogOutputSignal} on the
 *     block and delegate to {@link #analogOutputSignal};</li>
 *     <li><b>drops on break</b> - call {@link #dropContents} from {@code onRemove} before {@code super}, while
 *     the position still holds its data.</li>
 * </ul>
 *
 * <p>The container view is created per call, which is the vanilla pattern for block-backed containers
 * ({@code ComposterBlock#getContainer} does exactly this); {@link BlockDataContainer} keeps that cheap by
 * deferring slot loading until a slot is touched.
 */
public interface BlockDataContainerBlock extends WorldlyContainerHolder {
    /** Storage field holding this block's inventory; create it once with {@link BlockDataContainer#key}. */
    DataKey<CompoundTag> containerKey();

    /** Slot count of this block's inventory. */
    int containerSize();

    /**
     * Open/close callbacks for menus built over this block's container, or {@code null} when the block does
     * not react to being opened.
     */
    @Nullable
    default BlockDataContainer.Viewers containerViewers() {
        return null;
    }

    /** The container at {@code pos}, or {@code null} off the server where block data does not exist. */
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

    /** Spills this position's inventory into the world; call from {@code onRemove} before {@code super}. */
    default void dropContents(Level level, BlockPos pos) {
        BlockDataContainer container = containerAt(level, pos);
        if (container != null) {
            Containers.dropContents(level, pos, container);
        }
    }
}
