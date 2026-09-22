package dev.elifian.chaoslib.renderer.hook;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.api.renderer.GeoBlockRenderer;
import dev.elifian.chaoslib.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.renderer.block.ChaosBlockEntityRenderBackend;
import dev.elifian.chaoslib.renderer.block.ChaosBlockEntityRenderDispatch;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Entry points used by the block entity render dispatcher mixin, so every injection stays a single call. */
@ClientOnly
public final class BlockEntityRenderDispatcherHooks {
    private static BlockEntityType<?> lastSupportedType;
    private static BlockState lastSupportedState;
    private static boolean lastSupportsState;

    private BlockEntityRenderDispatcherHooks() {
    }

    /**
     * Routes a geo block entity through the ChaosLib dispatch path, or culls it.
     *
     * @return whether the vanilla world render call must be cancelled
     */
    public static <E extends BlockEntity> boolean render(BlockEntityRenderDispatcher dispatcher, E blockEntity, float tickDelta, PoseStack matrices, MultiBufferSource vertexConsumers) {
        if (!(blockEntity instanceof GeoBlockEntity)) {
            return false;
        }

        BlockEntityRenderer<E> renderer = dispatcher.getRenderer(blockEntity);
        if (!(renderer instanceof GeoBlockRenderer<?>)) {
            ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "renderer_not_geo");
        }

        if (renderer == null || renderer.shouldRenderOffScreen(blockEntity)) {
            if (renderer == null) {
                ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "renderer_missing");
            }
            return false;
        }

        if (renderer instanceof GeoBlockRenderer<?> geoRenderer) {
            if (IrisCompatInternal.isShadowPassActive()) {
                ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "shadow_pass");
                return false;
            }

            if (!geoRenderer.shouldUseChaosBlockEntityDispatch(blockEntity)) {
                ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "renderer_opt_out");
                return false;
            }

            if (!blockEntity.hasLevel() || !supportsCachedState(blockEntity)) {
                ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.CULLED, "invalid_block_state");
                return true;
            }

            Camera activeCamera = dispatcher.camera;
            if (activeCamera != null && !renderer.shouldRender(blockEntity, activeCamera.getPosition())) {
                ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.CULLED, "render_distance");
                return true;
            }

            ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.CHAOS, "chaos_dispatch");
            int light = blockEntity.getLevel() == null
                    ? 0xF000F0
                    : LevelRenderer.getLightColor(blockEntity.getLevel(), blockEntity.getBlockState(), blockEntity.getBlockPos());
            renderReported(renderer, blockEntity, tickDelta, matrices, vertexConsumers, light, OverlayTexture.NO_OVERLAY);
            return true;
        }

        return false;
    }

    /**
     * Routes a geo block entity item through the ChaosLib dispatch path.
     *
     * @return whether the vanilla item render call must return {@code false} instead of running
     */
    public static <E extends BlockEntity> boolean renderItem(BlockEntityRenderDispatcher dispatcher, E blockEntity, PoseStack matrices, MultiBufferSource vertexConsumers, int light, int overlay) {
        if (!(blockEntity instanceof GeoBlockEntity)) {
            return false;
        }

        BlockEntityRenderer<E> renderer = dispatcher.getRenderer(blockEntity);
        if (!(renderer instanceof GeoBlockRenderer<?> geoRenderer)) {
            ChaosBlockEntityRenderDispatch.record(blockEntity, renderer == null ? ChaosBlockEntityRenderBackend.UNKNOWN : ChaosBlockEntityRenderBackend.MINECRAFT, renderer == null ? "renderer_missing" : "renderer_not_geo");
            return false;
        }

        if (IrisCompatInternal.isShadowPassActive()) {
            ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "shadow_pass");
            return false;
        }

        if (!geoRenderer.shouldUseChaosBlockEntityDispatch(blockEntity)) {
            ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "renderer_opt_out");
            return false;
        }

        ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.CHAOS, "chaos_dispatch");
        renderReported(renderer, blockEntity, 0.0f, matrices, vertexConsumers, light, overlay);
        return true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void renderReported(BlockEntityRenderer renderer, BlockEntity blockEntity, float tickDelta, PoseStack matrices, MultiBufferSource vertexConsumers, int light, int overlay) {
        try {
            IrisCompatInternal.withBlockEntityContext(blockEntity, () -> renderer.render(blockEntity, tickDelta, matrices, vertexConsumers, light, overlay));
        } catch (Throwable throwable) {
            CrashReport crashReport = CrashReport.forThrowable(throwable, "Rendering ChaosLib Block Entity");
            CrashReportCategory section = crashReport.addCategory("Block Entity Details");
            blockEntity.fillCrashReportCategory(section);
            throw new ReportedException(crashReport);
        }
    }

    public static boolean supportsCachedState(BlockEntity blockEntity) {
        BlockEntityType<?> type = blockEntity.getType();
        BlockState state = blockEntity.getBlockState();
        if (type == lastSupportedType && state == lastSupportedState) {
            return lastSupportsState;
        }

        boolean supports = type.isValid(state);
        lastSupportedType = type;
        lastSupportedState = state;
        lastSupportsState = supports;
        return supports;
    }
}
