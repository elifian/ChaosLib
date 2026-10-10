//#if MC < 1.21.1
//$$ package dev.elifian.chaoslib.fabric.compat.sodium.hook;
//$$
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//$$ import dev.elifian.chaoslib.common.api.animatable.GeoBlockEntity;
//$$ import dev.elifian.chaoslib.common.gpu.render.ChaosGpuRenderRuntime;
//$$ import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
//$$ import net.minecraft.client.renderer.MultiBufferSource;
//$$ import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
//$$ import net.minecraft.core.BlockPos;
//$$ import net.minecraft.server.level.BlockDestructionProgress;
//$$ import net.minecraft.world.level.block.entity.BlockEntity;
//$$
//$$ import java.util.SortedSet;
//$$
//$$ /** Entry points used by the Sodium 0.5 world renderer mixin, so every injection stays a single call. */
//$$ public final class SodiumWorldRendererHooks {
    //$$ private SodiumWorldRendererHooks() {
    //$$ }
//$$
    //$$ /**
     //$$ * Renders a ChaosLib block entity through the dispatcher directly, skipping Sodium's own path.
     //$$ *
     //$$ * @return whether the block entity was rendered here and Sodium must not render it again
     //$$ */
    //$$ public static boolean renderBlockEntity(PoseStack matrices,
            //$$ Long2ObjectMap<SortedSet<BlockDestructionProgress>> blockBreakingProgressions, float tickDelta,
            //$$ MultiBufferSource.BufferSource immediate, double cameraX, double cameraY, double cameraZ,
            //$$ BlockEntityRenderDispatcher dispatcher, BlockEntity blockEntity) {
        //$$ if (!(blockEntity instanceof GeoBlockEntity)
                //$$ || ChaosGpuRenderRuntime.isShaderPackPipelineActive()) {
            //$$ return false;
        //$$ }
//$$
        //$$ SortedSet<BlockDestructionProgress> breaking =
                //$$ blockBreakingProgressions.get(blockEntity.getBlockPos().asLong());
        //$$ if (breaking != null && !breaking.isEmpty() && breaking.last().getProgress() >= 0) {
            //$$ return false;
        //$$ }
//$$
        //$$ BlockPos pos = blockEntity.getBlockPos();
        //$$ matrices.pushPose();
        //$$ matrices.translate(pos.getX() - cameraX, pos.getY() - cameraY, pos.getZ() - cameraZ);
        //$$ try {
            //$$ dispatcher.render(blockEntity, tickDelta, matrices, immediate);
        //$$ } finally {
            //$$ matrices.popPose();
        //$$ }
        //$$ return true;
    //$$ }
//$$ }
//#endif
