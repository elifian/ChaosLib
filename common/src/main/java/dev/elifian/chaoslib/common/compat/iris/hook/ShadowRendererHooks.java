//#file-if MC < 26.3
package dev.elifian.chaoslib.common.compat.iris.hook;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;

@ClientOnly
public final class ShadowRendererHooks {
    private ShadowRendererHooks() {
    }

    /** Where Iris or Oculus draws block entities into its shadow map: the light's view is in modelView, its projection on RenderSystem. */
    public static void drawRetainedBlocks(MultiBufferSource bufferSource, PoseStack modelView, Camera camera, float partialTick) {
        ChaosEngine.renderForeignBlockShadow(bufferSource, camera, modelView.last().pose(), RenderSystem.getProjectionMatrix(), partialTick);
    }
}
