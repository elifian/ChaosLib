package dev.elifian.chaoslib.common.mixin.render.client;

import dev.elifian.chaoslib.common.renderer.hook.LightingProviderHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLightEngine.class)
abstract class LightingProviderMixin {
    @Inject(method = "checkBlock", at = @At("TAIL"))
    private void onCheckBlock(BlockPos pos, CallbackInfo ci) {
        LightingProviderHooks.onCheckBlock(pos);
    }

    @Inject(method = "updateSectionStatus", at = @At("TAIL"))
    private void onSetSectionStatus(SectionPos sectionPos, boolean notReady, CallbackInfo ci) {
        LightingProviderHooks.onSetSectionStatus(sectionPos);
    }

    @Inject(method = "queueSectionData", at = @At("TAIL"))
    private void onEnqueueSectionData(LightLayer lightType, SectionPos sectionPos, DataLayer nibbles, CallbackInfo ci) {
        LightingProviderHooks.onEnqueueSectionData(lightType, sectionPos);
    }

    @Inject(method = "setLightEnabled", at = @At("TAIL"))
    private void onSetColumnEnabled(ChunkPos pos, boolean retainData, CallbackInfo ci) {
        LightingProviderHooks.markColumnDirty(pos);
    }

    @Inject(method = "propagateLightSources", at = @At("TAIL"))
    private void onPropagateLight(ChunkPos chunkPos, CallbackInfo ci) {
        LightingProviderHooks.markColumnDirty(chunkPos);
    }
}
