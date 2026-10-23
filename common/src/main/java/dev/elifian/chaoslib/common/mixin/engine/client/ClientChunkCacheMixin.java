package dev.elifian.chaoslib.common.mixin.engine.client;

import dev.elifian.chaoslib.common.engine.hook.ClientChunkCacheHooks;
import net.minecraft.client.multiplayer.ClientChunkCache;
//#if MC >= 26.3
//$$ import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
//#else
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
//#endif
//#if MC >= 1.21.1
//$$ import net.minecraft.world.level.ChunkPos;
//#endif
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//#if MC < 26.3
import java.util.function.Consumer;
//#endif

@Mixin(ClientChunkCache.class)
public abstract class ClientChunkCacheMixin {
    @Inject(method = "replaceWithPacketData", at = @At("RETURN"))
    private void chaoslib$registerLoadedChunk(int chunkX, int chunkZ,
//#if MC >= 26.3
            //$$ ClientboundLevelChunkPacketData chunkData,
//#else
            FriendlyByteBuf buffer, CompoundTag tag, Consumer<?> consumer,
//#endif
            CallbackInfoReturnable<LevelChunk> info) {
        ClientChunkCacheHooks.registerLoadedChunk(chunkX, chunkZ, info.getReturnValue());
    }

    //#if MC >= 1.21.1
    //$$ @Inject(method = "drop", at = @At("HEAD"))
    //$$ private void chaoslib$releaseDroppedChunk(ChunkPos chunkPos, CallbackInfo info) {
//#if MC >= 26.3
        //$$ ClientChunkCacheHooks.releaseDroppedChunk(chunkPos.x(), chunkPos.z());
//#else
        //$$ ClientChunkCacheHooks.releaseDroppedChunk(chunkPos.x, chunkPos.z);
//#endif
    //$$ }
    //#else
    @Inject(method = "drop", at = @At("HEAD"))
    private void chaoslib$releaseDroppedChunk(int chunkX, int chunkZ, CallbackInfo info) {
        ClientChunkCacheHooks.releaseDroppedChunk(chunkX, chunkZ);
    }
    //#endif
}
