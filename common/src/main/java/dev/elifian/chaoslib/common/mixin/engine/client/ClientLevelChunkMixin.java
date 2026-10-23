package dev.elifian.chaoslib.common.mixin.engine.client;

import dev.elifian.chaoslib.common.engine.hook.ClientChunkCacheHooks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ClientLevelChunkMixin {
    @Inject(method = "onChunkLoaded", at = @At("RETURN"))
    private void chaoslib$indexLoadedChunk(ChunkPos pos, CallbackInfo info) {
//#if MC >= 26.3
        //$$ ClientChunkCacheHooks.releaseDroppedChunk(pos.x(), pos.z());
//#else
        ClientChunkCacheHooks.releaseDroppedChunk(pos.x, pos.z);
//#endif
    }

    @Inject(method = "unload", at = @At("RETURN"))
    private void chaoslib$releaseUnloadedChunk(LevelChunk chunk, CallbackInfo info) {
//#if MC >= 26.3
        //$$ ClientChunkCacheHooks.releaseDroppedChunk(chunk.getPos().x(), chunk.getPos().z());
//#else
        ClientChunkCacheHooks.releaseDroppedChunk(chunk.getPos().x, chunk.getPos().z);
//#endif
    }
}
