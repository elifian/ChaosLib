package dev.elifian.chaoslib.mixin.render.client;

import dev.elifian.chaoslib.gpu.backend.ChaosGpuWorldLightUpdateDispatcher;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.light.LightingProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@SuppressWarnings("AddedMixinMembersNamePattern")
@Mixin(LightingProvider.class)
abstract class LightingProviderMixin {
    @Unique
    private static final int LIGHT_MASK_BLOCK = 1;
    @Unique
    private static final int LIGHT_MASK_SKY = 1 << 1;

    @Inject(method = "checkBlock", at = @At("TAIL"))
    private void onCheckBlock(BlockPos pos, CallbackInfo ci) {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null) {
            return;
        }

        int sectionX = ChunkSectionPos.getSectionCoord(pos.getX());
        int sectionY = ChunkSectionPos.getSectionCoord(pos.getY());
        int sectionZ = ChunkSectionPos.getSectionCoord(pos.getZ());
        for (int deltaY = -1; deltaY <= 1; deltaY++) {
            for (int deltaZ = -1; deltaZ <= 1; deltaZ++) {
                for (int deltaX = -1; deltaX <= 1; deltaX++) {
                    ChaosGpuWorldLightUpdateDispatcher.postSectionDirty(
                            world,
                            ChunkSectionPos.from(sectionX + deltaX, sectionY + deltaY, sectionZ + deltaZ).asLong(),
                            LIGHT_MASK_BLOCK | LIGHT_MASK_SKY
                    );
                }
            }
        }
    }

    @Inject(method = "setSectionStatus", at = @At("TAIL"))
    private void onSetSectionStatus(ChunkSectionPos sectionPos, boolean notReady, CallbackInfo ci) {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null) {
            return;
        }

        ChaosGpuWorldLightUpdateDispatcher.postSectionDirty(world, sectionPos.asLong(), LIGHT_MASK_BLOCK | LIGHT_MASK_SKY);
    }

    @Inject(method = "enqueueSectionData", at = @At("TAIL"))
    private void onEnqueueSectionData(LightType lightType, ChunkSectionPos sectionPos, ChunkNibbleArray nibbles, CallbackInfo ci) {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null) {
            return;
        }

        int lightMask = lightType == LightType.BLOCK ? LIGHT_MASK_BLOCK : LIGHT_MASK_SKY;
        ChaosGpuWorldLightUpdateDispatcher.postSectionDirty(world, sectionPos.asLong(), lightMask);
    }

    @Inject(method = "setColumnEnabled", at = @At("TAIL"))
    private void onSetColumnEnabled(ChunkPos pos, boolean retainData, CallbackInfo ci) {
        markColumnDirty(pos);
    }

    @Inject(method = "propagateLight", at = @At("TAIL"))
    private void onPropagateLight(ChunkPos chunkPos, CallbackInfo ci) {
        markColumnDirty(chunkPos);
    }

    @Unique
    private static void markColumnDirty(ChunkPos pos) {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null) {
            return;
        }

        ChaosGpuWorldLightUpdateDispatcher.postColumnDirty(world, pos.toLong(), LIGHT_MASK_BLOCK | LIGHT_MASK_SKY);
    }
}
