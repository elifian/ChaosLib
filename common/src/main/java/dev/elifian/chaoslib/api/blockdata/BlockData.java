package dev.elifian.chaoslib.api.blockdata;

import dev.elifian.chaoslib.engine.blockdata.BlockDataChunk;
import dev.elifian.chaoslib.engine.blockdata.BlockDataChunkHolder;
import dev.elifian.chaoslib.engine.blockdata.BlockDataSection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/**
 * Handle to every {@link DataKey} field stored at one block position, without requiring that position to have
 * its own {@code BlockEntity} instance, chunk-load-time allocation, or per-object Java overhead.
 *
 * <p>Values live on the chunk that holds the position and are saved in that chunk's own NBT. Backing storage is
 * server-authoritative only: a chunk section that has no block data allocates nothing,
 * and reading an unset key never touches disk or allocates. Getting a handle is O(1) and allocates nothing by
 * itself; call {@link #set} to actually create storage for a position.
 *
 * <p>Visual/client synchronization is out of scope here - callers that need clients to see a value should
 * mirror it into the block's own {@code BlockState} properties (or a custom sync packet), the same way vanilla
 * synchronizes block state today. {@code BlockData} only covers server-side authoritative storage.
 */
public final class BlockData {
    private final ServerLevel level;
    private final BlockPos pos;
    private final int sectionY;
    private final int localIndex;

    private BlockData(ServerLevel level, BlockPos pos) {
        this.level = level;
        this.pos = pos.immutable();
        this.sectionY = SectionPos.blockToSectionCoord(pos.getY());
        this.localIndex = BlockDataSection.localIndex(pos.getX(), pos.getY(), pos.getZ());
    }

    public static BlockData get(ServerLevel level, BlockPos pos) {
        return new BlockData(level, pos);
    }

    public <T> T get(DataKey<T> key) {
        BlockDataSection section = sectionIfPresent(chunk());
        return section == null ? key.defaultValue() : section.get(key, localIndex);
    }

    public <T> void set(DataKey<T> key, T value) {
        LevelChunk chunk = chunk();
        ((BlockDataChunkHolder) chunk).chaoslib$blockDataOrCreate().sectionOrCreate(sectionY).set(key, localIndex, value);
        chunk.setUnsaved(true);
    }

    /** True if this position holds a value for {@code key} that differs from {@link DataKey#defaultValue()}. */
    public <T> boolean contains(DataKey<T> key) {
        BlockDataSection section = sectionIfPresent(chunk());
        return section != null && section.contains(key, localIndex);
    }

    /** Resets one key at this position back to its default, freeing its storage if it was sparse. */
    public <T> void remove(DataKey<T> key) {
        LevelChunk chunk = chunk();
        BlockDataSection section = sectionIfPresent(chunk);
        if (section != null) {
            section.remove(key, localIndex);
            changed(chunk);
        }
    }

    /**
     * Wipes every {@link DataKey} at {@code pos}. Called by the engine when the block occupying a position
     * changes identity (placed, broken, or replaced by a different block); not meant to be called by mod code
     * directly - blocks that want to keep their own data across a state change simply don't trigger it (see
     * {@link BlockDataSection#clear}).
     */
    public static void onBlockIdentityChanged(ServerLevel level, BlockPos pos) {
        BlockData data = new BlockData(level, pos);
        LevelChunk chunk = data.chunk();
        BlockDataSection section = data.sectionIfPresent(chunk);
        if (section != null && section.clear(data.localIndex)) {
            data.changed(chunk);
        }
    }

    /** The chunk holding this position, loading it like {@code Level#getBlockState} does. */
    private LevelChunk chunk() {
        return level.getChunkAt(pos);
    }

    @Nullable
    private BlockDataSection sectionIfPresent(LevelChunk chunk) {
        BlockDataChunk data = ((BlockDataChunkHolder) chunk).chaoslib$blockData();
        return data == null ? null : data.sectionIfPresent(sectionY);
    }

    private void changed(LevelChunk chunk) {
        BlockDataChunk data = ((BlockDataChunkHolder) chunk).chaoslib$blockData();
        data.evictIfEmpty(sectionY);
        chunk.setUnsaved(true);
    }
}
