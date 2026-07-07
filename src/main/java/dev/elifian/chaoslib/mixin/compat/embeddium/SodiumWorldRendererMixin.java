package dev.elifian.chaoslib.mixin.compat.embeddium;

import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.gpu.render.ChaosGpuRenderRuntime;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import me.jellysquid.mods.sodium.client.render.SodiumWorldRenderer;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.BlockBreakingInfo;
import net.minecraft.client.render.BufferBuilderStorage;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.SortedSet;

/**
 * Fast-path for ChaosLib block entities under Embeddium.
 *
 * <p>Embeddium routes every visible block entity through {@code SodiumWorldRenderer.renderBlockEntity}.
 * With Oculus installed, that per-entity body collects the entity into Oculus' shadow/shader pass lists
 * ({@code addToList}) before dispatching it - which, at thousands of animated block entities, dominated
 * the render thread even when no shaderpack is loaded (the collected lists are only consumed by passes
 * that a shaderpack would add). Sodium has already frustum-culled the entity before this call, so we do
 * not need a registry or our own visibility test here.</p>
 *
 * <p>When no shaderpack pipeline is active we therefore render ChaosLib entities directly through the
 * vanilla dispatcher from here - a call site Oculus does not redirect - which routes into ChaosLib's
 * existing batched GPU dispatch and skips the per-entity Oculus collection entirely. While a shaderpack
 * is active we leave the entity on the vanilla path untouched so its shadow and gbuffer passes stay
 * correct, and we also defer to vanilla whenever a block-breaking overlay is present so the crack decal
 * is preserved.</p>
 */
@Mixin(value = SodiumWorldRenderer.class, remap = false)
abstract class SodiumWorldRendererMixin {
    @Inject(method = "renderBlockEntity", at = @At("HEAD"), cancellable = true, remap = false)
    private static void fastPathGeoBlockEntity(
            MatrixStack matrices,
            BufferBuilderStorage bufferBuilders,
            Long2ObjectMap<SortedSet<BlockBreakingInfo>> blockBreakingProgressions,
            float tickDelta,
            VertexConsumerProvider.Immediate immediate,
            double cameraX,
            double cameraY,
            double cameraZ,
            BlockEntityRenderDispatcher dispatcher,
            BlockEntity blockEntity,
            CallbackInfo ci
    ) {
        if (!(blockEntity instanceof GeoBlockEntity)) {
            return;
        }
        // Keep shaderpack passes (shadows/gbuffer) on the vanilla collection path.
        if (ChaosGpuRenderRuntime.isShaderPackPipelineActive()) {
            return;
        }
        // Preserve the block-breaking crack decal by leaving those entities on the vanilla path.
        SortedSet<BlockBreakingInfo> breaking = blockBreakingProgressions.get(blockEntity.getPos().asLong());
        if (breaking != null && !breaking.isEmpty() && breaking.last().getStage() >= 0) {
            return;
        }

        BlockPos pos = blockEntity.getPos();
        matrices.push();
        matrices.translate(pos.getX() - cameraX, pos.getY() - cameraY, pos.getZ() - cameraZ);
        try {
            // Direct dispatcher call (not Oculus' redirected call site) -> ChaosLib's existing dispatcher
            // hook routes this into the batched GPU pipeline and cancels the vanilla render body.
            dispatcher.render(blockEntity, tickDelta, matrices, immediate);
        } finally {
            matrices.pop();
        }
        ci.cancel();
    }
}
