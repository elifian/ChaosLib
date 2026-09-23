package dev.elifian.chaoslib.engine.blockdata;

import org.jetbrains.annotations.Nullable;

/** Implemented on every {@code ChunkAccess} by mixin: the chunk's block data, or {@code null} if it has none. */
public interface BlockDataChunkHolder {
    @Nullable
    BlockDataChunk chaoslib$blockData();

    void chaoslib$setBlockData(@Nullable BlockDataChunk data);

    default BlockDataChunk chaoslib$blockDataOrCreate() {
        BlockDataChunk data = chaoslib$blockData();
        if (data == null) {
            data = new BlockDataChunk();
            chaoslib$setBlockData(data);
        }
        return data;
    }
}
