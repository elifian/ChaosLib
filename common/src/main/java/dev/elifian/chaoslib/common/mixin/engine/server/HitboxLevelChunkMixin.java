package dev.elifian.chaoslib.common.mixin.engine.server;

import dev.elifian.chaoslib.common.engine.hitbox.ChaosBlockHitboxIndex;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelChunk.class)
abstract class HitboxLevelChunkMixin {
    @Inject(method = "setBlockEntity", at = @At("TAIL"))
    private void chaoslib$noteHitboxBlockEntity(BlockEntity blockEntity, CallbackInfo info) {
        ChaosBlockHitboxIndex.noteBlockEntity(blockEntity);
    }
}
