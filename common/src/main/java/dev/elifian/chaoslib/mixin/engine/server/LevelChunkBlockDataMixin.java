package dev.elifian.chaoslib.mixin.engine.server;

import dev.elifian.chaoslib.engine.hook.ChunkBlockDataHooks;
import dev.elifian.chaoslib.engine.hook.LevelChunkBlockDataHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Carries block data from a proto chunk into its full chunk, announces it when the chunk loads, and hands out a
 * detached block-entity view for block-data containers when the chunk holds no real block entity, so
 * {@code getBlockEntity}-based integrations see them.
 */
@Mixin(LevelChunk.class)
abstract class LevelChunkBlockDataMixin {
    @Inject(
            method = "getBlockEntity(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/chunk/LevelChunk$EntityCreationType;)Lnet/minecraft/world/level/block/entity/BlockEntity;",
            at = @At("RETURN"),
            cancellable = true
    )
    private void chaoslib$virtualBlockEntity(BlockPos pos, LevelChunk.EntityCreationType creationType,
            CallbackInfoReturnable<BlockEntity> info) {
        if (info.getReturnValue() == null) {
            BlockEntity virtual = LevelChunkBlockDataHooks.virtualBlockEntity((LevelChunk) (Object) this, pos);
            if (virtual != null) {
                info.setReturnValue(virtual);
            }
        }
    }

    @Inject(
            method = "<init>(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ProtoChunk;Lnet/minecraft/world/level/chunk/LevelChunk$PostLoadProcessor;)V",
            at = @At("RETURN")
    )
    private void chaoslib$promoteBlockData(ServerLevel level, ProtoChunk chunk,
            LevelChunk.PostLoadProcessor postLoad, CallbackInfo info) {
        ChunkBlockDataHooks.promote(chunk, (LevelChunk) (Object) this);
    }

    @Inject(method = "runPostLoad", at = @At("HEAD"))
    private void chaoslib$loadedBlockData(CallbackInfo info) {
        ChunkBlockDataHooks.loaded((LevelChunk) (Object) this);
    }
}
