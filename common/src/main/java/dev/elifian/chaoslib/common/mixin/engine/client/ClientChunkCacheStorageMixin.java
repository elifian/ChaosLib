package dev.elifian.chaoslib.common.mixin.engine.client;

import dev.elifian.chaoslib.common.engine.hook.ClientLoadedChunks;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.multiplayer.ClientChunkCache$Storage")
public abstract class ClientChunkCacheStorageMixin {
    @Shadow
    @Final
    AtomicReferenceArray<LevelChunk> chunks;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void chaoslib$publishChunks(ClientChunkCache chunkCache, int chunkRadius, CallbackInfo info) {
        ((ClientLoadedChunks) chunkCache).chaoslib$setLoadedChunks(chunks);
    }
}
