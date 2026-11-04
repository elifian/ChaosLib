package dev.elifian.chaoslib.common.engine.hook;

import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.world.level.chunk.LevelChunk;

public interface ClientLoadedChunks {
    AtomicReferenceArray<LevelChunk> chaoslib$loadedChunks();

    void chaoslib$setLoadedChunks(AtomicReferenceArray<LevelChunk> chunks);
}
