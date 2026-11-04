package dev.elifian.chaoslib.common.mixin.engine.client;

import dev.elifian.chaoslib.common.engine.hook.ClientChunkCacheHooks;
import dev.elifian.chaoslib.common.engine.hook.ClientLoadedChunks;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//#if MC >= 26.3
//$$ import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
//#else
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
//#endif
//#if MC < 26.3
import java.util.function.Consumer;
//#endif
//#if MC >= 1.21.1
//$$ import net.minecraft.world.level.ChunkPos;
//#endif

@Mixin(ClientChunkCache.class)
public abstract class ClientChunkCacheMixin implements ClientLoadedChunks {
    @Unique
    private AtomicReferenceArray<LevelChunk> chaoslib$loadedChunks;

    @Override
    public AtomicReferenceArray<LevelChunk> chaoslib$loadedChunks() {
        return chaoslib$loadedChunks;
    }

    @Override
    public void chaoslib$setLoadedChunks(AtomicReferenceArray<LevelChunk> chunks) {
        chaoslib$loadedChunks = chunks;
    }

    @Inject(method = "replaceWithPacketData", at = @At("RETURN"))
//#if MC >= 26.3
    //$$ private void chaoslib$registerLoadedChunk(int chunkX, int chunkZ, ClientboundLevelChunkPacketData chunkData, CallbackInfoReturnable<LevelChunk> info) {
//#else
    private void chaoslib$registerLoadedChunk(int chunkX, int chunkZ, FriendlyByteBuf buffer, CompoundTag tag, Consumer<?> consumer, CallbackInfoReturnable<LevelChunk> info) {
//#endif
        ClientChunkCacheHooks.registerLoadedChunk(chunkX, chunkZ, info.getReturnValue());
    }

    //#if MC >= 1.21.1
    //#else
    @Inject(method = "drop", at = @At("HEAD"))
    private void chaoslib$releaseDroppedChunk(int chunkX, int chunkZ, CallbackInfo info) {
        ClientChunkCacheHooks.releaseDroppedChunk(chunkX, chunkZ);
    }
    //#endif

//#if MC >= 1.21.1 && MC >= 26.3
    //$$ @Inject(method = "drop", at = @At("HEAD"))
    //$$ private void chaoslib$releaseDroppedChunk(ChunkPos chunkPos, CallbackInfo info) {
        //$$ ClientChunkCacheHooks.releaseDroppedChunk(chunkPos.x(), chunkPos.z());
    //$$ }
//#elseif MC >= 1.21.1
    //$$ @Inject(method = "drop", at = @At("HEAD"))
    //$$ private void chaoslib$releaseDroppedChunk(ChunkPos chunkPos, CallbackInfo info) {
        //$$ ClientChunkCacheHooks.releaseDroppedChunk(chunkPos.x, chunkPos.z);
    //$$ }
//#endif
}
