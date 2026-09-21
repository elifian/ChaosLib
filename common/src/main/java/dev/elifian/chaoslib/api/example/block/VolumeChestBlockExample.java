package dev.elifian.chaoslib.api.example.block;

import com.mojang.serialization.Codec;
import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.volume.DataKey;
import dev.elifian.chaoslib.api.volume.VolumeData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Arrays;
import java.util.stream.IntStream;

/**
 * Reference 27-slot chest that has no {@code BlockEntity}: its contents live entirely in
 * {@link VolumeData}, so a chunk full of them costs nothing to load, tick, or keep resident beyond the bytes
 * of the slots that are actually non-empty - proving that {@code VolumeData} is enough to back an ordinary
 * interactive inventory block, not just cosmetic state.
 *
 * <p><b>Known simplification (not a limitation of {@code VolumeData} itself):</b> slots store only an item id
 * and a stack count, not full {@code ItemStack} NBT/components (enchantments, custom names, etc. are dropped).
 * A production chest would instead register a {@link DataKey#sparse} keyed by {@code ItemStack}'s own codec;
 * that codec's on-disk shape changed incompatibly between the 1.20.1 and 1.21.1 item-component rewrite, which
 * would have made this example require two entirely different encodings for no benefit to the point being
 * demonstrated here.
 *
 * <p><b>Known limitation (of vanilla, not of this design):</b> hoppers only ever look for a {@code Container}
 * on an actual {@code BlockEntity} (or entity) at a position - there is no vanilla mechanism for a hopper to
 * pull from a plain {@code Block}. Player interaction (this class) and NeoForge/Fabric capability-based item
 * transfer (registered per-block, no {@code BlockEntity} required - see {@code BlockCapabilityCache} /
 * {@code BlockApiLookup}) both work without one; vanilla hopper automation specifically would not, and is out
 * of scope for this example.
 */
public class VolumeChestBlockExample extends Block {
    private static final int SLOTS = 27;
    private static final int EMPTY_ITEM_ID = -1;

    private static final Codec<int[]> INT_ARRAY_CODEC = Codec.INT_STREAM.xmap(IntStream::toArray, Arrays::stream);

    private static final DataKey<int[]> ITEM_IDS = DataKey.sparse(
            ChaosLib.id("example_volume_chest_item_ids"), INT_ARRAY_CODEC, new int[0]
    );
    private static final DataKey<int[]> COUNTS = DataKey.sparse(
            ChaosLib.id("example_volume_chest_counts"), INT_ARRAY_CODEC, new int[0]
    );

    public VolumeChestBlockExample(Properties properties) {
        super(properties);
    }

    @Override
    //#if MC >= 1.21.1
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
    //#else
    //$$ public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
    //#endif
        if (level instanceof ServerLevel serverLevel) {
            player.openMenu(new SimpleMenuProvider(
                    (containerId, inventory, menuPlayer) ->
                            ChestMenu.threeRows(containerId, inventory, new VolumeChestContainer(serverLevel, pos.immutable())),
                    Component.translatable("container.chaoslib.example_volume_chest")
            ));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    //#if MC >= 1.21.1
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
    //#else
    //$$ public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
    //#endif
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            Containers.dropContents(level, pos, new VolumeChestContainer(serverLevel, pos.immutable()));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /**
     * On-demand {@link Container} view over one position's {@link VolumeData}. Never persisted itself - a new
     * instance is created per menu-open (or per capability lookup, in a full integration); all state lives in
     * {@link #ITEM_IDS}/{@link #COUNTS}, read fully on construction and written back fully on every mutation.
     */
    private static final class VolumeChestContainer implements Container {
        private final ServerLevel level;
        private final BlockPos pos;
        private final int[] itemIds;
        private final int[] counts;

        VolumeChestContainer(ServerLevel level, BlockPos pos) {
            this.level = level;
            this.pos = pos;
            VolumeData data = VolumeData.get(level, pos);
            this.itemIds = padded(data.get(ITEM_IDS));
            this.counts = padded(data.get(COUNTS));
        }

        private static int[] padded(int[] source) {
            int[] result = new int[SLOTS];
            Arrays.fill(result, EMPTY_ITEM_ID);
            System.arraycopy(source, 0, result, 0, Math.min(source.length, SLOTS));
            return result;
        }

        private void writeBack() {
            VolumeData data = VolumeData.get(level, pos);
            data.set(ITEM_IDS, itemIds);
            data.set(COUNTS, counts);
        }

        private ItemStack stackAt(int slot) {
            if (slot < 0 || slot >= SLOTS || itemIds[slot] == EMPTY_ITEM_ID || counts[slot] <= 0) {
                return ItemStack.EMPTY;
            }
            Item item = BuiltInRegistries.ITEM.byId(itemIds[slot]);
            return new ItemStack(item, counts[slot]);
        }

        @Override
        public int getContainerSize() {
            return SLOTS;
        }

        @Override
        public boolean isEmpty() {
            for (int slot = 0; slot < SLOTS; slot++) {
                if (itemIds[slot] != EMPTY_ITEM_ID && counts[slot] > 0) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            return stackAt(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack current = stackAt(slot);
            if (current.isEmpty()) {
                return ItemStack.EMPTY;
            }
            int taken = Math.min(amount, current.getCount());
            ItemStack removed = current.copyWithCount(taken);
            int remaining = current.getCount() - taken;
            if (remaining <= 0) {
                itemIds[slot] = EMPTY_ITEM_ID;
                counts[slot] = 0;
            } else {
                counts[slot] = remaining;
            }
            writeBack();
            return removed;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack current = stackAt(slot);
            itemIds[slot] = EMPTY_ITEM_ID;
            counts[slot] = 0;
            writeBack();
            return current;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot < 0 || slot >= SLOTS) {
                return;
            }
            if (stack.isEmpty()) {
                itemIds[slot] = EMPTY_ITEM_ID;
                counts[slot] = 0;
            } else {
                itemIds[slot] = BuiltInRegistries.ITEM.getId(stack.getItem());
                counts[slot] = Math.min(stack.getCount(), stack.getMaxStackSize());
            }
            writeBack();
        }

        @Override
        public void setChanged() {
            writeBack();
        }

        @Override
        public boolean stillValid(Player player) {
            return level.getBlockState(pos).getBlock() instanceof VolumeChestBlockExample
                    && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
        }

        @Override
        public void clearContent() {
            Arrays.fill(itemIds, EMPTY_ITEM_ID);
            Arrays.fill(counts, 0);
            VolumeData.get(level, pos).remove(ITEM_IDS);
            VolumeData.get(level, pos).remove(COUNTS);
        }
    }
}
