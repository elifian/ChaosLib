package dev.elifian.chaoslib.mixin.engine.server;

import dev.elifian.chaoslib.engine.hook.ChunkBlockDataHooks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//#if MC >= 1.21.1
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
//#endif

/** Stores block data inside the chunk's own NBT. */
@Mixin(ChunkSerializer.class)
abstract class ChunkSerializerBlockDataMixin {
    @Inject(method = "write", at = @At("RETURN"))
    private static void chaoslib$writeBlockData(ServerLevel level, ChunkAccess chunk,
            CallbackInfoReturnable<CompoundTag> info) {
        ChunkBlockDataHooks.write(chunk, info.getReturnValue());
    }

    @Inject(method = "read", at = @At("RETURN"))
    //#if MC >= 1.21.1
    private static void chaoslib$readBlockData(ServerLevel level, PoiManager poiManager,
            RegionStorageInfo regionStorageInfo, ChunkPos pos, CompoundTag tag,
            CallbackInfoReturnable<ProtoChunk> info) {
    //#else
    //$$ private static void chaoslib$readBlockData(ServerLevel level, PoiManager poiManager, ChunkPos pos,
    //$$         CompoundTag tag, CallbackInfoReturnable<ProtoChunk> info) {
    //#endif
        ChunkBlockDataHooks.read(info.getReturnValue(), tag);
    }
}
