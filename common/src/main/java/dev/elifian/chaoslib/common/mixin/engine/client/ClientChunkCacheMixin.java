package dev.elifian.chaoslib.common.mixin.engine.client;

import dev.elifian.chaoslib.common.engine.hook.ClientChunkCacheHooks;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
//#if MC >= 1.21.1
import net.minecraft.world.level.ChunkPos;
//#endif
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Consumer;

@Mixin(ClientChunkCache.class)
public abstract class ClientChunkCacheMixin {
    @Inject(method = "replaceWithPacketData", at = @At("RETURN"))
    private void chaoslib$registerLoadedChunk(int chunkX, int chunkZ, FriendlyByteBuf buffer, CompoundTag tag,
            Consumer<?> consumer, CallbackInfoReturnable<LevelChunk> info) {
        ClientChunkCacheHooks.registerLoadedChunk(chunkX, chunkZ, info.getReturnValue());
    }

    //#if MC >= 1.21.1
    @Inject(method = "drop", at = @At("HEAD"))
    private void chaoslib$releaseDroppedChunk(ChunkPos chunkPos, CallbackInfo info) {
        ClientChunkCacheHooks.releaseDroppedChunk(chunkPos.x, chunkPos.z);
    }
    //#else
    //$$ @Inject(method = "drop", at = @At("HEAD"))
    //$$ private void chaoslib$releaseDroppedChunk(int chunkX, int chunkZ, CallbackInfo info) {
        //$$ ClientChunkCacheHooks.releaseDroppedChunk(chunkX, chunkZ);
    //$$ }
    //#endif
}
