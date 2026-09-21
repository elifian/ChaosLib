package dev.elifian.chaoslib.mixin.engine.client;

import dev.elifian.chaoslib.engine.ChaosEngine;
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

/**
 * Bridges chunk lifecycle into the retained engine.
 *
 * <p>Minecraft marks sections dirty for block edits but not for chunks streaming in or out, so without this
 * hook a volume block that arrives with its chunk is never registered, and one that leaves keeps its GPU slot.
 */
@Mixin(ClientChunkCache.class)
public abstract class ClientChunkCacheMixin {
    @Inject(method = "replaceWithPacketData", at = @At("RETURN"))
    private void chaoslib$registerLoadedChunk(int chunkX, int chunkZ, FriendlyByteBuf buffer, CompoundTag tag,
                                              Consumer<?> consumer, CallbackInfoReturnable<LevelChunk> info) {
        if (info.getReturnValue() != null) {
            ChaosEngine.markChunkDirty(chunkX, chunkZ);
        }
    }

    //#if MC >= 1.21.1
    @Inject(method = "drop", at = @At("HEAD"))
    private void chaoslib$releaseDroppedChunk(ChunkPos chunkPos, CallbackInfo info) {
        ChaosEngine.markChunkDirty(chunkPos.x, chunkPos.z);
    }
    //#else
    //$$ @Inject(method = "drop", at = @At("HEAD"))
    //$$ private void chaoslib$releaseDroppedChunk(int chunkX, int chunkZ, CallbackInfo info) {
    //$$     ChaosEngine.markChunkDirty(chunkX, chunkZ);
    //$$ }
    //#endif
}
