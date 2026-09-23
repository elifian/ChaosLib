package dev.elifian.chaoslib.api.blockdata;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;

//#if MC >= 1.21.1
import net.minecraft.core.HolderLookup;
//#endif

/**
 * The compatibility face of {@link BlockDataContainerBlock}: a {@code BlockEntity} that exists only while
 * somebody is holding it, so third-party code written as {@code level.getBlockEntity(pos) instanceof Container}
 * still sees the inventory of a block that has no block entity at all.
 *
 * <p>It is never stored in the chunk and never ticks, so it costs nothing when nobody asks: a lookup that
 * misses in vanilla now allocates one of these (see {@code LevelChunkBlockDataHooks}), and the slot data
 * behind it is still loaded lazily by {@link BlockDataContainer}. Writing it back is a no-op: the
 * authoritative copy lives in {@link BlockData}, which the chunk persists on its own, while reading it out
 * ({@code /data get block}, third-party NBT dumps) reports the stored contents.
 *
 * <p>The container view behind it is refreshed once per game tick, which is strictly fresher than a vanilla
 * block entity holding its {@code NonNullList} for the lifetime of the chunk.
 */
public final class BlockDataBlockEntity extends BlockEntity implements WorldlyContainer {
    /** One type per block, registered under the block's own id so {@code /data get block} and mods see it. */
    private static final Map<Block, BlockEntityType<BlockDataBlockEntity>> TYPES = new IdentityHashMap<>();

    private final BlockDataContainerBlock owner;

    @Nullable
    private BlockDataContainer container;
    private long containerTick = Long.MIN_VALUE;

    private BlockDataBlockEntity(BlockEntityType<BlockDataBlockEntity> type, BlockPos pos, BlockState state,
            BlockDataContainerBlock owner) {
        super(type, pos, state);
        this.owner = owner;
    }

    /** Records the type registered for {@code block}; called during registration, before any world exists. */
    public static void bindType(Block block, BlockEntityType<BlockDataBlockEntity> type) {
        TYPES.put(block, type);
    }

    /** Creates a detached view for {@code state} at {@code pos}, or {@code null} if the block opts out. */
    @Nullable
    public static BlockDataBlockEntity of(BlockPos pos, BlockState state) {
        BlockEntityType<BlockDataBlockEntity> type = TYPES.get(state.getBlock());
        return type != null && state.getBlock() instanceof BlockDataContainerBlock owner
                ? new BlockDataBlockEntity(type, pos.immutable(), state, owner)
                : null;
    }

    private BlockDataContainer container() {
        long now = level == null ? 0L : level.getGameTime();
        BlockDataContainer current = container;
        if (current == null || containerTick != now) {
            current = owner.containerAt(level, worldPosition);
            container = current;
            containerTick = now;
        }
        return current;
    }

//#if MC >= 1.21.1
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeContents(tag);
    }
//#else
//$$     @Override
//$$     protected void saveAdditional(CompoundTag tag) {
//$$         super.saveAdditional(tag);
//$$         writeContents(tag);
//$$     }
//#endif

//#if MC >= 1.21.1
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        readContents(tag);
    }
//#else
//$$     @Override
//$$     public void load(CompoundTag tag) {
//$$         super.load(tag);
//$$         readContents(tag);
//$$     }
//#endif

    /** Accepts NBT writes ({@code /data merge block}, structure loads) straight into the stored slots. */
    private void readContents(CompoundTag tag) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        CompoundTag contents = tag.copy();
        contents.remove("id");
        contents.remove("x");
        contents.remove("y");
        contents.remove("z");
        if (contents.isEmpty()) {
            return;
        }
        BlockData.get(serverLevel, worldPosition).set(owner.containerKey(), contents);
        container = null;
    }

    /** Copies the stored slot list out, so NBT readers see the same items the container serves. */
    private void writeContents(CompoundTag tag) {
        if (level instanceof ServerLevel serverLevel) {
            tag.merge(BlockData.get(serverLevel, worldPosition).get(owner.containerKey()));
        }
    }

    @Override
    public int getContainerSize() {
        return owner.containerSize();
    }

    @Override
    public boolean isEmpty() {
        BlockDataContainer view = container();
        return view == null || view.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        BlockDataContainer view = container();
        return view == null ? ItemStack.EMPTY : view.getItem(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        BlockDataContainer view = container();
        return view == null ? ItemStack.EMPTY : view.removeItem(slot, amount);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        BlockDataContainer view = container();
        return view == null ? ItemStack.EMPTY : view.removeItemNoUpdate(slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        BlockDataContainer view = container();
        if (view != null) {
            view.setItem(slot, stack);
        }
    }

    @Override
    public void setChanged() {
        BlockDataContainer view = container();
        if (view != null) {
            view.setChanged();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        BlockDataContainer view = container();
        return view != null && view.stillValid(player);
    }

    @Override
    public void clearContent() {
        BlockDataContainer view = container();
        if (view != null) {
            view.clearContent();
        }
    }

    @Override
    public void startOpen(Player player) {
        BlockDataContainer view = container();
        if (view != null) {
            view.startOpen(player);
        }
    }

    @Override
    public void stopOpen(Player player) {
        BlockDataContainer view = container();
        if (view != null) {
            view.stopOpen(player);
        }
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        BlockDataContainer view = container();
        return view == null ? new int[0] : view.getSlotsForFace(side);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        BlockDataContainer view = container();
        return view != null && view.canPlaceItemThroughFace(slot, stack, side);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        BlockDataContainer view = container();
        return view != null && view.canTakeItemThroughFace(slot, stack, side);
    }
}
