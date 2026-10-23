package dev.elifian.chaoslib.common.engine.hook;

import dev.elifian.chaoslib.common.engine.ChaosEngine;
//#if MC < 26.3
import dev.elifian.chaoslib.common.engine.ChaosSectionTransforms;
//#endif
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

public final class ClientChunkCacheHooks {
    private ClientChunkCacheHooks() {
    }

    public static void registerLoadedChunk(int chunkX, int chunkZ, @Nullable LevelChunk chunk) {
        if (chunk != null) ChaosEngine.markChunkDirty(chunkX, chunkZ);
    }

    public static void releaseDroppedChunk(int chunkX, int chunkZ) {
//#if MC < 26.3
        ChaosSectionTransforms.INSTANCE.forgetChunk(chunkX, chunkZ);
//#endif
        ChaosEngine.markChunkDirty(chunkX, chunkZ);
    }
}
