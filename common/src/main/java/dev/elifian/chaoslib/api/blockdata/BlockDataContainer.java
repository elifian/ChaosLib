package dev.elifian.chaoslib.api.blockdata;

import dev.elifian.chaoslib.api.blockdata.network.BlockNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import org.jetbrains.annotations.Nullable;

/**
 * A full-fidelity vanilla {@link net.minecraft.world.Container} view over one position's {@link BlockData},
 * for blocks that have no {@code BlockEntity}.
 *
 * <p>This is the bridge every vanilla and third-party consumer already knows how to talk to: hoppers and
 * droppers ({@code HopperBlockEntity#getContainerAt} reaches it through {@link BlockDataContainerBlock}),
 * comparators ({@code AbstractContainerMenu#getRedstoneSignalFromContainer}), {@code Containers#dropContents},
 * and any menu built over a {@code Container}. Items keep their full NBT/components because they are stored
 * through vanilla's own {@link ContainerHelper} serialization, not as an item-id/count pair.
 *
 * <p>Cost model: constructing a view allocates the view and nothing else - the slot array is only materialised
 * on the first read or write, so the common "hopper polls a position every tick and finds nothing to do" path
 * never touches storage beyond a section lookup. Mutations write the whole slot list back through one
 * {@link BlockData#set} and notify comparators, mirroring what {@code BlockEntity#setChanged} does for vanilla
 * containers.
 */
public final class BlockDataContainer implements WorldlyContainer {
    /**
     * Open/close callbacks for one container, replacing what vanilla keeps in {@code ContainerOpenersCounter}
     * inside a block entity. A block that reacts to being opened (lid animation, sound, {@code OPEN} state)
     * implements this; a purely automated storage block does not need it.
     */
    public interface Viewers {
        void opened(ServerLevel level, BlockPos pos, Player player);

        void closed(ServerLevel level, BlockPos pos, Player player);
    }

    private final ServerLevel level;
    private final BlockPos pos;
    private final DataKey<CompoundTag> key;
    private final int size;
    private final Block owner;
    @Nullable
    private final Viewers viewers;

    @Nullable
    private NonNullList<ItemStack> items;
    @Nullable
    private int[] allSlots;

    private BlockDataContainer(
            ServerLevel level, BlockPos pos, DataKey<CompoundTag> key, int size, @Nullable Viewers viewers
    ) {
        this.level = level;
        this.pos = pos.immutable();
        this.key = key;
        this.size = size;
        this.viewers = viewers;
        this.owner = level.getBlockState(this.pos).getBlock();
    }

    /**
     * Registers the storage field backing one kind of container. Call once from a {@code static final} field:
     * the id is what ties persisted bytes back to this key on load.
     */
    public static DataKey<CompoundTag> key(ResourceLocation id) {
        return DataKey.sparse(id, CompoundTag.CODEC, new CompoundTag());
    }

    /** An on-demand container view; allocates no slot storage until a slot is actually touched. */
    public static BlockDataContainer of(ServerLevel level, BlockPos pos, DataKey<CompoundTag> key, int size) {
        return new BlockDataContainer(level, pos, key, size, null);
    }

    /** As {@link #of}, additionally reporting menu open/close to {@code viewers}. */
    public static BlockDataContainer of(
            ServerLevel level, BlockPos pos, DataKey<CompoundTag> key, int size, @Nullable Viewers viewers
    ) {
        return new BlockDataContainer(level, pos, key, size, viewers);
    }

    @Override
    public void startOpen(Player player) {
        if (viewers != null) {
            viewers.opened(level, pos, player);
        }
    }

    @Override
    public void stopOpen(Player player) {
        if (viewers != null) {
            viewers.closed(level, pos, player);
        }
    }

    private NonNullList<ItemStack> items() {
        NonNullList<ItemStack> loaded = items;
        if (loaded == null) {
            loaded = NonNullList.withSize(size, ItemStack.EMPTY);
            CompoundTag tag = BlockData.get(level, pos).get(key);
            if (!tag.isEmpty()) {
                //#if MC >= 1.21.1
                ContainerHelper.loadAllItems(tag, loaded, level.registryAccess());
                //#else
                //$$ ContainerHelper.loadAllItems(tag, loaded);
                //#endif
            }
            items = loaded;
        }
        return loaded;
    }

    private void writeBack() {
        NonNullList<ItemStack> loaded = items();
        BlockData data = BlockData.get(level, pos);
        if (isEmpty()) {
            data.remove(key);
        } else {
            CompoundTag tag = new CompoundTag();
            //#if MC >= 1.21.1
            ContainerHelper.saveAllItems(tag, loaded, level.registryAccess());
            //#else
            //$$ ContainerHelper.saveAllItems(tag, loaded);
            //#endif
            data.set(key, tag);
        }
        // Vanilla containers get this from BlockEntity#setChanged; a block-data mutation changes no BlockState,
        // so nothing else would ever wake an attached comparator.
        level.updateNeighbourForOutputSignal(pos, owner);
        BlockDataTickingBlock.wake(level, pos);
        BlockNetworks.of(level).wakeAround(pos);
    }

    @Override
    public int getContainerSize() {
        return size;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items()) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < size ? items().get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(items(), slot, amount);
        if (!removed.isEmpty()) {
            writeBack();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack removed = ContainerHelper.takeItem(items(), slot);
        if (!removed.isEmpty()) {
            writeBack();
        }
        return removed;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= size) {
            return;
        }
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        items().set(slot, stack);
        writeBack();
    }

    @Override
    public void setChanged() {
        writeBack();
    }

    @Override
    public boolean stillValid(Player player) {
        return level.getBlockState(pos).is(owner)
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void clearContent() {
        items().clear();
        items = NonNullList.withSize(size, ItemStack.EMPTY);
        BlockData.get(level, pos).remove(key);
        level.updateNeighbourForOutputSignal(pos, owner);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        int[] slots = allSlots;
        if (slots == null) {
            slots = new int[size];
            for (int i = 0; i < size; i++) {
                slots[i] = i;
            }
            allSlots = slots;
        }
        return slots;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return canPlaceItem(index, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return true;
    }
}
