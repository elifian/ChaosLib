package dev.elifian.chaoslib.common.api.blockdata;

//#if MC >= 26.3
//$$ import com.mojang.serialization.MapCodec;
//#endif
import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.WorldlyContainer;
//#if MC >= 26.3
//$$ import net.minecraft.world.entity.ContainerUser;
//#endif
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
//#if MC >= 26.3
//$$ import net.minecraft.world.level.storage.ValueInput;
//$$ import net.minecraft.world.level.storage.ValueOutput;
//#endif

import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;

//#if MC >= 1.21.1
//$$ import net.minecraft.core.HolderLookup;
//#endif

/**
 * Detached block entity handed out for a {@link BlockDataContainerBlock} position, so code that checks
 * getBlockEntity(pos) instanceof Container still finds the inventory. It is never stored in the chunk and never
 * ticks; saving it does nothing because {@link BlockData} is the stored copy, while reading its NBT reports the
 * contents. The container behind it is refreshed every game tick.
 */
@ChaosApi.Since("2.2.0")
public final class BlockDataBlockEntity extends BlockEntity implements WorldlyContainer {
    private static final Map<Block, BlockEntityType<BlockDataBlockEntity>> TYPES = new IdentityHashMap<>();
//#if MC >= 26.3
    //$$ private static final MapCodec<CompoundTag> CONTENTS = MapCodec.assumeMapUnsafe(CompoundTag.CODEC);
//#endif

    private final BlockDataContainerBlock owner;

    @Nullable
    private BlockDataContainer container;
    private long containerTick = Long.MIN_VALUE;

    private BlockDataBlockEntity(BlockEntityType<BlockDataBlockEntity> type, BlockPos pos, BlockState state, BlockDataContainerBlock owner) {
        super(type, pos, state);
        this.owner = owner;
    }

    /** Called during registration, before any world exists. */
    public static void bindType(Block block, BlockEntityType<BlockDataBlockEntity> type) {
        TYPES.put(block, type);
    }

    /** Detached view of the position, null if the block opts out. */
    @Nullable
    public static BlockDataBlockEntity of(BlockPos pos, BlockState state) {
        BlockEntityType<BlockDataBlockEntity> type = TYPES.get(state.getBlock());
        return type != null && state.getBlock() instanceof BlockDataContainerBlock owner ? new BlockDataBlockEntity(type, pos.immutable(), state, owner) : null;
    }

    private BlockDataContainer container() {
        long now = level == null ? 0L : ChaosTicks.of(level);
        BlockDataContainer current = container;
        if (current == null || containerTick != now) {
            current = owner.containerAt(level, worldPosition);
            container = current;
            containerTick = now;
        }
        return current;
    }

//#if MC >= 26.3
    //$$ @Override
    //$$ protected void saveAdditional(ValueOutput output) {
        //$$ super.saveAdditional(output);
        //$$ if (level instanceof ServerLevel serverLevel) {
            //$$ output.store(CONTENTS, BlockData.get(serverLevel, worldPosition).get(owner.containerKey()));
        //$$ }
    //$$ }
//#elseif MC >= 1.21.1
    //$$ @Override
    //$$ protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        //$$ super.saveAdditional(tag, registries);
        //$$ writeContents(tag);
    //$$ }
//#else
    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeContents(tag);
    }
//#endif

//#if MC >= 26.3
    //$$ @Override
    //$$ protected void loadAdditional(ValueInput input) {
        //$$ super.loadAdditional(input);
        //$$ input.read(CONTENTS).ifPresent(this::readContents);
    //$$ }
//#elseif MC >= 1.21.1
    //$$ @Override
    //$$ protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        //$$ super.loadAdditional(tag, registries);
        //$$ readContents(tag);
    //$$ }
//#else
    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readContents(tag);
    }
//#endif

    private void readContents(CompoundTag tag) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        CompoundTag contents = tag.copy();
        contents.remove("id");
        contents.remove("x");
        contents.remove("y");
        contents.remove("z");
        if (contents.isEmpty()) return;
        BlockData.get(serverLevel, worldPosition).set(owner.containerKey(), contents);
        container = null;
    }

//#if MC < 26.3
    private void writeContents(CompoundTag tag) {
        if (level instanceof ServerLevel serverLevel) {
            tag.merge(BlockData.get(serverLevel, worldPosition).get(owner.containerKey()));
        }
    }
//#endif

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
        if (view != null) view.setItem(slot, stack);
    }

    @Override
    public void setChanged() {
        BlockDataContainer view = container();
        if (view != null) view.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockDataContainer view = container();
        return view != null && view.stillValid(player);
    }

    @Override
    public void clearContent() {
        BlockDataContainer view = container();
        if (view != null) view.clearContent();
    }

//#if MC >= 26.3
    //$$ @Override
    //$$ public void startOpen(ContainerUser user) {
        //$$ BlockDataContainer view = container();
        //$$ if (view != null) view.startOpen(user);
    //$$ }
//#else
    @Override
    public void startOpen(Player player) {
        BlockDataContainer view = container();
        if (view != null) view.startOpen(player);
    }
//#endif

//#if MC >= 26.3
    //$$ @Override
    //$$ public void stopOpen(ContainerUser user) {
        //$$ BlockDataContainer view = container();
        //$$ if (view != null) view.stopOpen(user);
    //$$ }
//#else
    @Override
    public void stopOpen(Player player) {
        BlockDataContainer view = container();
        if (view != null) view.stopOpen(player);
    }
//#endif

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
