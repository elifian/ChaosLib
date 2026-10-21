package dev.elifian.chaoslib.common.renderer.hook;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.common.api.renderer.GeoBlockRenderer;
//#if MC < 26.3
import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
//#endif
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.renderer.block.ChaosBlockEntityRenderBackend;
import dev.elifian.chaoslib.common.renderer.block.ChaosBlockEntityRenderDispatch;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
//#if MC < 26.3
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
//#endif
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
//#else
import net.minecraft.client.renderer.texture.OverlayTexture;
//#endif
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

@ClientOnly
public final class BlockEntityRenderDispatcherHooks {
    private static BlockEntityType<?> lastSupportedType;
    private static BlockState lastSupportedState;
    private static boolean lastSupportsState;

    private BlockEntityRenderDispatcherHooks() {
    }

//#if MC >= 26.3
    //$$ public static void recordExtraction(BlockEntityRenderDispatcher dispatcher, BlockEntity blockEntity, boolean isGloballyRendered, BlockEntityRenderState state) {
        //$$ if (!(blockEntity instanceof GeoBlockEntity)) return;
//$$
        //$$ BlockEntityRenderer<?, ?> renderer = dispatcher.getRenderer(blockEntity);
        //$$ if (renderer == null) {
            //$$ ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "renderer_missing");
            //$$ return;
        //$$ }
//$$
        //$$ if (!(renderer instanceof GeoBlockRenderer<?> geoRenderer)) {
            //$$ ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "renderer_not_geo");
            //$$ return;
        //$$ }
//$$
        //$$ if (renderer.shouldRenderOffScreen()) return;
//$$
        //$$ if (!geoRenderer.shouldUseChaosBlockEntityDispatch(blockEntity)) {
            //$$ ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "renderer_opt_out");
            //$$ return;
        //$$ }
//$$
        //$$ if (state != null) {
            //$$ ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.CHAOS, "chaos_dispatch");
            //$$ return;
        //$$ }
//$$
        //$$ if (isGloballyRendered) return;
//$$
        //$$ if (!blockEntity.hasLevel() || !supportsCachedState(blockEntity)) {
            //$$ ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.CULLED, "invalid_block_state");
            //$$ return;
        //$$ }
//$$
        //$$ ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.CULLED, "render_distance");
    //$$ }
//$$
    //$$ public static <E extends BlockEntity> boolean submitItem(BlockEntityRenderDispatcher dispatcher, E blockEntity, PoseStack matrices, MultiBufferSource vertexConsumers, int light, int overlay) {
        //$$ if (!(blockEntity instanceof GeoBlockEntity)) return false;
//$$
        //$$ BlockEntityRenderer<?, ?> renderer = dispatcher.getRenderer(blockEntity);
        //$$ if (!(renderer instanceof GeoBlockRenderer<?> geoRenderer)) {
            //$$ ChaosBlockEntityRenderBackend backend = renderer == null ? ChaosBlockEntityRenderBackend.UNKNOWN : ChaosBlockEntityRenderBackend.MINECRAFT;
            //$$ String reason = renderer == null ? "renderer_missing" : "renderer_not_geo";
            //$$ ChaosBlockEntityRenderDispatch.record(blockEntity, backend, reason);
            //$$ return false;
        //$$ }
//$$
        //$$ if (!geoRenderer.shouldUseChaosBlockEntityDispatch(blockEntity)) {
            //$$ ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.MINECRAFT, "renderer_opt_out");
            //$$ return false;
        //$$ }
//$$
        //$$ ChaosBlockEntityRenderDispatch.record(blockEntity, ChaosBlockEntityRenderBackend.CHAOS, "chaos_dispatch");
        //$$ try {
            //$$ geoRenderer.submitItem(blockEntity, matrices, vertexConsumers, light, overlay);
        //$$ } catch (Throwable throwable) {
            //$$ CrashReport crashReport = CrashReport.forThrowable(throwable, "Rendering ChaosLib Block Entity");
            //$$ CrashReportCategory section = crashReport.addCategory("Block Entity Details");
            //$$ blockEntity.fillCrashReportCategory(section);
            //$$ throw new ReportedException(crashReport);
        //$$ }
        //$$ return true;
    //$$ }
//#else
    public static <E extends BlockEntity> boolean render(BlockEntityRenderDispatcher dispatcher, E blockEntity, float tickDelta, PoseStack matrices, MultiBufferSource vertexConsumers) {
        if (!(blockEntity instanceof GeoBlockEntity)) return false;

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
            int light = blockEntity.getLevel() == null ? 0xF000F0 : LevelRenderer.getLightColor(blockEntity.getLevel(), blockEntity.getBlockState(), blockEntity.getBlockPos());
            renderReported(renderer, blockEntity, tickDelta, matrices, vertexConsumers, light, OverlayTexture.NO_OVERLAY);
            return true;
        }

        return false;
    }

    public static <E extends BlockEntity> boolean renderItem(BlockEntityRenderDispatcher dispatcher, E blockEntity, PoseStack matrices, MultiBufferSource vertexConsumers, int light, int overlay) {
        if (!(blockEntity instanceof GeoBlockEntity)) return false;

        BlockEntityRenderer<E> renderer = dispatcher.getRenderer(blockEntity);
        if (!(renderer instanceof GeoBlockRenderer<?> geoRenderer)) {
            ChaosBlockEntityRenderBackend backend = renderer == null ? ChaosBlockEntityRenderBackend.UNKNOWN : ChaosBlockEntityRenderBackend.MINECRAFT;
            String reason = renderer == null ? "renderer_missing" : "renderer_not_geo";
            ChaosBlockEntityRenderDispatch.record(blockEntity, backend, reason);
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
//#endif

    public static boolean supportsCachedState(BlockEntity blockEntity) {
        BlockEntityType<?> type = blockEntity.getType();
        BlockState state = blockEntity.getBlockState();
        if (type == lastSupportedType && state == lastSupportedState) return lastSupportsState;

        boolean supports = type.isValid(state);
        lastSupportedType = type;
        lastSupportedState = state;
        lastSupportsState = supports;
        return supports;
    }
}
