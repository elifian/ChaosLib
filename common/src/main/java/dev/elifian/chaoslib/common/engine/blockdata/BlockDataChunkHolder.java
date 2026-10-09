package dev.elifian.chaoslib.common.engine.blockdata;

import org.jetbrains.annotations.Nullable;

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
