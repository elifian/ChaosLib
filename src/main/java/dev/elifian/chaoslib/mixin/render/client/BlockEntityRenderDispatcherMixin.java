package dev.elifian.chaoslib.mixin.render.client;

import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.api.renderer.GeoBlockRenderer;
import dev.elifian.chaoslib.compat.oculus.OculusCompat;
import dev.elifian.chaoslib.renderer.block.ChaosBlockEntityRenderBackend;
import dev.elifian.chaoslib.renderer.block.ChaosBlockEntityRenderDispatch;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.crash.CrashException;
import net.minecraft.util.crash.CrashReport;
import net.minecraft.util.crash.CrashReportSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@SuppressWarnings({"AddedMixinMembersNamePattern"})
@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockEntityRenderDispatcherMixin {
    @Unique
    private static BlockEntityType<?> lastSupportedType;
    @Unique
    private static BlockState lastSupportedState;
    @Unique
    private static boolean lastSupportsState;

    @Shadow
    public Camera camera;

    @Shadow
    public abstract <E extends BlockEntity> BlockEntityRenderer<E> get(E blockEntity);

    @Inject(
            method = "render(Lnet/minecraft/block/entity/BlockEntity;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private <E extends BlockEntity> void cullGeoBlockEntities(
            E blockEntity,
            float tickDelta,
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            CallbackInfo info
    ) {
        if (!(blockEntity instanceof GeoBlockEntity)) {
            return;
        }

        BlockEntityRenderer<E> renderer = get(blockEntity);
        if (renderer instanceof GeoBlockRenderer<?> geoRenderer) {
            if (geoRenderer.shouldSkipBlockEntityDispatch(blockEntity)) {
                ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.STATIC_ONLY, "static_only");
                info.cancel();
                return;
            }
        } else {
            ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "renderer_not_geo");
        }

        if (renderer == null || renderer.rendersOutsideBoundingBox(blockEntity)) {
            if (renderer == null) {
                ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "renderer_missing");
            }
            return;
        }

        if (renderer instanceof GeoBlockRenderer<?> geoRenderer) {
            if (OculusCompat.isShadowPassActive()) {
                ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "shadow_pass");
                return;
            }

            if (!geoRenderer.shouldUseChaosBlockEntityDispatch(blockEntity)) {
                ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "renderer_opt_out");
                return;
            }

            if (!blockEntity.hasWorld() || !supportsCachedState(blockEntity)) {
                ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.CULLED, "invalid_block_state");
                info.cancel();
                return;
            }

            Camera activeCamera = this.camera;
            if (activeCamera != null && !renderer.isInRenderDistance(blockEntity, activeCamera.getPos())) {
                ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.CULLED, "render_distance");
                info.cancel();
                return;
            }

            ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.CHAOS, "chaos_dispatch");
            int light = blockEntity.getWorld() == null
                    ? 0xF000F0
                    : WorldRenderer.getLightmapCoordinates(blockEntity.getWorld(), blockEntity.getCachedState(), blockEntity.getPos());
            renderReported(renderer, blockEntity, tickDelta, matrices, vertexConsumers, light, OverlayTexture.DEFAULT_UV);
            info.cancel();
        }
    }

    @Inject(
            method = "renderEntity(Lnet/minecraft/block/entity/BlockEntity;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;II)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private <E extends BlockEntity> void renderGeoBlockEntityWithChaosDispatch(
            E blockEntity,
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            int light,
            int overlay,
            CallbackInfoReturnable<Boolean> info
    ) {
        if (!(blockEntity instanceof GeoBlockEntity)) {
            return;
        }

        BlockEntityRenderer<E> renderer = get(blockEntity);
        if (!(renderer instanceof GeoBlockRenderer<?> geoRenderer)) {
            ChaosBlockEntityRenderDispatch.record(blockEntity, renderer == null ? ChaosBlockEntityRenderBackend.UNKNOWN : ChaosBlockEntityRenderBackend.MINECRAFT, renderer == null ? "renderer_missing" : "renderer_not_geo");
            return;
        }

        if (geoRenderer.shouldSkipBlockEntityDispatch(blockEntity)) {
            ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.STATIC_ONLY, "static_only");
            info.setReturnValue(true);
            return;
        }

        if (OculusCompat.isShadowPassActive()) {
            ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "shadow_pass");
            return;
        }

        if (!geoRenderer.shouldUseChaosBlockEntityDispatch(blockEntity)) {
            ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "renderer_opt_out");
            return;
        }

        ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.CHAOS, "chaos_dispatch");
        renderReported(renderer, blockEntity, 0.0f, matrices, vertexConsumers, light, overlay);
        info.setReturnValue(false);
    }

    @Unique
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void renderReported(BlockEntityRenderer renderer, BlockEntity blockEntity, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, int overlay) {
        try {
            OculusCompat.withBlockEntityContext(blockEntity, () -> renderer.render(blockEntity, tickDelta, matrices, vertexConsumers, light, overlay));
        } catch (Throwable throwable) {
            CrashReport crashReport = CrashReport.create(throwable, "Rendering ChaosLib Block Entity");
            CrashReportSection section = crashReport.addElement("Block Entity Details");
            blockEntity.populateCrashReport(section);
            throw new CrashException(crashReport);
        }
    }

    @Unique
    private static boolean supportsCachedState(BlockEntity blockEntity) {
        BlockEntityType<?> type = blockEntity.getType();
        BlockState state = blockEntity.getCachedState();
        if (type == lastSupportedType && state == lastSupportedState) {
            return lastSupportsState;
        }

        boolean supports = type.supports(state);
        lastSupportedType = type;
        lastSupportedState = state;
        lastSupportsState = supports;
        return supports;
    }
}
