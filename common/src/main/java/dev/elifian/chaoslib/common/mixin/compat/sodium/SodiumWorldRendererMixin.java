//#if MC >= 1.21.1
package dev.elifian.chaoslib.common.mixin.compat.sodium;

import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.compat.sodium.hook.SodiumWorldRendererHooks;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.SortedSet;

@Mixin(value = SodiumWorldRenderer.class, remap = false)
abstract class SodiumWorldRendererMixin {
    @Inject(method = "renderBlockEntity", at = @At("HEAD"), cancellable = true, remap = false)
    private static void fastPathGeoBlockEntity(PoseStack matrices, RenderBuffers bufferBuilders,
            Long2ObjectMap<SortedSet<BlockDestructionProgress>> blockBreakingProgressions, float tickDelta,
            MultiBufferSource.BufferSource immediate, double cameraX, double cameraY, double cameraZ,
            BlockEntityRenderDispatcher dispatcher, BlockEntity blockEntity, LocalPlayer player,
            LocalBooleanRef isGlowing, CallbackInfo ci) {
        if (SodiumWorldRendererHooks.renderBlockEntity(matrices, blockBreakingProgressions, tickDelta, immediate,
                cameraX, cameraY, cameraZ, dispatcher, blockEntity)) {
            ci.cancel();
        }
    }
}
//#endif
