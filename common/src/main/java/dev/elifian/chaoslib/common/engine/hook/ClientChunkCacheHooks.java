package dev.elifian.chaoslib.common.engine.hook;

import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.ChaosSectionTransforms;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

public final class ClientChunkCacheHooks {
    private ClientChunkCacheHooks() {
    }

    public static void registerLoadedChunk(int chunkX, int chunkZ, @Nullable LevelChunk chunk) {
        if (chunk != null) {
            ChaosEngine.markChunkDirty(chunkX, chunkZ);
        }
    }

    public static void releaseDroppedChunk(int chunkX, int chunkZ) {
        ChaosSectionTransforms.INSTANCE.forgetChunk(chunkX, chunkZ);
        ChaosEngine.markChunkDirty(chunkX, chunkZ);
    }
}
