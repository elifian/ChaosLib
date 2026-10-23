//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.mixin.engine.server;

import dev.elifian.chaoslib.common.engine.blockdata.SerializedBlockDataHolder;
import dev.elifian.chaoslib.common.engine.hook.ChunkBlockDataHooks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SerializableChunkData.class)
abstract class SerializableChunkDataBlockDataMixin implements SerializedBlockDataHolder {
    @Unique
    @Nullable
    private CompoundTag chaoslib$blockData;

    @Override
    public @Nullable CompoundTag chaoslib$serializedBlockData() {
        return this.chaoslib$blockData;
    }

    @Override
    public void chaoslib$setSerializedBlockData(@Nullable CompoundTag tag) {
        this.chaoslib$blockData = tag;
    }

    @Inject(method = "copyOf", at = @At("RETURN"))
    private static void chaoslib$snapshotBlockData(ServerLevel level, ChunkAccess chunk, CallbackInfoReturnable<SerializableChunkData> info) {
        ((SerializedBlockDataHolder) (Object) info.getReturnValue()).chaoslib$setSerializedBlockData(ChunkBlockDataHooks.snapshot(chunk));
    }

    @Inject(method = "write", at = @At("RETURN"))
    private void chaoslib$writeBlockData(CallbackInfoReturnable<CompoundTag> info) {
        ChunkBlockDataHooks.write(this.chaoslib$blockData, info.getReturnValue());
    }

    @Inject(method = "parse", at = @At("RETURN"))
    private static void chaoslib$parseBlockData(LevelHeightAccessor levelHeight, PalettedContainerFactory containerFactory, CompoundTag chunkData, CallbackInfoReturnable<SerializableChunkData> info) {
        if (info.getReturnValue() != null) {
            ((SerializedBlockDataHolder) (Object) info.getReturnValue()).chaoslib$setSerializedBlockData(ChunkBlockDataHooks.saved(chunkData));
        }
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void chaoslib$readBlockData(ServerLevel level, PoiManager poiManager, RegionStorageInfo regionInfo, ChunkPos pos, CallbackInfoReturnable<ProtoChunk> info) {
        ChunkBlockDataHooks.read(info.getReturnValue(), this.chaoslib$blockData);
    }
}
