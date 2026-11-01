package dev.elifian.chaoslib.common.api.blockdata;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.blockdata.network.BlockNetworks;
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
//#if MC >= 26.3
//$$ import net.minecraft.util.ProblemReporter;
//$$ import net.minecraft.world.entity.ContainerUser;
//$$ import net.minecraft.world.level.storage.TagValueInput;
//$$ import net.minecraft.world.level.storage.TagValueOutput;
//#endif

/**
 * Vanilla container view over one position's {@link BlockData}, for hoppers, comparators, drops and menus of blocks
 * without a block entity. Items keep their full components through {@link ContainerHelper} serialization. Slots
 * load on first access, so a hopper polling an empty position costs a section lookup; each change writes the slot
 * list back with one {@link BlockData#set} and notifies comparators.
 */
@ChaosApi.Since("2.2.0")
public final class BlockDataContainer implements WorldlyContainer {
    /**
     * Open/close callbacks that replace the openers counter of a vanilla block entity, for blocks that animate,
     * play sounds or change state when opened.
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
    private CompoundTag loadedFrom;
    @Nullable
    private int[] allSlots;

    private BlockDataContainer(ServerLevel level, BlockPos pos, DataKey<CompoundTag> key, int size, @Nullable Viewers viewers) {
        this.level = level;
        this.pos = pos.immutable();
        this.key = key;
        this.size = size;
        this.viewers = viewers;
        this.owner = level.getBlockState(this.pos).getBlock();
    }

    /** Storage field of one kind of container. Create it once in a constant: the id maps saved data back to it. */
    public static DataKey<CompoundTag> key(ResourceLocation id) {
        return DataKey.sparse(id, CompoundTag.CODEC, new CompoundTag());
    }

    public static BlockDataContainer of(ServerLevel level, BlockPos pos, DataKey<CompoundTag> key, int size) {
        return new BlockDataContainer(level, pos, key, size, null);
    }

    /** Also reports menu opening and closing to the viewers. */
    public static BlockDataContainer of(ServerLevel level, BlockPos pos, DataKey<CompoundTag> key, int size, @Nullable Viewers viewers) {
        return new BlockDataContainer(level, pos, key, size, viewers);
    }

    private NonNullList<ItemStack> items() {
        NonNullList<ItemStack> loaded = items;
        CompoundTag tag = BlockData.get(level, pos).get(key);
        if (loaded == null || tag != loadedFrom) {
            loaded = NonNullList.withSize(size, ItemStack.EMPTY);
            if (!tag.isEmpty()) {
                //#if MC >= 26.3
                //$$ ContainerHelper.loadAllItems(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag), loaded);
                //#elseif MC >= 1.21.1
                //$$ ContainerHelper.loadAllItems(tag, loaded, level.registryAccess());
                //#else
                ContainerHelper.loadAllItems(tag, loaded);
                //#endif
            }
            items = loaded;
            loadedFrom = tag;
        }
        return loaded;
    }

    private void writeBack() {
        NonNullList<ItemStack> loaded = items();
        BlockData data = BlockData.get(level, pos);
        if (isEmpty()) {
            data.remove(key);
        } else {
            data.set(key, savedItems(loaded));
        }
        loadedFrom = data.get(key);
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
            if (!stack.isEmpty()) return false;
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
        if (!removed.isEmpty()) writeBack();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack removed = ContainerHelper.takeItem(items(), slot);
        if (!removed.isEmpty()) writeBack();
        return removed;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= size) return;
        if (stack.getCount() > getMaxStackSize()) stack.setCount(getMaxStackSize());
        items().set(slot, stack);
        writeBack();
    }

    @Override
    public void setChanged() {
        writeBack();
    }

    @Override
    public boolean stillValid(Player player) {
        return level.getBlockState(pos).is(owner) && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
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
            for (int i = 0; i < size; i++) slots[i] = i;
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

//#if MC >= 26.3
    //$$ @Override
    //$$ public void startOpen(ContainerUser user) {
        //$$ if (viewers != null && user instanceof Player player) viewers.opened(level, pos, player);
    //$$ }
//$$
    //$$ @Override
    //$$ public void stopOpen(ContainerUser user) {
        //$$ if (viewers != null && user instanceof Player player) viewers.closed(level, pos, player);
    //$$ }
//#else
    @Override
    public void startOpen(Player player) {
        if (viewers != null) viewers.opened(level, pos, player);
    }

    @Override
    public void stopOpen(Player player) {
        if (viewers != null) viewers.closed(level, pos, player);
    }
//#endif

//#if MC >= 26.3
    //$$ private CompoundTag savedItems(NonNullList<ItemStack> loaded) {
        //$$ TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        //$$ ContainerHelper.saveAllItems(output, loaded);
        //$$ return output.buildResult();
    //$$ }
//#elseif MC >= 1.21.1
    //$$ private CompoundTag savedItems(NonNullList<ItemStack> loaded) {
        //$$ CompoundTag tag = new CompoundTag();
        //$$ ContainerHelper.saveAllItems(tag, loaded, level.registryAccess());
        //$$ return tag;
    //$$ }
//#else
    private CompoundTag savedItems(NonNullList<ItemStack> loaded) {
        CompoundTag tag = new CompoundTag();
        ContainerHelper.saveAllItems(tag, loaded);
        return tag;
    }
//#endif
}
