package dev.elifian.chaoslib.common.engine.block;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaVisuals;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.SortedSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
//#if MC >= 26.3
//$$ import net.minecraft.client.Camera;
//$$ import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
//$$ import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
//$$ import net.minecraft.client.renderer.state.level.LevelRenderState;
//#else
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import dev.elifian.chaoslib.common.mixin.render.world.WorldRendererAccessor;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import dev.elifian.chaoslib.common.renderer.hook.BlockEntityRenderDispatcherHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelBakery;
//#endif

/**
 * Breaking overlay of the block entities the engine draws. Section meshing leaves the ones it draws whole out of the
 * section lists, the only place vanilla looks for a block entity to crack, and a vanilla takeover with a residual
 * skips its body in vanilla's pass, so a walk over the blocks being broken runs their usual renderer once more with the
 * buffers vanilla cracks replaced by the overlay; the body it draws lands on the engine instance.
 */
@ClientOnly
public final class ChaosBlockEntityCracks {
    // Vanilla cracks no block farther than 32 blocks from the camera.
    private static final double MAX_DISTANCE_SQR = 1024.0;
//#if MC < 26.3
    // Takes the render types vanilla leaves uncracked (sign text): a multi consumer without delegates drops every vertex.
    private static final VertexConsumer UNCRACKED = VertexMultiConsumer.create(new VertexConsumer[0]);
    private static boolean drawing;
//#endif

    private ChaosBlockEntityCracks() {
    }

    // A residual of a vanilla takeover holds only parts vanilla does not crack, and the takeover's body skip yields to
    // this pass; a visual of another mod skips its body by its own rule, and its residual parts crack in vanilla's pass.
    private static @Nullable BlockEntity crackedBlockEntity(ClientLevel level, long packedPos, Vec3 cameraPos) {
        BlockPos pos = BlockPos.of(packedPos);
        if (pos.distToCenterSqr(cameraPos.x, cameraPos.y, cameraPos.z) > MAX_DISTANCE_SQR) return null;
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity == null) return null;
        ChaosBlockEntityVisual.Residual residual = ChaosBlockEntityVisuals.liveResidual(blockEntity);
        if (residual == ChaosBlockEntityVisual.Residual.NONE) return blockEntity;
        return residual == ChaosBlockEntityVisual.Residual.VANILLA && ChaosVanillaVisuals.builtIn(ChaosBlockEntityVisuals.resolve(blockEntity.getType())) ? blockEntity : null;
    }

//#if MC >= 26.3
    //$$ /** Adds the cracked block entities to the frame's block entity states; called before vanilla extracts block cracks. */
    //$$ public static void extract(ClientLevel level, BlockEntityRenderDispatcher dispatcher, Camera camera, LevelRenderState levelState) {
        //$$ Vec3 cameraPos = camera.position();
        //$$ for (Long2ObjectMap.Entry<SortedSet<BlockDestructionProgress>> entry : level.destructionProgress().long2ObjectEntrySet()) {
            //$$ BlockEntity blockEntity = crackedBlockEntity(level, entry.getLongKey(), cameraPos);
            //$$ if (blockEntity == null) continue;
            //$$ BlockPos pos = blockEntity.getBlockPos();
            //$$ PoseStack poseStack = new PoseStack();
            //$$ poseStack.translate(pos.getX() - cameraPos.x(), pos.getY() - cameraPos.y(), pos.getZ() - cameraPos.z());
            //$$ ModelFeatureRenderer.CrumblingOverlay overlay = new ModelFeatureRenderer.CrumblingOverlay(entry.getValue().last().getProgress(), poseStack.last());
            //$$ BlockEntityRenderState state = dispatcher.tryExtractRenderState(blockEntity, levelState.worldPartialTicks, overlay, false);
            //$$ if (state != null) levelState.blockEntityRenderStates.add(state);
        //$$ }
    //$$ }
//#else
    /**
     * Whether this pass runs block entity renderers now; render thread. A takeover that skips the body the engine draws
     * draws it while this holds, as the pass keeps only the overlay.
     */
    public static boolean drawing() {
        return drawing;
    }

    /**
     * Draws the cracks into the crumbling buffer at the end of the block entity pass, which LevelRenderer flushes after
     * its own block cracks; context's pose stack is the one vanilla draws block entities with.
     */
    public static void render(ChaosWorldRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        ClientLevel level = client.level;
        PoseStack poseStack = context.poseStack();
        if (level == null || context.camera() == null || poseStack == null) return;
        Vec3 cameraPos = context.camera().getPosition();
        BlockEntityRenderDispatcher dispatcher = client.getBlockEntityRenderDispatcher();
        drawing = true;
        for (Long2ObjectMap.Entry<SortedSet<BlockDestructionProgress>> entry : ((WorldRendererAccessor) client.levelRenderer).getDestructionProgress().long2ObjectEntrySet()) {
            BlockEntity blockEntity = crackedBlockEntity(level, entry.getLongKey(), cameraPos);
            if (blockEntity == null) continue;
            BlockEntityRenderer<BlockEntity> renderer = dispatcher.getRenderer(blockEntity);
            if (renderer == null) continue;
            BlockPos pos = blockEntity.getBlockPos();
            poseStack.pushPose();
            poseStack.translate(pos.getX() - cameraPos.x, pos.getY() - cameraPos.y, pos.getZ() - cameraPos.z);
            VertexConsumer overlay = crumblingOverlay(client.renderBuffers().crumblingBufferSource().getBuffer(ModelBakery.DESTROY_TYPES.get(entry.getValue().last().getProgress())), poseStack);
            int light = LevelRenderer.getLightColor(level, blockEntity.getBlockState(), pos);
            BlockEntityRenderDispatcherHooks.renderReported(renderer, blockEntity, context.partialTick(), poseStack, renderType -> renderType.affectsCrumbling() ? overlay : UNCRACKED, light, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
        drawing = false;
    }
//#endif

//#if MC >= 1.21.1 && MC < 26.3
    //$$ private static VertexConsumer crumblingOverlay(VertexConsumer stage, PoseStack matrices) {
        //$$ return new SheetedDecalTextureGenerator(stage, matrices.last(), 1.0f);
    //$$ }
//#elseif MC < 1.21.1
    private static VertexConsumer crumblingOverlay(VertexConsumer stage, PoseStack matrices) {
        return new SheetedDecalTextureGenerator(stage, matrices.last().pose(), matrices.last().normal(), 1.0f);
    }
//#endif
}
