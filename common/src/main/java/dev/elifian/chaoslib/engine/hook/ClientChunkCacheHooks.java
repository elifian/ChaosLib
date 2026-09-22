package dev.elifian.chaoslib.engine.hook;

import dev.elifian.chaoslib.engine.ChaosEngine;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/**
 * Entry points used by the chunk lifecycle mixin, so every injection stays a single call.
 */
public final class ClientChunkCacheHooks {
    private ClientChunkCacheHooks() {
    }

    /** Registers a chunk that streamed in, so retained blocks arriving with it get a GPU slot. */
    public static void registerLoadedChunk(int chunkX, int chunkZ, @Nullable LevelChunk chunk) {
        if (chunk != null) {
            ChaosEngine.markChunkDirty(chunkX, chunkZ);
        }
    }

    /** Releases a chunk that streamed out, so its retained blocks give their GPU slots back. */
    public static void releaseDroppedChunk(int chunkX, int chunkZ) {
        ChaosEngine.markChunkDirty(chunkX, chunkZ);
    }
}
